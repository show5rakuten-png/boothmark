import {createServer} from 'node:http'
import {pathToFileURL} from 'node:url'

import {Problem,mintOK,lookup} from './lookup.mjs'
export * from './lookup.mjs'
export function serve(load,now=Date.now){
  const cache=new Map(),pending=new Map()
  let start=now(),calls=0
  return createServer(async(req,res)=>{
    const send=(status,data)=>{res.writeHead(status,{'content-type':'application/json','cache-control':'no-store','x-content-type-options':'nosniff'});res.end(JSON.stringify(data))}
    if(req.method!=='GET')return send(405,{error:'GET only'})
    if(req.url==='/health')return send(200,{ok:true})
    const mint=req.url.match(/^\/v1\/market\/([a-zA-Z0-9]{32,44})$/)?.[1]
    if(!mintOK(mint))return send(400,{error:'Expected one Solana mint.'})
    const hit=cache.get(mint)
    if(hit&&now()-hit.time<30000)return send(200,hit.value)
    if(!pending.has(mint)){
      if(now()-start>=60000){start=now();calls=0}
      if(calls>=24||pending.size>=6)return send(429,{error:'Busy. Retry in a minute.'})
      calls++
      pending.set(mint,Promise.resolve().then(()=>load(mint)).then(value=>{
        if(cache.size>=128)cache.delete(cache.keys().next().value)
        cache.set(mint,{time:now(),value})
        return value
      }).finally(()=>pending.delete(mint)))
    }
    try{send(200,await pending.get(mint))}
    catch(e){send(e instanceof Problem?e.status:502,{error:e instanceof Problem?e.message:'Market unavailable. Retry with a connection.'})}
  })
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
  const key=process.env.COINGECKO_API_KEY
  if(!key)throw new Error('Set the server secret COINGECKO_API_KEY')
  serve(m=>lookup(m,key)).listen(Number(process.env.PORT||8787),process.env.HOST_BIND||'127.0.0.1',()=>console.log('Boothmark market service ready'))
}

