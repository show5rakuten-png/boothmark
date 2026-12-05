// Run against a deployment you operate. Three market refreshes cost up to six credits.
import assert from 'node:assert/strict'
import {SKR,USDC} from './lookup.mjs'
const host='https://boothmark-market.boothmark-561c4f.workers.dev'
const cert='56:1C:4F:6C:B8:2F:FB:3A:0E:D2:46:48:83:C2:AB:6C:7C:C1:01:D6:CD:30:3D:92:8C:95:F8:23:6D:1B:B7:7D'
const get=path=>fetch(host+path,{redirect:'error',signal:AbortSignal.timeout(22000)})
const dal=await get('/.well-known/assetlinks.json')
assert.equal(dal.status,200);assert.match(dal.headers.get('content-type'),/^application\/json/)
assert.deepEqual(await dal.json(),[{relation:['delegate_permission/common.handle_all_urls'],target:{
 namespace:'android_app',package_name:'app.boothmark',sha256_cert_fingerprints:[cert]}}])
assert.equal((await get('/favicon.ico')).status,200)
assert.equal((await get('/v1/market/'+SKR+'?url=x')).status,400)
assert.equal((await get('/.env')).status,404)
console.log('HTTPS, certificate statement, icon and rejected routes passed')
for(const mint of [SKR,USDC,'So11111111111111111111111111111111111111112']){
 const path='/v1/market/'+mint
 const r=await get(path);assert.equal(r.status,200)
 const m=await r.json();assert.equal(m.mint,mint)
 assert.ok(m.pools>=1&&m.slot>0&&Number(m.usd)>0&&Math.abs(Date.now()/1000-m.at)<90)
 const next=await (await get(path)).json()
 assert.deepEqual(next,m)
 console.log(m.symbol,m.pools,'pools, slot',m.slot,'repeat matched')
}
if(process.argv.includes('--limit-test')){
 let blocked=false
 for(let i=0;i<13;i++){
  const r=await get('/v1/market/'+SKR)
  if(r.status===429){assert.ok(Number(r.headers.get('retry-after'))>0);blocked=true;break}
  assert.equal(r.status,200)
 }
 assert.ok(blocked);console.log('Observed 429 with Retry-After on controlled cache reads')
}
