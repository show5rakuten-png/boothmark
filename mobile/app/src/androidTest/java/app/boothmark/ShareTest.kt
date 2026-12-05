package app.boothmark

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.math.BigInteger
import java.security.SecureRandom
import org.bouncycastle.math.ec.rfc8032.Ed25519
import org.junit.Rule
import org.junit.Test

// Synthetic keys live only in the instrumentation process. This tests the receiver,
// independently of the manual Fake Wallet connection and signing test.
class ShareTest {
    @get:Rule val compose = createEmptyComposeRule()

    private fun address(key: ByteArray): String {
        val alphabet="123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz"
        var n=BigInteger(1,key)
        var result=""
        while(n.signum()>0) {
            val (q,r)=n.divideAndRemainder(BigInteger.valueOf(58))
            result=alphabet[r.toInt()]+result
            n=q
        }
        return "1".repeat(key.takeWhile{it.toInt()==0}.size)+result
    }
    private fun card(): String {
        val secret=ByteArray(32).also { SecureRandom().nextBytes(it) }
        val public=ByteArray(32)
        Ed25519.generatePublicKey(secret,0,public,0)
        val q=Quote(address(public),SKR,"Fixture coffee","5","625",System.currentTimeMillis()/1000)
        val msg=q.message().encodeToByteArray()
        val sig=ByteArray(64)
        Ed25519.sign(secret,0,msg,0,msg.size,sig,0)
        return q.seal(sig)
    }
    private fun checkShare(text:String,expected:String) {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val i=Intent(ctx,MainActivity::class.java).setAction(Intent.ACTION_SEND)
            .setType("text/plain").putExtra(Intent.EXTRA_TEXT,text).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ActivityScenario.launch<MainActivity>(i).use {
            compose.onNodeWithText(expected,substring=true).assertIsDisplayed()
        }
    }
    @Test fun signedShareOpens() = checkShare(card(),"Fixture coffee")
    @Test fun alteredShareFails() = checkShare(card().replace("625","626"),"Cannot verify this card")
}

