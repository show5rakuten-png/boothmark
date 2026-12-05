import {pages} from './pages.mjs'
import {mintOK} from './lookup.mjs'

const headers={'cache-control':'no-store','x-content-type-options':'nosniff',
  'strict-transport-security':'max-age=86400','referrer-policy':'no-referrer',
  'content-security-policy':"default-src 'none'; frame-ancestors 'none'; base-uri 'none'"}
const json=(status,body,retry)=>Response.json(body,{status,headers:{...headers,...(retry?{'retry-after':String(retry)}:{})}})
const fail=(s=503)=>json(s,{error:'Request unavailable.'},s===429||s===503?60:0)
export function network(ip){
  if(!ip||!/^[0-9a-f:.]+$/i.test(ip))throw Error()
  if(!ip.includes(':')){
    if(!/^\d{1,3}(\.\d{1,3}){3}$/.test(ip)||ip.split('.').some(x=>+x>255))throw Error()
    return ip
  }
  const canonical=new URL('https://['+ip+']/').hostname.slice(1,-1)
  const [a,b]=canonical.split('::').map(s=>s?s.split(':'):[])
  return [...a,...Array(8-a.length-(b?.length||0)).fill('0'),...(b||[])].slice(0,4).join(':')
}
export async function handle(req,env){
  try{
    const url=new URL(req.url)
    if(url.protocol!=='https:'||url.host!==env.PUBLIC_HOST||url.search||req.body)return fail(400)
    if(req.method!=='GET'&&req.method!=='HEAD')return fail(405)
    const path=url.pathname
    if(path==='/.well-known/assetlinks.json'){
      if(!/^([A-F0-9]{2}:){31}[A-F0-9]{2}$/.test(env.CERT_SHA256))return fail()
      return json(200,[{relation:['delegate_permission/common.handle_all_urls'],target:{
        namespace:'android_app',package_name:'app.boothmark',sha256_cert_fingerprints:[env.CERT_SHA256]}}])
    }
    if(path==='/favicon.ico')return new Response(Uint8Array.from(atob(env.ICON),c=>c.charCodeAt(0)),{headers:{...headers,'content-type':'image/x-icon'}})
    if(path==='/style.css')return new Response('body{max-width:44rem;margin:auto;padding:1.5rem;font:1.1rem/1.6 system-ui;color:#17213a;background:#f6f6f1}a{color:#4337b8;overflow-wrap:anywhere}a:focus-visible{outline:3px solid currentColor;outline-offset:3px}nav{display:flex;flex-wrap:wrap;gap:1rem}h1,h2{line-height:1.2}',{headers:{...headers,'content-type':'text/css'}})
    const page=pages[path==='/app'?'/':path]
    if(typeof page==='string')return new Response(
      '<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>Boothmark · '+(path.slice(1)||'Home')+'</title><link rel="stylesheet" href="/style.css"><nav><a href="/">Boothmark</a><a href="/privacy">Privacy</a><a href="/terms">Terms</a><a href="/copyright">Copyright</a></nav><main>'+page+'</main><footer><a href="https://www.coingecko.com/en/api/">Data provided by CoinGecko</a></footer></html>',
      {headers:{...headers,'content-security-policy':headers['content-security-policy']+"; style-src 'self'",'content-type':'text/html; charset=utf-8'}})
    const mint=path.match(/^\/v1\/market\/([a-zA-Z0-9]{32,44})$/)?.[1]
    if(!mintOK(mint)||req.method!=='GET')return fail(404)
    if(!env.COINGECKO_API_KEY||!env.IP_SALT||env.IP_SALT.length<32)return fail()
    const net=network(req.headers.get('CF-Connecting-IP'))
    const input=env.IP_SALT+'|'+Math.floor(Date.now()/86400000)+'|'+net
    const id=Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',new TextEncoder().encode(input))),b=>b.toString(16).padStart(2,'0')).join('')
    if(!(await env.EDGE.limit({key:id})).success)return fail(429)
    const result=await env.LEDGER.getByName('boothmark-global-v1').query(mint,id)
    return json(result.status,result.body,result.retry)
  }catch{return fail()}
}
