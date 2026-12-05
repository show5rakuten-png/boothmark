"""Build from an explicit manifest. Audit a standalone repository separately."""
import argparse, base64, hashlib, io, os, re, subprocess, zipfile
from pathlib import Path, PurePosixPath

ROOT = Path(__file__).resolve().parents[1]
MANIFEST = ROOT / 'tools/public-files.txt'
PRIVATE = {'.git','.work','.wrangler','dist','node_modules','build','local.properties','.npmrc','.netrc'}
EXT = {'.jks','.keystore','.pem','.key','.p12','.pfx','.token','.secret','.dpapi','.env','.sqlite','.log'}
PATTERN = re.compile(rb'-----BEGIN (?:[A-Z0-9 ]+ )?PRIVATE KEY-----|(?:github_pat_|gh[pousr]_|xox[baprs]-|sk-proj-|CG-|cfat_)[A-Za-z0-9_-]{18,}|(?:oauth_token|refresh_token|api[_-]?key|password|client_secret)\s*["\x27]?\s*[:=]\s*["\x27]?[A-Za-z0-9_+/=-]{18,}', re.I)

def require(ok,reason):
    if not ok: raise ValueError(reason)

def allowed(name):
    p=PurePosixPath(name)
    require(name==p.as_posix() and not p.is_absolute() and not set('\\:\0').intersection(name)
            and '..' not in p.parts, 'Unsafe path')
    for part in p.parts:
        n=part.lower()
        require(n not in PRIVATE and not n.startswith(('.dev.vars','.env','credentials','id_rsa'))
                and Path(n).suffix not in EXT or (name=='.env.example' and n==name),'Private path')
    require(p.suffix.lower() not in {'.zip','.apk','.aab','.tar','.gz','.7z','.rar','.jar'}
            or name=='mobile/gradle/wrapper/gradle-wrapper.jar','Nested archive')

def needles():
    values=set()
    local=ROOT/'.env'
    lines=local.read_text(encoding='utf-8-sig').splitlines() if local.is_file() else []
    for line in lines:
        k,_,v=line.partition('=')
        if re.search('KEY|SECRET|TOKEN|PASS',k,re.I) and len(v.strip())>=8:values.add(v.strip().strip("\"'"))
    for k in ('COINGECKO_API_KEY','CLOUDFLARE_API_TOKEN','BM_PASS'):
        if os.environ.get(k):values.add(os.environ[k])
    require(values and (os.environ.get('COINGECKO_API_KEY') or any(
        line.startswith('COINGECKO_API_KEY=') and len(line.partition('=')[2].strip())>=8 for line in lines
    )),'Missing private CoinGecko scan reference')
    out=set()
    for v in values:
        out.update(v.encode(enc) for enc in ('utf8','utf-16le','utf-16be'))
        out.add(base64.b64encode(v.encode()).rstrip(b'='))
    return out

def scan(data,keys,depth=0):
    require(depth<6,'Archive nesting limit')
    require(not any(k in data for k in keys) and not PATTERN.search(data),'Possible credential detected')
    if zipfile.is_zipfile(io.BytesIO(data)):
        with zipfile.ZipFile(io.BytesIO(data)) as z:
            require(sum(e.file_size for e in z.infolist())<400_000_000,'Oversized archive')
            for e in z.infolist():
                n=e.filename.lower().split('/')[-1]
                require((not n.startswith(('.env','.dev.vars')) or n=='.env.example')
                        and Path(n).suffix not in EXT,'Private archive member')
                scan(e.filename.encode(),keys,depth+1)
                if not e.is_dir():scan(z.read(e),keys,depth+1)

def bundle(root,names,keys):
    require(len(set(n.lower() for n in names))==len(names),'Duplicate path')
    buf=io.BytesIO()
    with zipfile.ZipFile(buf,'w') as z:
        for name in sorted(names):
            allowed(name)
            p=root/name
            require(p.resolve().is_relative_to(root.resolve()) and all(
                not q.is_symlink() and not (hasattr(q,'is_junction') and q.is_junction())
                for q in [p,*p.parents] if q!=root.parent),'Linked path')
            data=p.read_bytes()
            if name=='.env.example':
                entries=[x.strip() for x in data.splitlines() if x.strip() and not x.lstrip().startswith(b'#')]
                require(entries==[b'COINGECKO_API_KEY=',b'PORT=8787'],'Unexpected example settings')
            require(not zipfile.is_zipfile(io.BytesIO(data)) or name.endswith('gradle-wrapper.jar'),'Disguised archive')
            scan(data,keys)
            info=zipfile.ZipInfo('Boothmark/'+name)
            info.create_system=3
            info.external_attr=(0o100755 if p.name=='gradlew' else 0o100644)<<16
            z.writestr(info,data,zipfile.ZIP_DEFLATED)
    scan(buf.getvalue(),keys)
    return buf.getvalue()

def history(repo,keys):
    def git(*args):
        return subprocess.check_output(['git','--no-replace-objects','-C',str(repo),*args])
    require(git('rev-parse','--is-shallow-repository').strip()==b'false','Shallow history')
    objects=git('cat-file','--batch-all-objects','--batch-check').splitlines()
    hits=0
    for row in objects:
        oid,kind,_=row.decode().split()
        try:
            scan(git('cat-file',kind,oid),keys)
            if kind=='tree':
                for n in git('ls-tree','-rz','--name-only',oid).split(b'\0'):
                    if n and not n.endswith(b'gradle-wrapper.jar'):allowed(n.decode())
        except ValueError:hits+=1
    for n in git('ls-files','-z').split(b'\0'):
        if n:allowed(n.decode())
    print('Commits',int(git('rev-list','--all','--count')),'objects',len(objects),'flagged',hits)
    require(hits==0,'Do not distribute this Git database')

def main():
    ap=argparse.ArgumentParser()
    ap.add_argument('--history',type=Path)
    args=ap.parse_args()
    keys=needles()
    if args.history:
        history(args.history,keys)
        return
    out=ROOT/'dist'
    out.mkdir(exist_ok=True)
    names=MANIFEST.read_text(encoding='utf8').splitlines()
    data=bundle(ROOT,names,keys)
    for p in out.glob('*.apk'):scan(p.read_bytes(),keys)
    (out/'Boothmark-source.zip').write_bytes(data)
    targets=sorted(p for p in out.iterdir() if p.suffix in {'.apk','.mp4','.srt'} or p.name=='Boothmark-source.zip')
    (out/'SHA256SUMS.txt').write_text(''.join(hashlib.sha256(p.read_bytes()).hexdigest()+'  '+p.name+'\n' for p in targets),encoding='ascii')
    print('Scanned',len(names),'source files and',len(list(out.glob('*.apk'))),'APKs. Review public history separately.')

if __name__=='__main__':
    try:main()
    except ValueError as e:raise SystemExit(str(e))
