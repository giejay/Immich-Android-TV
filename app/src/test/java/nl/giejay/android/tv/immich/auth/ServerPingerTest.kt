package nl.giejay.android.tv.immich.auth

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Before
import org.junit.Test

class ServerPingerTest {
    private val server = MockWebServer()
    private val pinger = ServerPinger(clientFor = { OkHttpClient() })

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.shutdown()

    private fun host() = server.url("/").toString().trimEnd('/')

    @Test
    fun reportsReachableWhenTheServerAnswersPong() = runTest {
        server.enqueue(MockResponse().setBody("""{"res":"pong"}"""))

        assertThat(pinger.check(host(), disableSsl = false)).isEqualTo(ServerCheck.Reachable)
        assertThat(server.takeRequest().path).isEqualTo("/api/server/ping")
    }

    @Test
    fun reportsNotImmichWhenAWebPageAnswersWith200() = runTest {
        server.enqueue(MockResponse().setBody("<html><body>Immich login</body></html>"))

        assertThat(pinger.check(host(), disableSsl = false)).isEqualTo(ServerCheck.NotImmich)
    }

    @Test
    fun reportsTheHttpStatusWhenTheServerRejectsThePing() = runTest {
        server.enqueue(MockResponse().setResponseCode(502))

        assertThat(pinger.check(host(), disableSsl = false)).isEqualTo(ServerCheck.HttpError(502))
    }

    @Test
    fun reportsUnreachableWhenTheConnectionDrops() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))

        assertThat(pinger.check(host(), disableSsl = false)).isEqualTo(ServerCheck.Unreachable)
    }

    @Test
    fun reportsAnInvalidAddressInsteadOfThrowing() = runTest {
        assertThat(pinger.check("http:", disableSsl = false)).isEqualTo(ServerCheck.InvalidAddress)
        assertThat(pinger.check("", disableSsl = false)).isEqualTo(ServerCheck.InvalidAddress)
    }

    @Test
    fun readsOnlyTheStartOfAHugeReply() = runTest {
        server.enqueue(MockResponse().setBody("<html>" + "x".repeat(2_000_000)))

        assertThat(pinger.check(host(), disableSsl = false)).isEqualTo(ServerCheck.NotImmich)
    }

    @Test
    fun interpretsOnlyAJsonPongAsReachable() {
        assertThat(interpretPingResponse(200, """{"res":"pong"}""")).isEqualTo(ServerCheck.Reachable)
        assertThat(interpretPingResponse(200, """{"res":"nope"}""")).isEqualTo(ServerCheck.NotImmich)
        assertThat(interpretPingResponse(200, "[]")).isEqualTo(ServerCheck.NotImmich)
        assertThat(interpretPingResponse(200, null)).isEqualTo(ServerCheck.NotImmich)
        assertThat(interpretPingResponse(404, """{"res":"pong"}""")).isEqualTo(ServerCheck.HttpError(404))
    }
}
