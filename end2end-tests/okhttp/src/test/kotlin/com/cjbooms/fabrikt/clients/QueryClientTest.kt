package com.cjbooms.fabrikt.clients

import com.example.query.client.SearchClient
import com.example.query.models.SearchRequest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.kotlinModule

class QueryClientTest {
    private class Sent(val method: String, val body: String, val contentType: String?)

    private val mapper = JsonMapper.builder().addModule(kotlinModule()).build()
    private val sent = mutableListOf<Sent>()
    private val http =
        OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                sent += Sent(request.method, request.body?.let { Buffer().also(it::writeTo).readUtf8() }.orEmpty(), request.body?.contentType()?.toString())
                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("""{"name":"Alice"}""".toResponseBody("application/json".toMediaType()))
                    .build()
            }.build()

    @Test
    fun `QUERY operation sends its JSON body and decodes the response while GET stays bodiless`() {
        val client = SearchClient(mapper, "http://localhost", http)

        assertThat(client.search(SearchRequest(name = "Alice")).data?.name).isEqualTo("Alice")
        client.getSearch()

        assertThat(sent.map { it.method }).containsExactly("QUERY", "GET")
        assertThat(sent[0].body).isEqualTo("""{"name":"Alice"}""")
        assertThat(sent[0].contentType).startsWith("application/json")
        assertThat(sent[1].body).isEmpty()
    }
}
