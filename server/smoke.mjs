import {lookup,SKR,USDC} from './market.mjs'
for(const m of [SKR,USDC]){
 try{
  const r=await lookup(m,process.env.COINGECKO_API_KEY)
  console.log(r.symbol,'OK',r.pools,'pools, finalized mint at slot',r.slot,new Date(r.at*1000).toISOString())
 }catch{console.error(m,'live check failed');process.exitCode=1}
}

