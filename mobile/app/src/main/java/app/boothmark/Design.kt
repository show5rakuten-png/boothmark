package app.boothmark

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.*
import kotlinx.coroutines.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

val Ink = Color(0xff17213a)
val Paper = Color(0xfff6f6f1)
val Lemon = Color(0xffe2fa78)
val Lilac = Color(0xffe4e3ff)
val Muted = Color(0xff50596b)
val Rust = Color(0xff933517)
val Green = Color(0xff126450)
val Violet = Color(0xff4337b8)
fun utc(t: Long): String = DateTimeFormatter.ofPattern("MMM d yyyy, HH:mm:ss 'UTC'", Locale.US)
    .withZone(ZoneOffset.UTC).format(Instant.ofEpochSecond(t))

@Composable fun Tag(s: String, color: Color = Muted) {
    Text(s.uppercase(Locale.US), color=color, fontSize=13.sp, lineHeight=19.sp, letterSpacing=0.7.sp,
        fontWeight=FontWeight.Bold, fontFamily=FontFamily.Monospace)
}
@Composable fun Title(s: String) {
    Text(s, modifier=Modifier.semantics { heading() },fontSize=28.sp, lineHeight=34.sp, letterSpacing=(-1).sp, fontWeight=FontWeight.Bold, color=Ink)
}
@Composable fun Note(s: String, color: Color = Muted) {
    Text(s, color=color, fontSize=16.sp, lineHeight=22.sp)
}
@Composable fun Panel(bg: Color = Color.White, block: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(bg,RoundedCornerShape(20.dp)).padding(18.dp),
        verticalArrangement=Arrangement.spacedBy(9.dp),content=block)
}
@Composable fun Action(s: String, enabled: Boolean = true, click: () -> Unit) {
    Button(onClick=click, enabled=enabled, modifier=Modifier.fillMaxWidth().heightIn(min=54.dp),
        shape=RoundedCornerShape(15.dp),colors=ButtonDefaults.buttonColors(containerColor=Ink,contentColor=Lemon)) {
        Text(s,fontSize=16.sp,fontWeight=FontWeight.Bold)
    }
}
@Composable fun PairLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceBetween) {
        Text(label,Modifier.weight(1f),color=Muted,fontSize=14.sp)
        Text(value,Modifier.weight(1.1f),color=Ink,fontWeight=FontWeight.SemiBold,fontSize=14.sp,
            textAlign=androidx.compose.ui.text.style.TextAlign.End)
    }
}
@Composable fun Brand() {
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        Canvas(Modifier.size(36.dp).background(Ink,RoundedCornerShape(10.dp))) {
            fun pt(x: Float,y: Float)=Offset(size.width*x,size.height*y)
            drawLine(Lemon,pt(.26f,.24f),pt(.26f,.75f),size.width*.095f)
            drawLine(Lemon,pt(.26f,.75f),pt(.75f,.27f),size.width*.095f)
            drawCircle(Lemon,size.width*.087f,pt(.7f,.69f))
        }
        Text("Boothmark",fontWeight=FontWeight.Bold,fontSize=23.sp,letterSpacing=(-0.8).sp)
        Spacer(Modifier.weight(1f))
        if(androidx.compose.ui.platform.LocalDensity.current.fontScale<1.4f) Tag("Solana")
    }
}
@Composable fun Credit() {
    val ctx=LocalContext.current
    TextButton(onClick={runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://www.coingecko.com/en/api/"))) }}) {
        Text("Powered by Coingecko API ↗",fontSize=14.sp,color=Violet)
    }
}
@Composable fun Evidence(m: Market, units: java.math.BigDecimal?, now: Long) {
    Panel {
        Tag(if(m.fresh(now)) "Market reference" else "Stale reference",if(m.fresh(now)) Green else Rust)
        PairLine("USD per token","$"+m.usd.plain())
        PairLine("Pool range","$"+m.low.plain()+" – $"+m.high.plain())
        PairLine("1h volume present","${m.active} of ${m.pools} pools")
        PairLine("Largest pool reserve",String.format(Locale.US,"$%,d",m.largest))
        Note("Up to three pools from the first results page, ranked by USD reserves. The range uses their token prices. Reserves include both assets. A thin pool can move sharply. The quote uses CoinGecko’s token price, not an average of this range.")
        if(units!=null) m.cautions(units).forEach { Note(it,Rust) }
        Note("Fetched "+utc(m.at)+". Provider data may lag. Mint checked at finalized slot "+m.slot+".")
    }
}


@Composable fun GenesisPanel(signer:String) {
    var expanded by remember(signer){mutableStateOf(false)}
    var busy by remember(signer){mutableStateOf(false)}
    var result by remember(signer){mutableStateOf("")}
    val scope=rememberCoroutineScope()
    TextButton(onClick={expanded=!expanded}){Text(if(expanded)"Hide Seeker details" else "Seeker Genesis Token details")}
    if(expanded){
        Note("Optional public record. This sends the signing address to the public Solana mainnet RPC. A token cannot prove the shop’s identity, who holds the phone or whether a price is fair.")
        OutlinedButton(enabled=!busy,onClick={
            busy=true;result=""
            scope.launch {
                try { result=checkGenesis(signer) }
                catch(e:CancellationException){throw e}
                catch(_:Exception){result="Check unavailable or too many accounts. Token status is unknown."}
                finally {busy=false}
            }
        }) { Text(if(busy)"Checking public records…" else "Check this address on Solana") }
        if(result.isNotBlank()) Text(result,Modifier.semantics { liveRegion=LiveRegionMode.Polite },color=Ink)
    }
}
