export const SKR='SKRbvo6Gf7GondiT3BbTfuRDPqLWei4j2Qy2NPGZhW3'
export const USDC='EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v'
const alphabet='123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz'
export function mintOK(s){
  if(typeof s!=='string'||s.length<32||s.length>44)return false
  let n=0n
  for(const c of s){const v=alphabet.indexOf(c);if(v<0)return false;n=n*58n+BigInt(v)}
  return s.match(/^1*/)[0].length+(n===0n?0:Math.ceil(n.toString(2).length/8))===32
}
export class Problem extends Error {constructor(status,message){super(message);this.status=status}}
const bad=()=>{throw new Problem(422,'No reliable market for this mint. Try SKR or USDC.')}
const positive=x=>Number.isFinite(Number(x))&&Number(x)>0&&/^\d{1,20}(\.\d{1,30})?$/.test(String(x))
export function summarize(mint,rpc,token,pools,at){
  const account=rpc?.result?.value, parsed=account?.data?.parsed, info=parsed?.info
  const t=token?.data?.attributes
  if(!['spl-token','spl-token-2022'].includes(account?.data?.program)||parsed?.type!=='mint'||
    !info?.isInitialized||!Number.isInteger(info.decimals)||info.decimals<0||info.decimals>18||
    t?.address!==mint||t.decimals!==info.decimals||!positive(t.price_usd))bad()
  const seen=new Set(), rows=[]
  for(const p of pools?.data??[]){
    const a=p.attributes, id='solana_'+mint
    const side=p.relationships?.base_token?.data?.id===id?'base':p.relationships?.quote_token?.data?.id===id?'quote':null
    const price=a?.[side+'_token_price_usd']
    if(!side||!a?.address||seen.has(a.address)||!positive(price)||!positive(a.reserve_in_usd))continue
    seen.add(a.address)
    rows.push({price:Number(price),reserve:Number(a.reserve_in_usd),active:Number(a.volume_usd?.h1)>0})
  }
  const sample=rows.sort((a,b)=>b.reserve-a.reserve).slice(0,3)
  if(!sample.length)bad()
  const prices=sample.map(x=>x.price)
  return {mint,symbol:mint===SKR?'SKR':mint===USDC?'USDC':'Custom SPL',decimals:t.decimals,
    usd:String(t.price_usd),low:String(Math.min(...prices)),high:String(Math.max(...prices)),
    pools:sample.length,active:sample.filter(x=>x.active).length,largest:Math.floor(sample[0].reserve),
    freeze:!!info.freezeAuthority,slot:rpc.result.context.slot,at}
}
export async function lookup(mint,key,request=fetch){
  if(!mintOK(mint))throw new Problem(400,'Invalid Solana mint.')
  const get=async(url,options)=>{
    const r=await request(url,{...options,redirect:'manual',signal:AbortSignal.timeout(8000)})
    if(r.status===429)throw new Problem(503,'Upstream busy. Retry shortly.')
    if(r.status===404)bad()
    if(!r.ok)throw new Error('upstream')
    return r.json()
  }
  const rpc=await get('https://solana-rpc.publicnode.com',{method:'POST',headers:{'content-type':'application/json'},
    body:JSON.stringify({jsonrpc:'2.0',id:1,method:'getAccountInfo',params:[mint,{encoding:'jsonParsed',commitment:'finalized'}]})})
  if(rpc.error)throw new Error('RPC')
  const a=rpc.result?.value
  if(!['TokenkegQfeZyiNwAJbNbGKPFXCWuBvf9Ss623VQ5DA','TokenzQdBNbLqP5VEhdkAS6EPFLC1PHnBqCXEpPxuEb'].includes(a?.owner)||a?.data?.parsed?.type!=='mint'||!a.data.parsed.info?.isInitialized)bad()
  const root='https://pro-api.coingecko.com/api/v3/onchain/networks/solana/tokens/'+mint
  const options={headers:{'x-cg-pro-api-key':key,accept:'application/json'}}
  const at=Math.floor(Date.now()/1000)
  const [token,pools]=await Promise.all([get(root,options),get(root+'/pools',options)])
  return summarize(mint,rpc,token,pools,at)
}
