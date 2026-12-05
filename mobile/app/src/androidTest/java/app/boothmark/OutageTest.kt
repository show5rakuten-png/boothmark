package app.boothmark

import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class OutageTest {
    private fun failure(status:Int,body:String):Throwable {
        val server=ServerSocket(0,1,InetAddress.getByName("127.0.0.1"))
        val responder=thread {
            server.use { s ->
                s.soTimeout=8000
                s.accept().use { socket ->
                    socket.soTimeout=5000
                    val reader=socket.getInputStream().bufferedReader()
                    while(!reader.readLine().isNullOrEmpty()) Unit
                    socket.getOutputStream().write(("HTTP/1.1 $status Test\r\nRetry-After: 180\r\nContent-Length: ${body.length}\r\nConnection: close\r\n\r\n"+body).encodeToByteArray())
                }
            }
        }
        val port=server.localPort
        val error=runCatching { runBlocking { readMarket(SKR,"http://127.0.0.1:$port") } }.exceptionOrNull()
        responder.join(9000)
        return checkNotNull(error)
    }
    @Test fun pausedServiceHasRetryAdvice(){
        val issue=failure(503,"internal details") as MarketIssue
        assertTrue(issue.hint.contains("3 minutes"))
        assertFalse(issue.hint.contains("internal"))
    }
    @Test fun invalidSuccessCannotBecomeAPrice(){
        assertFalse(failure(200,"{}") is MarketIssue)
    }
}
