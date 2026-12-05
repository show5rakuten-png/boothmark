import {SKR,USDC,Problem} from './lookup.mjs'

// One SQLite object for the entire deployment. No caller can choose its name.
// Units are pairs of CoinGecko requests. Even failed or interrupted attempts count.
export const caps=Object.freeze({requests:12000,minute:12,day:1200,month:18000,total:24000,
  custom:240,presetHour:20,customHour:10,clientRequests:240,clientMisses:60,clientMinute:12})
export const cutoff=Date.parse('2026-12-31T00:00:00Z')/1000
const error=(status,retry=60)=>({status,retry,body:{error:({
  422:'No supported market for this mint.',429:'Usage limit reached.',503:'Market temporarily unavailable.'
})[status]}})
const rotate=(o,field,period,keys)=>{
  if(o[field]!==period){o[field]=period;for(const k of keys)o[k]=0}
}

export class Budget {
  constructor(storage,load,now=()=>Math.floor(Date.now()/1000),limits=caps){
    this.store=storage;this.load=load;this.now=now;this.limits=limits;this.pending=new Map()
    this.sql=storage.sql
    this.sql.exec('CREATE TABLE IF NOT EXISTS ledger (id TEXT PRIMARY KEY, value TEXT NOT NULL)')
  }
  get(id){
    const row=[...this.sql.exec('SELECT value FROM ledger WHERE id=?',id)][0]
    return row?JSON.parse(row.value):null
  }
  put(id,value){
    this.sql.exec('INSERT INTO ledger VALUES (?,?) ON CONFLICT(id) DO UPDATE SET value=excluded.value',id,JSON.stringify(value))
  }
  reserve(mint,client,t){
    const day=Math.floor(t/86400),minute=Math.floor(t/60),month=new Date(t*1000).toISOString().slice(0,7)
    const g=this.get('global')??{total:0},l=this.limits
    if(t>=cutoff||t<(g.last??0))return error(503,300)
    if(g.d!==day)this.sql.exec("DELETE FROM ledger WHERE id<>'global'")
    rotate(g,'d',day,['requests','day','custom'])
    rotate(g,'m',month,['month'])
    rotate(g,'min',minute,['minute'])
    rotate(g,'hour',Math.floor(t/3600),['skr','usdc','other'])
    const id='ip:'+client,p=this.get(id)??{requests:0,miss:0}
    rotate(p,'min',minute,['burst'])
    if(g.requests>=l.requests||p.requests>=l.clientRequests)return error(429,86400-t%86400)
    if(p.burst>=l.clientMinute)return error(429,60-t%60)
    g.last=t;g.requests++;p.requests++;p.burst++
    this.put('global',g);this.put(id,p)
    const cached=this.get('mint:'+mint)
    if(cached?.until>t)return cached.result
    if(this.pending.has(mint))return {join:true}
    if(g.pause>t)return error(503,g.pause-t)
    if(this.pending.size>=4||g.minute>=l.minute)return error(429,60-t%60)
    const custom=mint!==SKR&&mint!==USDC
    const bucket=custom?'other':mint===SKR?'skr':'usdc'
    if(g[bucket]>=(custom?l.customHour:l.presetHour))return error(429,3600-t%3600)
    if(g.total>=l.total||g.month>=l.month)return error(503,86400)
    if(g.day>=l.day||p.miss>=l.clientMisses||(custom&&g.custom>=l.custom))return error(429,86400-t%86400)
    g.total++;g.month++;g.minute++;g.day++;g[bucket]++;if(custom)g.custom++
    p.miss++
    this.put('global',g);this.put(id,p)
    return null
  }
  async query(mint,client){
    const r=this.store.transactionSync(()=>this.reserve(mint,client,this.now()))
    if(r)return r.join?this.pending.get(mint):r
    const task=this.refresh(mint).finally(()=>this.pending.delete(mint))
    this.pending.set(mint,task)
    return task
  }
  async refresh(mint){
    // Wait for the durable commit before allowing a billable request to leave.
    await this.store.sync()
    let result
    try{
      const body=await this.load(mint)
      if(!Number.isSafeInteger(body.at)||Math.abs(this.now()-body.at)>60)throw Error()
      result={status:200,body}
    }catch(e){result=error(e instanceof Problem&&e.status===422?422:503,e instanceof Problem&&e.status===503?180:45)}
    const t=this.now()
    this.store.transactionSync(()=>{
      if(result.status===503){
        const g=this.get('global')
        g.pause=Math.max(g.pause||0,t+result.retry);this.put('global',g)
      }else this.put('mint:'+mint,{result,until:result.status===200?result.body.at+45:t+120})
    })
    return result
  }
}
