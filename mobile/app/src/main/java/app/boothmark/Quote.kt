package app.boothmark

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.util.Base64
import java.util.UUID
import org.bouncycastle.math.ec.rfc8032.Ed25519

const val SKR = "SKRbvo6Gf7GondiT3BbTfuRDPqLWei4j2Qy2NPGZhW3"
const val USDC = "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v"
private const val alphabet = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz"
fun keyBytes(s: String): ByteArray {
    require(s.length in 32..44)
    val n = s.fold(BigInteger.ZERO) { a, c ->
        val d = alphabet.indexOf(c)
        require(d >= 0)
        a * BigInteger.valueOf(58) + BigInteger.valueOf(d.toLong())
    }
    val raw = n.toByteArray().dropWhile { it.toInt() == 0 }.toByteArray()
    val bytes = ByteArray(s.takeWhile { it == '1' }.length) + raw
    require(bytes.size == 32)
    return bytes
}
fun String.short() = take(6) + "…" + takeLast(5)
fun symbol(mint: String) = when (mint) { SKR -> "SKR"; USDC -> "USDC"; else -> "Custom SPL" }
fun BigDecimal.plain(): String = stripTrailingZeros().toPlainString()
fun BigDecimal.fixed(n: Int = 2): String = setScale(n, RoundingMode.HALF_UP).toPlainString()
fun number(s: String, scale: Int): BigDecimal {
    require(s.matches(Regex("[0-9]{1,20}([.][0-9]{1,18})?")))
    return s.toBigDecimal().also { require(it.signum() > 0 && it.stripTrailingZeros().scale() <= scale) }
}
data class Market(val mint: String, val decimals: Int, val usd: BigDecimal, val low: BigDecimal,
    val high: BigDecimal, val pools: Int, val active: Int, val largest: Long, val freeze: Boolean,
    val slot: Long, val at: Long) {
    fun fresh(now: Long) = now - at in -15L..90L
    fun units(dollars: BigDecimal) = dollars.divide(usd, decimals, RoundingMode.UP).plain()
    fun comparison(q: Quote, now: Long): String? {
        if (q.mint != mint || !fresh(now) || q.timeState(now) != "Open") return null
        val asked = q.units.toBigDecimal()
        if (asked.stripTrailingZeros().scale() > decimals) return null
        val reference = units(q.dollars.toBigDecimal()).toBigDecimal()
        val extra = asked - reference
        if (extra.signum() <= 0) return null
        return "At the listed price · ${reference.plain()} ${symbol(mint)}\n" +
            "The seller asks for ${extra.plain()} more. You can ask for a new signed quote."
    }
    fun gap(units: BigDecimal, dollars: BigDecimal) =
        (units * usd - dollars).movePointRight(2).divide(dollars, 6, RoundingMode.HALF_UP)
    fun cautions(units: BigDecimal) = buildList {
        if (pools < 2) add("Only one usable pool. No cross-pool comparison.")
        if (active < pools) add("Some pools lack positive one-hour volume.")
        if (high > low * BigDecimal("1.03")) add("Sampled pool prices differ by over 3%.")
        if (usd < low * BigDecimal("0.97") || usd > high * BigDecimal("1.03")) add("Reference lies outside the pool range by over 3%.")
        if (units * usd * BigDecimal(100) > largest.toBigDecimal()) add("Size exceeds 1% of the largest sampled reserve. Execution could differ.")
        if (freeze) add("A freeze authority exists for this mint.")
    }
}

private const val header = "Boothmark v1 | Solana mainnet | Quote only. No transfer. | Powered by Coingecko API https://www.coingecko.com/en/api/"

// MWA sign_messages returns the message followed by its signature. Some wallets
// return only the signature. Both paths still require Ed25519 verification in verify().
fun detach(message: ByteArray, result: ByteArray): ByteArray {
    if (result.size == 64) return result
    require(result.size == message.size + 64 && result.copyOfRange(0,message.size).contentEquals(message))
    return result.copyOfRange(message.size,result.size)
}
data class Quote(val signer: String, val mint: String, val item: String, val dollars: String,
    val units: String, val issued: Long, val id: String = UUID.randomUUID().toString()) {
    val expires get() = issued + 300
    fun timeState(now: Long) = when {
        now < issued - 15 -> "Check clock"
        now >= expires -> "Expired"
        else -> "Open"
    }
    init {
        keyBytes(signer)
        keyBytes(mint)
        require(item.matches(Regex("[A-Za-z0-9][A-Za-z0-9 .&/'()_-]{0,31}")) && item == item.trim())
        require(number(dollars, 2).plain() == dollars && dollars.toBigDecimal() <= BigDecimal("999999.99"))
        require(number(units, 18).plain() == units)
        require(issued in 1..4102444800L && UUID.fromString(id).toString() == id)
    }
    fun message() = listOf(header, "Seller $signer", "Item $item", "USD $dollars",
        "Units $units", "Mint $mint", "Issued UTC seconds $issued", "Expires UTC seconds $expires", "ID $id").joinToString("\n")
    fun seal(signature: ByteArray) = message() + "\nSignature " + Base64.getUrlEncoder().withoutPadding().encodeToString(signature)
}
fun verify(text: String): Quote {
    require(text.length in 100..900)
    val lines = text.split('\n')
    require(lines.size == 10)
    fun field(i: Int) = lines[i].substringAfter(' ')
    val q = Quote(field(1),field(5),field(2),field(3),field(4),
        lines[6].substringAfterLast(' ').toLong(),field(8))
    val signature = Base64.getUrlDecoder().decode(field(9))
    require(signature.size == 64 && q.seal(signature) == text)
    val key = keyBytes(q.signer)
    val bytes = q.message().encodeToByteArray()
    require(Ed25519.validatePublicKeyFull(key,0) && Ed25519.verify(signature,0,key,0,bytes,0,bytes.size))
    return q
}


