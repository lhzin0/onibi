package eu.kanade.tachiyomi.data.library

import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.network.interceptor.CloudflareBypassException
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Test
import java.io.EOFException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.ProtocolException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class SourceUnreachableTest {

    @Test
    fun `network failures and server errors mean the source is unreachable`() {
        UnknownHostException("example.org").isSourceUnreachable() shouldBe true
        ConnectException().isSourceUnreachable() shouldBe true
        SocketTimeoutException().isSourceUnreachable() shouldBe true
        HttpException(503).isSourceUnreachable() shouldBe true
        HttpException(429).isSourceUnreachable() shouldBe true
        SocketException("Connection reset").isSourceUnreachable() shouldBe true
        // The limit for the whole request, that isn't a SocketTimeoutException
        InterruptedIOException("timeout").isSourceUnreachable() shouldBe true
        ProtocolException("unexpected end of stream").isSourceUnreachable() shouldBe true
        IOException("unexpected end of stream", EOFException()).isSourceUnreachable() shouldBe true
        IOException("Failed to bypass Cloudflare", CloudflareBypassException()).isSourceUnreachable() shouldBe true
    }

    @Test
    fun `a site that blocks the access is given pauses, but not one that asks to sign in`() {
        HttpException(403).sourceAnswer() shouldBe SourceAnswer.NO_ANSWER
        HttpException(401).sourceAnswer() shouldBe SourceAnswer.ANSWERED
    }

    @Test
    fun `an extension that sets its own time limit is not taken as canceled`() = runTest {
        val failure = runCatching { withTimeout(10) { delay(20) } }.exceptionOrNull()!!
        failure.sourceAnswer() shouldBe SourceAnswer.NO_ANSWER
    }

    @Test
    fun `wrapped network failures count too`() {
        IllegalStateException("Failed to load chapters", SocketTimeoutException()).isSourceUnreachable() shouldBe true
    }

    @Test
    fun `entry errors don't mean the source is unreachable`() {
        HttpException(404).isSourceUnreachable() shouldBe false
        HttpException(403).isSourceUnreachable() shouldBe false
        IOException("Unexpected end of stream").isSourceUnreachable() shouldBe false
        Exception("No chapters found").isSourceUnreachable() shouldBe false
    }
}
