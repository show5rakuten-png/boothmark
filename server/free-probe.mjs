// Feasibility probe only. No credentials, no deployment, no automatic provider switch.
import {lookup,SKR,USDC} from './lookup.mjs'
import assert from 'node:assert/strict'
const base='https://pro-api.coingecko.com/api/v3/onchain/'
async function anonymous(url,options){
  if(url==='https://solana-rpc.publicnode.com')return fetch(url,options)
  assert.ok(url.startsWith(base))
  const target='https://api.geckoterminal.com/api/v2/'+url.slice(base.length)
  return fetch(target,{redirect:'manual',signal:options.signal,headers:{accept:'application/json;version=20230302'}})
}
for(const mint of [SKR,USDC]){
  try{
    const m=await lookup(mint,'unused',anonymous)
    console.log(m.symbol,m.pools,'usable pools, finalized slot',m.slot)
  }catch{console.log('Anonymous probe unavailable');process.exitCode=1}
}
