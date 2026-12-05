import {DurableObject} from 'cloudflare:workers'
import {Budget} from './budget.mjs'
import {lookup,mintOK} from './lookup.mjs'
import {handle} from './edge.mjs'
export class Ledger extends DurableObject {
  constructor(ctx,env){
    super(ctx,env)
    this.budget=new Budget(ctx.storage,m=>lookup(m,env.COINGECKO_API_KEY))
  }
  async query(mint,id){
    if(!mintOK(mint)||!/^[a-f0-9]{64}$/.test(id))throw Error()
    return this.budget.query(mint,id)
  }
}
export default {fetch:handle}
