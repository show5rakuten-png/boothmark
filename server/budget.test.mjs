import test from 'node:test'
import assert from 'node:assert/strict'
import {DatabaseSync} from 'node:sqlite'
import {mkdtempSync,rmSync} from 'node:fs'
import {tmpdir} from 'node:os'
import {join} from 'node:path'
import {Budget,caps,cutoff} from './budget.mjs'
import {Problem,SKR,USDC,lookup} from './lookup.mjs'
import {handle,network} from './edge.mjs'
const custom='1'.repeat(32)
function sqlite(path=':memory:'){
 const db=new DatabaseSync(path)
 return {db,sql:{exec:(s,...args)=>db.prepare(s).all(...args)},sync:async()=>{},
 transactionSync(f){db.exec('BEGIN IMMEDIATE');try{const v=f();db.exec('COMMIT');return v}catch(e){db.exec('ROLLBACK');throw e}}}
}
function setup(limits={},storage=sqlite()){
 const s={t:Date.parse('2026-11-24T12:00Z')/1000,n:0,storage}
 s.load=async()=>{s.n++;return {at:s.t}}
 s.b=new Budget(storage,m=>s.load(m),()=>s.t,{...caps,...limits})
 s.q=(m=SKR,c='one')=>s.b.query(m,c)
 return s
}
test('concurrent clients share refresh, cached values expire at 45 seconds',async()=>{
 const s=setup()
 await Promise.all(Array.from({length:40},(_,i)=>s.q(SKR,String(i))))
 assert.equal(s.n,1);s.t+=44;await s.q();assert.equal(s.n,1);s.t++;await s.q();assert.equal(s.n,2)
})
test('durable lifetime cap survives close, reopen and month rollover',async()=>{
 const dir=mkdtempSync(join(tmpdir(),'booth-')),file=join(dir,'state.db')
 try{
 const s=setup({total:1},sqlite(file));await s.q();s.storage.db.close()
 const t=setup({total:1},sqlite(file));assert.equal((await t.q()).status,200)
 t.t+=10*86400;assert.equal((await t.q()).status,503);assert.equal(t.n,0);t.storage.db.close()
 }finally{rmSync(dir,{recursive:true,force:true})}
})
test('distinct concurrent misses cannot overspend, including failures',async()=>{
 const s=setup({day:1});s.load=async()=>{throw Error('private')}
 const r=await Promise.all([s.q(),s.q(USDC,'two')])
 assert.deepEqual(r.map(x=>x.status),[503,429]);assert.doesNotMatch(JSON.stringify(r),/private/)
 s.t+=61;assert.equal((await s.q()).status,429);s.t+=86400;s.load=async()=>({at:s.t});assert.equal((await s.q()).status,200)
})
test('daily custom quota preserves both presets, monthly cap spans days',async()=>{
 const s=setup({custom:1,month:3});await s.q(custom);s.t+=61
 assert.equal((await s.q(custom)).status,429)
 await s.q();await s.q(USDC);s.t+=86400;assert.equal((await s.q()).status,503)
 s.t+=9*86400;assert.equal((await s.q()).status,200)
})
test('network request and miss limits include cache hits and reset on schedule',async()=>{
 const s=setup({clientMinute:1,clientMisses:1,clientRequests:3})
 await s.q();assert.equal((await s.q()).status,429);assert.equal((await s.q(SKR,'other')).status,200)
 s.t+=61;assert.equal((await s.q()).status,429);s.t+=86400;assert.equal((await s.q()).status,200)
})
test('upstream cooldown survives object recreation and never returns expired data',async()=>{
 const s=setup();await s.q();s.t+=46;s.load=async()=>{throw new Problem(503,'private')}
 assert.equal((await s.q()).status,503)
 const t=setup({},s.storage);t.t=s.t+179;assert.equal((await t.q()).status,503);assert.equal(t.n,0)
 t.t++;assert.equal((await t.q()).status,200)
})
test('negative cache stays local to the mint',async()=>{
 const s=setup();s.load=async()=>{s.n++;throw new Problem(422,'private')}
 await s.q();assert.equal((await s.q()).status,422);assert.equal(s.n,1);await s.q(USDC);assert.equal(s.n,2)
})
test('hourly pools isolate SKR, USDC and arbitrary mints across networks',async()=>{
 const s=setup({presetHour:1,customHour:1})
 await s.q();await s.q(custom);s.t+=50
 assert.equal((await s.q(SKR,'other')).status,429)
 assert.equal((await s.q(custom,'other')).status,429)
 assert.equal((await s.q(USDC,'other')).status,200)
 s.t+=3600;assert.equal((await s.q()).status,200)
})
test('fail closed before fetch on storage failure, rollback and grant cutoff',async()=>{
 const s=setup();s.storage.sync=async()=>{throw Error()};await assert.rejects(s.q());assert.equal(s.n,0)
 s.t--;assert.equal((await s.q()).status,503);s.t=cutoff;assert.equal((await s.q()).status,503)
})
test('unrecognized token owner costs zero CoinGecko calls',async()=>{
 let n=0;await assert.rejects(lookup(SKR,'fixture',async()=>{n++;return Response.json({result:{value:{owner:'unknown'}}})}));assert.equal(n,1)
})
test('IPv6 aliases and rotating host addresses share a /64',()=>{
 assert.equal(network('2001:db8::3'),network('2001:0db8:0:0:beef::1'));assert.throws(()=>network(null))
})
const host='example.org',base='https://'+host,path='/v1/market/'+SKR
const req=(p=path,opt={})=>new Request(base+p,{headers:{'CF-Connecting-IP':'192.0.2.1'},...opt})
const env={PUBLIC_HOST:host,CERT_SHA256:Array(32).fill('AB').join(':'),IP_SALT:'a'.repeat(32),COINGECKO_API_KEY:'fixture',
 EDGE:{limit:async()=>({success:true})},LEDGER:{getByName:()=>({query:async(m,id)=>({status:200,body:{m,id}})})}}
test('DAL binds only release certificate and package with JSON and no redirect',async()=>{
 const r=await handle(req('/.well-known/assetlinks.json'),env)
 assert.equal(r.status,200);assert.match(r.headers.get('content-type'),/application\/json/)
 const [a]=await r.json();assert.equal(a.target.package_name,'app.boothmark');assert.deepEqual(a.target.sha256_cert_fingerprints,[env.CERT_SHA256])
})
test('reject proxy tricks, missing bindings, failed limiter and untrusted hosts',async()=>{
 for(const [r,e,status] of [[req(path+'?url=x'),env,400],[req('/anything'),env,404],[req(path,{method:'POST'}),env,405],
 [req(),{...env,PUBLIC_HOST:'wrong'},400],[req(),{...env,IP_SALT:''},503],[req(),{...env,LEDGER:null},503],
 [req(),{...env,EDGE:{limit:async()=>({success:false})}},429]])assert.equal((await handle(r,e)).status,status)
 const data=await (await handle(req(),env)).json();assert.match(data.id,/^[a-f0-9]{64}$/);assert.equal(data.m,SKR)
})
test('policies are distinct public HTML pages with no market dependency',async()=>{
 for(const [path,phrase] of [['/privacy','PublicNode'],['/terms','investment'],['/copyright','Apache'],['/','Check before you pay']]){
   const r=await handle(req(path),{PUBLIC_HOST:host})
   assert.equal(r.status,200);assert.match(r.headers.get('content-type'),/text\/html/)
   const body=await r.text()
   assert.ok(body.includes(phrase))
   assert.ok(body.includes('href="mailto:bonstudio.dev@proton.me"'))
   if(path==='/')assert.ok(body.includes('href="https://x.com/BonStudioDev"'))
   for(const link of ['/privacy','/terms','/copyright'])assert.ok(body.includes('href="'+link+'"'))
 }
})
