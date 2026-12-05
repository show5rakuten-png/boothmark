package app.boothmark

import org.junit.Assert.assertTrue
import org.junit.Test

class MarketHintTest {
    @Test fun buyerCanSeeExactExcessAtMintPrecision() {
        val price="0.03".toBigDecimal()
        val m=Market(SKR,2,price,price,price,2,2,20000,false,1,1000)
        val q=Quote(USDC,SKR,"Coffee","5","180",1000)
        val text=m.comparison(q,1001)!!
        assertTrue(text.contains("166.67 SKR") && text.contains("13.33 more"))
        assertTrue(m.comparison(q.copy(units="166.67"),1001)==null)
        assertTrue(m.comparison(q.copy(units="180.001"),1001)==null)
        assertTrue(m.comparison(q.copy(mint=USDC),1001)==null)
        assertTrue(m.comparison(q,1091)==null)
        assertTrue(m.copy(at=1300).comparison(q,1300)==null)
    }
    @Test fun pausesShowBoundedWait() {
        assertTrue(marketHint(429,45).contains("45 seconds"))
        assertTrue(marketHint(503,121).contains("3 minutes"))
        assertTrue(marketHint(503,Int.MAX_VALUE).contains("1440 minutes"))
    }
    @Test fun failuresAreActionable() {
        assertTrue(marketHint(422,null).contains("mint"))
        assertTrue(marketHint(502,null).contains("connection"))
    }
}
