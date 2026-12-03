package com.mawja.player.security

import okhttp3.OkHttpClient
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.Request
import okio.Buffer
import okio.GzipSink
import okio.buffer
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class NetworkLimitsTest {
    @Test fun acceptsSmallAndExactLimit() {
        assertEquals("abcd", "abcd".toResponseBody().readTextLimited(4))
        assertEquals("", "".toResponseBody().readTextLimited(4))
    }
    @Test fun preservesBomDecoding() { assertEquals("ok", "\uFEFFok".toResponseBody().readTextLimited(16)) }
    @Test(expected = IOException::class) fun rejectsAdvertisedOversize() {
        "12345".toResponseBody().readTextLimited(4)
    }
    @Test(expected = IOException::class) fun rejectsChunkedOversize() {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setChunkedBody("x".repeat(1025), 17)); server.start()
            OkHttpClient().newCall(Request.Builder().url(server.url("/feed")).build()).execute().use {
                it.body!!.readTextLimited(1024)
            }
        }
    }
    @Test(expected = IOException::class) fun rejectsDecompressedOversize() {
        MockWebServer().use { server ->
            val compressed = Buffer()
            GzipSink(compressed).buffer().use { it.writeUtf8("x".repeat(16384)) }
            server.enqueue(MockResponse().setHeader("Content-Encoding", "gzip").setBody(compressed)); server.start()
            OkHttpClient().newCall(Request.Builder().url(server.url("/feed")).build()).execute().use {
                it.body!!.readTextLimited(1024)
            }
        }
    }
}
