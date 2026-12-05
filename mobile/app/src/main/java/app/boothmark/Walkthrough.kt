package app.boothmark

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

@Composable fun Walkthrough(onExit:()->Unit,onMake:()->Unit,top:()->Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(step){top()}
    val a=remember { verify(sampleA) }
    val b=remember { verify(sampleB) }
    val rate="0.008".toBigDecimal()
    val altered=remember { runCatching { verify(sampleA.replace("Units 750","Units 759")) }.isFailure }
    Tag("60-second guide   /   ${step+1} of 3")
    LinearProgressIndicator(progress={ (step+1)/3f },modifier=Modifier.fillMaxWidth())
    Note("Offline practice · Two expired test quotes. The example price is fictional. No wallet or payment is needed.")
    Column(Modifier.semantics { liveRegion=LiveRegionMode.Polite },verticalArrangement=Arrangement.spacedBy(12.dp)) {
        when(step){
            0 -> {
                Panel(Lilac){
                    Tag("1   /   Check the signature")
                    Title("Signed, but above the listed price")
                    Note("The wallet signed 750 SKR for a $5 coffee. The Ed25519 signature passed on this phone. The shop is still unverified.")
                }
                Panel(Color(0xffffe3d7)){
                    Tag("Example price   /   +20%")
                    Title("$6.00 for a $5 item")
                    Note(calculation(a,rate))
                }
                Action("Compare a second quote"){step=1}
            }
            1 -> {
                Panel(Lemon){
                    Tag("2   /   Compare signed terms")
                    Title("125 SKR less")
                    Note("Both wallet signatures passed. At the example price, the second quote equals the listed $5. Ask what accounts for the extra $1 in the first.")
                    Note(compareOffers(a,b,4102444800L))
                }
                Action("Change 750 to 759 and verify"){step=2}
            }
            else -> {
                Panel(Color(0xffffe3d7)){
                    Tag("3   /   Test an edit")
                    Title(if(altered) "Edited quote rejected" else "Unexpected verification result")
                    Note("This phone checked the edited message against the original signature. Changing one digit breaks the match. Ask the seller for a new signed quote.")
                }
                Note("Try a real signature with Fake Wallet. Keep Coffee and SKR, connect, sign the message, then check the card on this phone. No funds are needed.")
                Action("Make a live quote"){onMake()}
                TextButton(onClick={step=0}){Text("Restart guide")}
            }
        }
    }
    OutlinedButton(onClick=onExit){Text("Back to quote checker")}
}
