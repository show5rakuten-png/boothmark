package app.boothmark

import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.Signature
import org.junit.Assert.*
import org.junit.Test

class QuoteTest {
    private val pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair()
    private val bytes = pair.public.encoded.takeLast(32).toByteArray()
    private val alphabet = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz"
    private fun encode(raw: ByteArray): String {
        var n=BigInteger(1,raw)
        var text=""
        while(n.signum()>0) {
            val (q,r)=n.divideAndRemainder(BigInteger.valueOf(58))
            text=alphabet[r.toInt()]+text
            n=q
        }
        return "1".repeat(raw.takeWhile{it.toInt()==0}.size)+text
    }
    private val q=Quote(encode(bytes),SKR,"Cold brew","5","625",1800000000)
    private fun signed(): String {
        val s=Signature.getInstance("Ed25519")
        s.initSign(pair.private)
        s.update(q.message().encodeToByteArray())
        return q.seal(s.sign())
    }
    private val m=Market(SKR,6,"0.008".toBigDecimal(),"0.0079".toBigDecimal(),"0.0081".toBigDecimal(),3,3,50000,false,42,100)
    @Test fun independentJcaSignature() { assertEquals(q,verify(signed())) }
    @Test fun signedQrInsidePhoneSizedPng() {
        val bits=matrix(signed())
        val image=java.awt.image.BufferedImage(720,1440,java.awt.image.BufferedImage.TYPE_INT_RGB)
        for(y in 0 until 1440) for(x in 0 until 720) {
            val inside=x in 60 until 660 && y in 350 until 950
            val dark=inside && bits[(x-60)*bits.width/600,(y-350)*bits.height/600]
            image.setRGB(x,y,if(dark) 0x10131d else 0xffffff)
        }
        val bytes=java.io.ByteArrayOutputStream()
        javax.imageio.ImageIO.write(image,"png",bytes)
        val png=javax.imageio.ImageIO.read(bytes.toByteArray().inputStream())
        val pixels=png.getRGB(0,0,720,1440,null,0,720)
        assertEquals(q,verify(decodePixels(720,1440,pixels)))
    }
    @Test fun walletEnvelope() {
        val msg=q.message().encodeToByteArray()
        val sig=ByteArray(64){it.toByte()}
        assertArrayEquals(sig,detach(msg,msg+sig))
        assertArrayEquals(sig,detach(msg,sig))
        assertThrows(IllegalArgumentException::class.java){detach(msg,ByteArray(msg.size)+sig)}
    }
    @Test fun mutationsFailClosed() {
        val s=signed()
        for(bad in listOf(s.replace("625","626"),s.replace(SKR,USDC),s.replace("Cold","Hot"),
            s.replace("USD 5","USD 8"),s.replace("1800000300","1800000400"),s.replace("Seller","Issuer"),
            s.dropLast(1),s+"=",s+"\nExtra",s.replace(q.signer,"1".repeat(32)),"X".repeat(901)))
            assertThrows(IllegalArgumentException::class.java){ verify(bad) }
    }
    @Test fun expiryAndClockSkew() {
        assertEquals("Open",q.timeState(q.issued-15))
        assertEquals("Check clock",q.timeState(q.issued-16))
        assertEquals("Open",q.timeState(q.expires-1))
        assertEquals("Expired",q.timeState(q.expires))
    }
    @Test fun referenceAgeBoundaries() {
        assertTrue(m.fresh(85));assertFalse(m.fresh(84));assertTrue(m.fresh(190));assertFalse(m.fresh(191))
    }
    @Test fun exactArithmeticAndDirection() {
        assertEquals("625",m.units(5.toBigDecimal()))
        assertEquals("12.00",m.gap(700.toBigDecimal(),5.toBigDecimal()).fixed())
        assertEquals("-20.00",m.gap(500.toBigDecimal(),5.toBigDecimal()).fixed())
        assertEquals("0.333334",m.copy(usd=3.toBigDecimal()).units(1.toBigDecimal()))
    }
    @Test fun maliciousFieldsAndPrecision() {
        for(s in listOf("0","-1","1e3","NaN","1.111"," 5")) assertThrows(IllegalArgumentException::class.java){number(s,2)}
        assertThrows(IllegalArgumentException::class.java){q.copy(item="A\nUSD 999")}
        assertThrows(IllegalArgumentException::class.java){q.copy(mint="0".repeat(32))}
        assertThrows(IllegalArgumentException::class.java){q.copy(dollars="05")}
        assertArrayEquals(ByteArray(32),keyBytes("1".repeat(32)))
        assertEquals(32,keyBytes(USDC).size)
    }
    @Test fun thinMarketWarnings() {
        assertTrue(m.cautions(625.toBigDecimal()).isEmpty())
        val thin=m.copy(pools=1,active=0,freeze=true,largest=20,high="0.009".toBigDecimal())
        assertEquals(5,thin.cautions(625.toBigDecimal()).size)
    }
}

