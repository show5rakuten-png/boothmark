package app.boothmark

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.solanamobile.seekerconnect.compose.SeekerConnectDialogs
import kotlinx.coroutines.*

class PortraitScanner : com.journeyapps.barcodescanner.CaptureActivity()

class MainActivity : ComponentActivity() {
    private val wallet by viewModels<MainViewModel>()
    private val prefs by lazy { getSharedPreferences("booth",MODE_PRIVATE) }
    private var incoming by mutableStateOf<String?>(null)
    private fun receive(i: Intent) {
        if (i.action==Intent.ACTION_SEND) incoming=i.getStringExtra(Intent.EXTRA_TEXT)?.take(901) ?: ""
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); receive(intent) }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if(savedInstanceState==null) receive(intent)
        setContent {
            MaterialTheme(colorScheme=lightColorScheme(primary=Violet,onSurface=Ink,background=Paper,surface=Paper,onBackground=Ink)) {
                App()
                SeekerConnectDialogs(wallet.dialogs)
            }
        }
    }

    @Composable private fun App() {
        val state by wallet.uiState.collectAsStateWithLifecycle()
        var now by remember { mutableLongStateOf(System.currentTimeMillis()/1000) }
        LaunchedEffect(Unit) { while(true){ now=System.currentTimeMillis()/1000; delay(1000) } }
        var tab by rememberSaveable { mutableIntStateOf(1) }
        var guide by rememberSaveable { mutableStateOf(false) }
        var saved by rememberSaveable { mutableStateOf("") }
        val first=remember(saved){ runCatching { verify(saved) }.getOrNull() }
        var card by rememberSaveable { mutableStateOf("") }
        var error by rememberSaveable { mutableStateOf("") }
        var pin by remember { mutableStateOf(prefs.getString("pin",null)) }
        var last by remember { mutableStateOf(prefs.getString("last",null)) }
        var pasted by rememberSaveable { mutableStateOf("") }
        var inspecting by rememberSaveable { mutableStateOf(false) }
        var item by rememberSaveable { mutableStateOf("Coffee") }
        var dollars by rememberSaveable { mutableStateOf("5.00") }
        var token by rememberSaveable { mutableIntStateOf(0) }
        var custom by rememberSaveable { mutableStateOf("") }
        var ask by rememberSaveable { mutableStateOf("") }
        val mint=when(token){0->SKR;1->USDC;else->custom.trim()}
        val q=remember(card){ if(card.isBlank()) null else runCatching{verify(card)}.getOrNull() }
        val scope=rememberCoroutineScope()
        val scroll=rememberScrollState()
        var refresh by remember { mutableIntStateOf(0) }
        fun open(raw: String, issuedHere: Boolean=false) {
            guide=false
            inspecting=false
            val clean=raw.trim()
            val valid=runCatching { verify(clean) }.isSuccess
            card=if(valid) clean else ""
            if(issuedHere && valid){ last=clean; prefs.edit().putString("last",clean).apply() }
            tab=if(issuedHere && valid) 0 else 1
            error=if(valid) "" else "Cannot verify this card. It may be altered or in another format. Ask for a new Boothmark QR."
            if(valid) { pasted=""; refresh++ }
            scope.launch { scroll.scrollTo(0) }
        }
        LaunchedEffect(incoming){ incoming?.let { open(it); incoming=null } }
        val scanner=rememberLauncherForActivityResult(ScanContract()) { result ->
            result.contents?.let { open(it) } ?: run { error="Scan cancelled. You can also open an image or paste a card." }
        }
        val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if(uri!=null) scope.launch {
                runCatching { withContext(Dispatchers.IO){ fromImage(contentResolver,uri) } }
                    .onSuccess { open(it) }.onFailure { card="";error="No readable QR. Choose a sharper image with the whole square visible." }
            }
        }
        val target=q?.mint ?: if(tab==0 && token!=2) mint else null
        var requested by rememberSaveable { mutableStateOf("") }
        val lookup=target ?: requested.takeIf { tab==0 && it==mint && it.isNotBlank() }
        var market by remember(lookup,refresh) { mutableStateOf<Market?>(null) }
        var failure by remember(lookup,refresh) { mutableStateOf<String?>(null) }
        LaunchedEffect(lookup,refresh) {
            if(lookup!=null) try { market=app.boothmark.market(lookup) }
            catch(e: CancellationException){ throw e }
            catch(e: Exception){ failure=(e as? MarketIssue)?.hint ?: marketHint(0,null) }
        }
        val m=market
        val fresh=m?.fresh(now)==true
        fun reset(i:Int) { guide=false;tab=i;card="";error="";inspecting=false;scope.launch { scroll.scrollTo(0) } }
        BackHandler(q!=null || inspecting || guide){ reset(tab) }
        Column(Modifier.fillMaxSize().background(Paper).safeDrawingPadding().imePadding()) {
            Column(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=12.dp)) {
                Brand()
                Row(Modifier.fillMaxWidth().padding(top=12.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    listOf(1 to "Check a quote",0 to "Make a quote").forEach { (i,s) ->
                        FilterChip(selected=tab==i,onClick={reset(i)},label={Text(s,fontWeight=FontWeight.Bold)},
                            modifier=Modifier.weight(1f).heightIn(min=48.dp),colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Lemon,selectedLabelColor=Ink))
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(start=20.dp,end=20.dp,bottom=40.dp),
                verticalArrangement=Arrangement.spacedBy(14.dp)) {
                if(error.isNotBlank()) Panel(Color(0xffffe3d7)){ Text(error,Modifier.semantics { liveRegion=LiveRegionMode.Polite },color=Rust) }
                if(guide) Walkthrough({reset(1)},{reset(0)}){scope.launch{scroll.scrollTo(0)}}
                else if(q!=null) {
                    val time=q.timeState(now)
                    val matches=pin==q.signer
                    Panel(if(time=="Open") Lilac else Color(0xffffe3d7)) {
                        Tag("Wallet signature valid")
                        Note(if(time=="Open") "Offer open · "+((q.expires-now+59)/60)+" min or less" else "Offer status · "+time,if(time=="Open") Ink else Rust)
                        if(tab==1) Note(when { matches->"Pinned wallet matches · Confirm the shop separately"; pin!=null->"Warning · This wallet differs from your pin. Confirm the seller before relying on the quote."; else->"Shop unverified · Check the wallet address in person." },if(matches) Green else Rust)
                        Title(q.item)
                        Text(q.units+" "+symbol(q.mint),fontSize=24.sp,fontWeight=FontWeight.Bold)
                        Note("Seller’s price   $"+q.dollars.toBigDecimal().fixed()+" USD")
                        if(tab==0) {
                            val bitmap=remember(card){code(card).asImageBitmap()}
                            Image(bitmap,"Signed quote QR. Use Share signed text below for a text copy.",Modifier.fillMaxWidth().aspectRatio(1f))
                        }
                        Note("Expires "+utc(q.expires)+". Quote only. No funds move.")
                    }
                    if(tab==0){
                        Action("Check this card on this phone"){open(card)}
                        OutlinedButton(onClick={
                            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,card),"Share public quote"))
                        }){Text("Share signed text")}
                    }
                    if(tab==1 && !fresh) Note(if(m!=null) "Price expired. Refresh below." else if(failure!=null) "Signature checked. No current price comparison." else "Checking current market…")
                    if(m!=null && fresh) {
                        val units=q.units.toBigDecimal()
                        val gap=m.gap(units,q.dollars.toBigDecimal())
                        val precise=units.stripTrailingZeros().scale()<=m.decimals
                        Panel(if(!precise || gap.abs()>=5.toBigDecimal()) Color(0xffffe3d7) else Lemon) {
                            Tag(if(time=="Open") "Current comparison" else "For reference only · "+time)
                            Title("$"+(units*m.usd).fixed()+" at market")
                            val delta=units*m.usd-q.dollars.toBigDecimal()
                            Note(if(delta.signum()==0) "Matches the listed price at this reference." else
                                "$"+delta.abs().fixed()+" "+(if(delta.signum()<0) "below" else "above")+" the listed price ("+(if(gap.signum()>0) "+" else "")+gap.fixed()+"%).")
                            Note("Fetched "+utc(m.at)+" · Before fees. Provider data may lag.")
                            if(!precise) Note("Invalid precision for this mint. Reject this quote.",Rust)
                            m.comparison(q,now)?.let { Note(it,Ink) }
                            if(gap.abs()>=5.toBigDecimal()) Note("Review the difference before paying.",Rust)
                            var math by rememberSaveable(card){ mutableStateOf(false) }
                            TextButton(onClick={math=!math}) { Text(if(math)"Hide calculation" else "How was this calculated?") }
                            if(math) Note(calculation(q,m.usd))
                        }
                    }
                    if(tab==1) Panel {
                        Tag("Compare two quotes")
                        if(first!=null){
                            Note(compareOffers(first,q,now,m))
                            OutlinedButton(onClick={saved=""}){Text("Clear first quote")}
                        }
                        if(first!=q) Action(if(first==null)"Keep as first quote" else "Replace first quote"){
                            saved=card;reset(1)
                        }
                        Note("Compare the same item, listed price and mint. The first quote stays in this session.")
                    }
                    Panel {
                        Tag(when { matches->"Pinned wallet matches";pin!=null->"Different wallet";else->"Unknown seller" },if(matches) Green else Rust)
                        Note("The signature binds the terms to this wallet. Confirm the seller’s full address in person.")
                        SelectionContainer { Text(q.signer) }
                        if(pin!=null && !matches) Note("Pinned address: "+pin,Rust)
                        TextButton(onClick={pin=if(pin==null) q.signer else null;prefs.edit().putString("pin",pin).apply()}) {
                            Text(if(pin==null)"I checked the address · Pin wallet" else "Forget pinned wallet")
                        }
                        Tag("Exact mint")
                        SelectionContainer { Text(q.mint) }
                        GenesisPanel(q.signer)
                    }
                    OutlinedButton(onClick={pasted=card;reset(1);inspecting=true}) { Text("Inspect a copy of the signed text") }
                    if(m!=null) Evidence(m,q.units.toBigDecimal(),now)
                    TextButton(onClick={reset(tab)}){Text("Close card")}
                } else if(tab==0) {
                    Title("Price an item")
                    Note("Sign a five-minute offer. No payment or wallet balance is needed.")
                    if(failure!=null) Note(failure!!,Rust)
                    if(last!=null) TextButton(onClick={open(last!!,true)}) { Text("Reopen last signed card") }
                    Panel {
                        OutlinedTextField(item,{item=it.take(32)},label={Text("Item")},singleLine=true,modifier=Modifier.fillMaxWidth())
                        OutlinedTextField(dollars,{dollars=it.take(12);ask=""},label={Text("Listed price · USD")},singleLine=true,
                            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth())
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            listOf("SKR","USDC","Mint").forEachIndexed { i,s ->
                                FilterChip(token==i,{token=i;ask="";requested=""},{Text(s)})
                            }
                        }
                        if(token==2) {
                            OutlinedTextField(custom,{custom=it.take(48);ask="";requested=""},label={Text("Solana mint address")})
                            OutlinedButton(enabled=runCatching{keyBytes(mint)}.isSuccess,onClick={requested=mint;refresh++}){Text("Look up mint")}
                        }
                        Note("Mainnet  /  "+mint)
                    }
                    val price=runCatching { number(dollars,2) }.getOrNull()
                    val suggested=if(m!=null && price!=null) m.units(price) else ""
                    val amount=if(ask.isBlank()) suggested else ask
                    val units=runCatching{number(amount,m?.decimals ?: 0)}.getOrNull()
                    if(m!=null && suggested.isNotEmpty()) {
                        Panel(Lemon) {
                            Tag(if(fresh)"At the reference price" else "Refresh before signing")
                            Title(suggested+" "+symbol(mint))
                            OutlinedTextField(ask,{ask=it.take(40)},label={Text("Custom token amount (optional)")},singleLine=true,
                                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth())
                            if(units!=null && price!=null) Note("Your quote   "+units.plain()+"   /   "+m.gap(units,price).fixed()+"% vs listed price")
                            if(!fresh) OutlinedButton(onClick={refresh++}) { Text("Refresh price") }
                            if(units!=null) m.cautions(units).forEach { Note(it,Rust) }
                        }
                    }
                    val address=state.address
                    if(address==null) Action("Connect Solana wallet",!state.isLoading){wallet.connect(this@MainActivity)}
                    else {
                        val draft=runCatching { Quote(address,mint,item.trim(),price!!.plain(),units!!.plain(),now) }.getOrNull()
                        if(draft==null) Note("Enter a short English item name, a positive USD price and a valid token amount.",Rust)
                        Action("Sign quote  ·  No transfer",fresh && draft!=null && !state.isLoading) {
                            val fixed=draft!!
                            if(!m!!.fresh(System.currentTimeMillis()/1000)){refresh++;return@Action}
                            wallet.signMessage(this@MainActivity,fixed.message()){ open(fixed.seal(it),true) }
                        }
                        TextButton(onClick={wallet.disconnect()},enabled=!state.isLoading){Text(address.short()+"   /   Disconnect")}
                    }
                    state.message?.let { Note(it,Rust) }
                    if(m!=null) Evidence(m,units,now)
                } else if(inspecting) {
                    Title("Signed text")
                    Note("This is a copy. Change one digit and verify again to see what the signature protects.")
                    Action("Verify this copy"){open(pasted)}
                    OutlinedTextField(pasted,{pasted=it.take(901)},modifier=Modifier.fillMaxWidth(),
                        textStyle=LocalTextStyle.current.copy(fontSize=14.sp,lineHeight=18.sp))
                } else {
                    Title("Check before you pay")
                    Note("Verify a signed offer, check the price or compare two quotes. Confirm the shop separately.")
                    if(first!=null) Panel(Lemon){
                        Tag("First quote saved")
                        Note(first.item+" · "+first.units+" "+symbol(first.mint)+" · "+first.signer.short())
                        Note("Open a second quote below to compare.")
                        TextButton(onClick={open(saved)}){Text("View first quote")}
                        TextButton(onClick={saved=""}){Text("Clear first quote")}
                    } else Panel(Lemon){
                        Tag("Try it offline")
                        Note("Can a signed $5 quote cost you $6?")
                        Action("Try two sample quotes · 60 seconds"){guide=true;scope.launch{scroll.scrollTo(0)}}
                    }
                    Panel(Lilac) {
                        Tag("From a seller")
                        Action("Scan a quote QR"){
                            scanner.launch(ScanOptions().setCaptureActivity(PortraitScanner::class.java).setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                .setPrompt("Fit the entire Boothmark square inside the frame").setBeepEnabled(false).setOrientationLocked(false))
                        }
                        OutlinedButton(onClick={picker.launch("image/*")}){Text("Open QR image")}
                    }
                    Panel {
                        Tag("From a message")
                        OutlinedTextField(pasted,{pasted=it.take(901)},label={Text("Paste signed text")},maxLines=5,modifier=Modifier.fillMaxWidth())
                        Action("Verify signature",pasted.isNotBlank()){open(pasted)}
                    }
                    if(last!=null) TextButton(onClick={open(last!!)}){Text("Check my last card")}
                }
                if(lookup!=null && !guide) {
                    if(m==null && (failure==null || tab==1 || q!=null)) Note(failure ?: "Checking mint and pools…",if(failure!=null) Rust else Muted)
                    if(m!=null && !fresh) Note("Reference timed out or device clock differs. Refresh for a new comparison.",Rust)
                    OutlinedButton(onClick={refresh++}){Text("Refresh market")}
                }
                HorizontalDivider()
                Note("Anyone can copy a quote. Confirm the seller and expiry. Boothmark never sends a payment.")
                var privacy by rememberSaveable { mutableStateOf(false) }
                TextButton(onClick={privacy=!privacy}){Text(if(privacy)"Hide data use" else "How Boothmark uses data")}
                if(privacy) Note("Signature checks and practice run on this phone. Market checks send the mint to our Cloudflare service, which queries CoinGecko and PublicNode. An optional Genesis Token check sends the signer address directly to the public Solana mainnet RPC. Network providers see connection details. Sharing sends the full quote to the app you choose. The last issued quote, wallet pin and wallet authorization can remain on this phone. Clear app storage to remove them.")
                if(BuildConfig.ORIGIN.startsWith("http:")) Note("Local test build · Requires the Boothmark server over ADB.")
            }
            Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) { Credit() }
        }
    }
}


