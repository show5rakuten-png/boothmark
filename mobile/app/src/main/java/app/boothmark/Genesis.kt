package app.boothmark

import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// A public holding at a finalized slot. Never use this as authentication or a trust score.
internal const val token2022="TokenzQdBNbLqP5VEhdkAS6EPFLC1PHnBqCXEpPxuEb"
internal const val genesisGroup="GT22s89nU4iWFkNXj1Bw6uYhJJWDRPpShHt4Bk8f99Te"
internal fun genesisMint(bytes:ByteArray,mint:String):Boolean {
    if(bytes.size<166 || bytes[165].toInt()!=1 || bytes[45].toInt()!=1 || bytes[44].toInt()!=0)return false
    if(!bytes.copyOfRange(36,44).contentEquals(byteArrayOf(1,0,0,0,0,0,0,0)))return false
    val group=keyBytes(genesisGroup)
    fun u16(i:Int)=(bytes[i].toInt() and 255) + ((bytes[i+1].toInt() and 255) shl 8)
    var i=166
    var pointer=false
    var member=false
    while(i+4<=bytes.size){
        val type=u16(i)
        val n=u16(i+2)
        i+=4
        if(type==0)break
        if(i+n>bytes.size)return false
        if(type==18){
            if(pointer || n!=64 || !bytes.copyOfRange(i+32,i+64).contentEquals(group))return false
            pointer=true
        }
        if(type==23){
            if(member || n!=72 || !bytes.copyOfRange(i,i+32).contentEquals(keyBytes(mint)) ||
                !bytes.copyOfRange(i+32,i+64).contentEquals(group))return false
            member=true
        }
        i+=n
    }
    return pointer && member
}

private fun rpc(method:String,params:JSONArray):JSONObject {
    val c=URL("https://api.mainnet.solana.com").openConnection() as HttpURLConnection
    try{
        c.requestMethod="POST";c.doOutput=true;c.instanceFollowRedirects=false
        c.connectTimeout=8000;c.readTimeout=10000
        c.setRequestProperty("Content-Type","application/json")
        val body=JSONObject().put("jsonrpc","2.0").put("id",1).put("method",method).put("params",params)
        c.outputStream.use { it.write(body.toString().encodeToByteArray()) }
        check(c.responseCode==200)
        val data=c.inputStream.use { input ->
            val out=java.io.ByteArrayOutputStream()
            val buf=ByteArray(8192)
            while(true){val n=input.read(buf);if(n<0)break;check(out.size()+n<=1_500_000);out.write(buf,0,n)}
            out.toString("UTF-8")
        }
        return JSONObject(data).getJSONObject("result")
    }finally{c.disconnect()}
}

suspend fun checkGenesis(signer:String):String=withContext(Dispatchers.IO){
    keyBytes(signer)
    val config=JSONObject().put("encoding","jsonParsed").put("commitment","finalized")
    val result=rpc("getTokenAccountsByOwner",JSONArray().put(signer).put(JSONObject().put("programId",token2022)).put(config))
    val slot=result.getJSONObject("context").getLong("slot")
    val accounts=result.getJSONArray("value")
    val mints=linkedSetOf<String>()
    for(i in 0 until accounts.length()){
        val a=accounts.getJSONObject(i).getJSONObject("account")
        check(a.getString("owner")==token2022)
        val info=a.getJSONObject("data").getJSONObject("parsed").getJSONObject("info")
        check(info.getString("owner")==signer)
        val amount=info.getJSONObject("tokenAmount")
        if(amount.getString("amount")=="1" && amount.getInt("decimals")==0)
            mints.add(info.getString("mint").also { keyBytes(it) })
    }
    check(mints.size<=32)
    val match=if(mints.isEmpty())false else{
        val ids=mints.toList()
        val r=rpc("getMultipleAccounts",JSONArray().put(JSONArray(ids)).put(config.put("encoding","base64").put("minContextSlot",slot)))
        val rows=r.getJSONArray("value")
        check(rows.length()==ids.size)
        ids.indices.any { i ->
            val row=rows.getJSONObject(i)
            row.getString("owner")==token2022 && genesisMint(Base64.getDecoder().decode(row.getJSONArray("data").getString(0)),ids[i])
        }
    }
    (if(match)"Seeker Genesis Token found for this signing address." else "No matching Seeker Genesis Token found for this address.")+
        " Holdings checked at finalized slot $slot. This cannot identify a person, shop or current device."
}
