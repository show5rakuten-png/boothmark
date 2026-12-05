package app.boothmark

import org.junit.Assert.*
import org.junit.Test

class BuyerTest {
    private val a=verify(sampleA)
    private val b=verify(sampleB)
    private val t=a.issued+30
    private val price="0.008".toBigDecimal()
    private val m=Market(SKR,6,price,price,price,2,2,10000,false,1,t)
    @Test fun archivedSignaturesAndTamper(){
        assertNotEquals(a.signer,b.signer)
        assertTrue(runCatching { verify(sampleA.replace("Units 750","Units 759")) }.isFailure)
        assertTrue(calculation(a,price).contains("20.00%"))
        assertTrue(calculation(b,price).contains("0.00%"))
    }
    @Test fun compareWithOneReference(){
        assertTrue(compareOffers(a,b,t,m).contains("125 SKR less"))
        assertTrue(compareOffers(a,b,t,m).contains("$1.00"))
        assertTrue(compareOffers(b,a,t,m).contains("125 SKR more"))
    }
    @Test fun offlineComparisonUsesOnlySignedUnits(){
        assertTrue(compareOffers(a,b,t).contains("125 SKR less"))
        assertFalse(compareOffers(a,b,t+91,m).contains("$1.00"))
        assertTrue(compareOffers(a,b,a.expires,m).contains("Historical"))
    }
    @Test fun incompatibleQuotesAreNeverRanked(){
        assertTrue(compareOffers(a,b.copy(mint=USDC),t).contains("Different token"))
        assertTrue(compareOffers(a,b.copy(item="Tea"),t).contains("same item"))
        assertTrue(compareOffers(a,b.copy(dollars="6"),t).contains("same item"))
        assertTrue(compareOffers(a,a,t).contains("saved quote"))
        assertTrue(compareOffers(a,b.copy(units="1.0000001"),t,m).contains("Invalid"))
    }
    private fun fixture():ByteArray=ByteArray(166+68+76).also {
        it[36]=1;it[45]=1;it[165]=1
        it[166]=18;it[168]=64;keyBytes(genesisGroup).copyInto(it,202)
        it[234]=23;it[236]=72;keyBytes(SKR).copyInto(it,238);keyBytes(genesisGroup).copyInto(it,270)
    }
    @Test fun bothGenesisExtensionsMustMatch(){
        assertTrue(genesisMint(fixture(),SKR))
        for(i in listOf(36,44,45,165,166,168,202,234,236,238,270))
            assertFalse(genesisMint(fixture().also{it[i]=(it[i]+1).toByte()},SKR))
        assertFalse(genesisMint(fixture(),USDC))
    }
    @Test fun truncatedGenesisDataFailsClosed(){
        val data=fixture()
        for(i in data.indices)assertFalse(genesisMint(data.copyOf(i),SKR))
    }
}
