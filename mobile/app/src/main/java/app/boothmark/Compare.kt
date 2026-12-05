package app.boothmark

import java.math.BigDecimal

// Compare exact quantities without needing two market observations or a network.
fun compareOffers(a: Quote, b: Quote, now: Long, reference: Market? = null): String {
    if (a == b) return "This is the saved quote. Open a different signed quote to compare."
    if (a.mint != b.mint) return "Different token mints. Token counts cannot be compared."
    if (!a.item.equals(b.item,true) || a.dollars.toBigDecimal() != b.dollars.toBigDecimal())
        return "Compare the same item and listed USD price. Check size and quantity in person."
    val expired = a.timeState(now)!="Open" || b.timeState(now)!="Open"
    val diff=b.units.toBigDecimal()-a.units.toBigDecimal()
    val token=symbol(a.mint)
    val value=reference?.takeIf { it.mint==a.mint && it.fresh(now) }
    if (value!=null && listOf(a,b).any { it.units.toBigDecimal().stripTrailingZeros().scale()>value.decimals })
        return "Invalid token precision. Ask for corrected terms."
    val direction=if(diff.signum()>0) "more" else "less"
    val result=if(diff.signum()==0) "Both ask for the same amount." else
        "The second asks for ${diff.abs().plain()} $token $direction." +
            (if(value!=null && !expired) " Difference at one reference price: $"+(diff.abs()*value.usd).fixed()+" before fees." else "")
    return (if(expired) "Historical comparison only. At least one quote is outside its time window.\n" else "") +
        "First   ${a.units} $token   ·   ${a.signer.short()}\nSecond   ${b.units} $token   ·   ${b.signer.short()}\n$result\n" +
        (if(a.signer==b.signer) "Same signing wallet." else "Different signing wallets.") +
        " Confirm the shop, quantity and fees separately."
}

fun calculation(q: Quote, usd: BigDecimal): String {
    val value=q.units.toBigDecimal()*usd
    val price=q.dollars.toBigDecimal()
    return "${q.units} × $${usd.plain()} = $${value.plain()}\n" +
        "($${value.plain()} − $${price.fixed()}) ÷ $${price.fixed()} × 100 = " +
        (value-price).movePointRight(2).divide(price,2,java.math.RoundingMode.HALF_UP).fixed()+"%\n" +
        "Positive means above the listed price. Calculations use unrounded values and exclude fees."
}
