package io.github.isatten.hatiles

import java.io.IOException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class HaClientTest {
    private val local = MockWebServer()
    private val external = MockWebServer()

    @Before fun start() { local.start(); external.start() }
    @After fun stop() { local.close(); external.close() }

    private fun MockWebServer.base() = url("/").toString().trimEnd('/')
    private fun client() = HaClient(listOf(local.base(), external.base()), "secret")
    private fun ok(body: String) = MockResponse(body = body)

    @Test fun readsStateFromTheLocalAddress() = runBlocking {
        local.enqueue(ok("""{"entity_id":"cover.a","state":"open","last_changed":"1970-01-01T01:00:01.500000+01:00"}"""))
        assertEquals(local.base() to mapOf("cover.a" to Reading("open", 1_500L)), client().states(listOf("cover.a")))
        assertEquals("Bearer secret", local.takeRequest().headers["Authorization"])
        assertEquals(0, external.requestCount)
    }

    @Test fun fallsBackWhenSomethingElseAnswersLocally() = runBlocking {
        local.enqueue(ok("<html>router</html>"))
        external.enqueue(ok("""{"state":"closed"}"""))
        assertEquals(external.base(), client().states(listOf("cover.a")).first)
    }

    @Test fun missingEntityIsUnavailable() = runBlocking {
        local.enqueue(MockResponse(code = 404, body = """{"message":"Entity not found."}"""))
        assertEquals(mapOf("cover.a" to Reading("unavailable")), client().states(listOf("cover.a")).second)
    }

    @Test fun reportsARejectedToken() {
        local.enqueue(MockResponse(code = 401, body = "401: Unauthorized"))
        external.enqueue(MockResponse(code = 401, body = "401: Unauthorized"))
        assertThrows(AuthException::class.java) { runBlocking { client().states(listOf("cover.a")) } }
    }

    @Test fun actionIsSentOnceEvenIfTheConnectionDrops() {
        local.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.CloseSocket()).build())
        local.enqueue(ok("[]"))
        assertThrows(UnconfirmedException::class.java) {
            runBlocking { client().call(local.base(), "cover", "toggle", "cover.a") }
        }
        assertEquals(1, local.requestCount)
        assertEquals(0, external.requestCount)
        val request = local.takeRequest()
        assertEquals("/api/services/cover/toggle", request.url.encodedPath)
        assertEquals("""{"entity_id":"cover.a"}""", request.body?.utf8())
    }

    @Test fun serverErrorOnActionIsReported() {
        local.enqueue(MockResponse(code = 500))
        assertThrows(IOException::class.java) { runBlocking { client().call(local.base(), "lock", "unlock", "lock.a") } }
    }

    @Test fun normalizesUrls() {
        assertEquals("http://192.168.1.5:8123", HaClient.normalizeUrl(" 192.168.1.5:8123/ "))
        assertEquals("https://ha.example.org", HaClient.normalizeUrl("https://ha.example.org"))
        assertEquals("", HaClient.normalizeUrl(" "))
        assertNull(HaClient.normalizeUrl("ftp://x"))
    }

    @Test fun parsesSubscriptionEvents() {
        fun parse(s: String) = HaMessages.statesIn(Json.parseToJsonElement(s).jsonObject)
        assertEquals(mapOf("cover.a" to Reading("open")), parse("""{"id":1,"type":"event","event":{"a":{"cover.a":{"s":"open","a":{}}}}}"""))
        assertEquals(mapOf("cover.a" to Reading("closing", 1_500L)), parse("""{"event":{"c":{"cover.a":{"+":{"s":"closing","lc":1.5}}}}}"""))
        assertEquals(emptyMap<String, Reading>(), parse("""{"event":{"c":{"cover.a":{"+":{"a":{"x":1}}}}}}"""))
        assertEquals(mapOf("cover.a" to Reading("unavailable")), parse("""{"event":{"r":["cover.a"]}}"""))
        assertEquals(emptyMap<String, Reading>(), parse("""{"id":1,"type":"result","success":true}"""))
    }
}
