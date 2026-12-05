import io,tempfile,unittest,zipfile
from pathlib import Path
from review_bundle import bundle,scan,allowed

class Boundary(unittest.TestCase):
    def test_example_must_be_blank(self):
        with tempfile.TemporaryDirectory() as d:
            root=Path(d)
            (root/'.env.example').write_bytes(b'COINGECKO_API_KEY=\nPORT=8787\nOTHER=x\n')
            with self.assertRaises(ValueError):bundle(root,['.env.example'],[b'fixture'])
    def test_private_names(self):
        for n in ['.env','dir/.ENV.local','.git.zip','foo.zip','key.p12','x/.dev.vars','a/../b','.git/config','x\\.env']:
            with self.assertRaises(ValueError):allowed(n)
    def test_allowlist_and_disguised_archives(self):
        with tempfile.TemporaryDirectory() as d:
            root=Path(d);(root/'.env').write_bytes(b'fixture');(root/'ok').write_bytes(b'public')
            with zipfile.ZipFile(root/'.git.zip','w') as z:z.writestr('.env','fixture')
            data=bundle(root,['ok'],[b'fixture'])
            self.assertEqual(zipfile.ZipFile(io.BytesIO(data)).namelist(),['Boothmark/ok'])
            (root/'ok').write_bytes((root/'.git.zip').read_bytes())
            with self.assertRaises(ValueError):bundle(root,['ok'],[b'fixture'])
    def test_renamed_key_and_private_material(self):
        for raw in [b'fixture',b'-----BEGIN ' + b'PRIVATE KEY-----',b'ghp_'+b'x'*36]:
            with self.assertRaises(ValueError):scan(raw,[b'fixture'])
if __name__=='__main__':unittest.main()

