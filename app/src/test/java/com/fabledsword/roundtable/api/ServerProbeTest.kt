package com.fabledsword.roundtable.api

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

/**
 * Whether an address is one of ours, asked before a password is typed anywhere.
 *
 * The point of the check is its failure cases: a domain that answers with
 * something else, and a domain that answers with nothing. Neither should
 * surface as "couldn't sign in" after the credentials have already been sent.
 */
class ServerProbeTest {

    private lateinit var server: MockWebServer
    private lateinit var probe: ServerProbe

    @BeforeEach
    fun setUp() {
        server = MockWebServer()
        server.start()
        probe = ServerProbe(OkHttpClient(), Json { ignoreUnknownKeys = true })
    }

    @AfterEach
    fun tearDown() {
        // One test kills the server itself to make an address with nothing
        // behind it; shutting a dead one down again is not an error worth
        // failing the suite over.
        runCatching { server.shutdown() }
    }

    private fun base(): String = server.url("/").toString().trimEnd('/')

    @Test
    fun `a roundtable server is recognised by its marker`() = runTest {
        server.enqueue(MockResponse().setBody("""{"service":"roundtable"}"""))
        assertEquals(ServerCheck.Reachable, probe.check(base()))
        assertEquals("/api/config", server.takeRequest().path)
    }

    @Test
    fun `a server too old to carry the marker is still one of ours`() = runTest {
        // Refusing these would lock members out of their own community until the
        // operator upgraded, which is a worse failure than the one being fixed.
        server.enqueue(MockResponse().setBody("""{"registration_mode":"invite","voice_enabled":true}"""))
        assertEquals(ServerCheck.Reachable, probe.check(base()))
    }

    @Test
    fun `a host that answers with something else is refused`() = runTest {
        server.enqueue(MockResponse().setBody("<html><body>hello</body></html>"))
        assertEquals(ServerCheck.NotRoundtable, probe.check(base()))
    }

    @Test
    fun `valid json that says nothing about roundtable is refused`() = runTest {
        // A 200 is not an answer — plenty of hosts return one for any path.
        server.enqueue(MockResponse().setBody("""{"ok":true}"""))
        assertEquals(ServerCheck.NotRoundtable, probe.check(base()))
    }

    @Test
    fun `a 404 is refused`() = runTest {
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"service":"roundtable"}"""))
        assertEquals(ServerCheck.NotRoundtable, probe.check(base()))
    }

    @Test
    fun `an address with nothing behind it is unreachable`() = runTest {
        val dead = base()
        server.shutdown()
        assertEquals(ServerCheck.Unreachable, probe.check(dead))
    }
}
