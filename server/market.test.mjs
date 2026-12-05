import test from 'node:test'
import assert from 'node:assert/strict'
import {lookup,mintOK,serve,SKR,USDC,summarize} from './market.mjs'
const rpc={result:{context:{slot:42},value:{owner:'TokenkegQfeZyiNwAJbNbGKPFXCWuBvf9Ss623VQ5DA',data:{program:'spl-token',parsed:{type:'mint',info:{isInitialized:true,decimals:6}}}}}}
const token={data:{attributes:{address:SKR,price_usd:'0.05',decimals:6}}}
const pool=(address,side='base',px='0.05',reserve='10000')=>({attributes:{address,[side+'_token_price_usd']:px,reserve_in_usd:reserve,volume_usd:{h1:'1'}},relationships:{[side+'_token']:{data:{id:'solana_'+SKR}}}})
const run=(p,t=token,r=rpc)=>summarize(SKR,r,t,{data:p},10)
test('Base58 length, leading zeroes and path injection',()=>{
 for(const s of [SKR,USDC,'1'.repeat(32)])assert.ok(mintOK(s))
 for(const s of ['1'.repeat(33),'z'.repeat(44),SKR+'?','0'.repeat(44),undefined])assert.ok(!mintOK(s))
})
test('orient both sides, deduplicate and rank the largest three returned pools',()=>{
 const r=run([pool('a'),pool('a'),pool('b','quote','0.04'),pool('c','base','0.06'),pool('d','base','8','1')])
 assert.deepEqual([r.low,r.high,r.active,r.pools,r.slot],['0.04','0.06',3,3,42])
})
test('reject missing markets, wrong mint, wrong precision and zero prices',()=>{
 for(const f of [()=>run([]),()=>run([pool('a','base','NaN')]),()=>run([pool('a')],{}),()=>run([pool('a')],{data:{attributes:{...token.data.attributes,address:USDC}}}),()=>run([pool('a')],{data:{attributes:{...token.data.attributes,decimals:9}}}),()=>run([pool('a')],{data:{attributes:{...token.data.attributes,price_usd:'0'}}}),()=>run([pool('a')],token,{})])assert.throws(f)
})
test('send credential only to CoinGecko, never follow a redirect',async()=>{
 let count=0
 await lookup(SKR,'test-only',async(url,o)=>{
   const cg=new URL(url).host==='pro-api.coingecko.com'
   assert.equal(o.redirect,'manual');assert.equal(o.headers['x-cg-pro-api-key'],cg?'test-only':undefined)
   count++;return Response.json(!cg?rpc:url.endsWith('/pools')?{data:[pool('a')]}:token)
 })
 assert.equal(count,3)
})
async function withServer(fn,cb,clock){
 const s=serve(fn,clock);await new Promise(r=>s.listen(0,'127.0.0.1',r))
 try{await cb('http://127.0.0.1:'+s.address().port)}finally{s.close()}
}
test('coalesce concurrent requests, expire cache, reject arbitrary routes',async()=>{
 let n=0,time=0
 await withServer(async()=>{n++;await new Promise(r=>setTimeout(r,25));return {n}},async root=>{
 const url=root+'/v1/market/'+SKR
 await Promise.all([fetch(url),fetch(url)]);await fetch(url);assert.equal(n,1)
 time=30001;await fetch(url);assert.equal(n,2)
 assert.equal((await fetch(url+'?key=x')).status,400)
 assert.equal((await fetch(url,{method:'POST'})).status,405)
 },()=>time)
})
test('redact upstream failures and enforce shared miss budget',async()=>{
 await withServer(()=>{throw Error('private')},async root=>{
 const url=root+'/v1/market/'+SKR
 for(let i=0;i<24;i++){const r=await fetch(url);assert.equal(r.status,502);assert.doesNotMatch(await r.text(),/private/)}
 assert.equal((await fetch(url)).status,429)
 })
})


