package com.cjbooms.fabrikt.clients

import com.example.uribuilderfactory.client.ItemsClient
import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.aResponse
import com.github.tomakehurst.wiremock.client.WireMock.get
import com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.options
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.web.client.RestClient
import org.springframework.web.client.support.RestClientAdapter
import org.springframework.web.service.invoker.HttpServiceProxyFactory
import org.springframework.web.service.invoker.createClient
import org.springframework.web.util.DefaultUriBuilderFactory

class UriBuilderFactoryTest {
    @Test
    fun `each call uses its factory and retains the path and query`() {
        val firstBackend = WireMockServer(options().dynamicPort())
        val secondBackend = WireMockServer(options().dynamicPort())
        val requestUrl = urlEqualTo("/backend/items/item-1?uriBuilderFactory=query")
        val proxyFactory = HttpServiceProxyFactory.builderFor(RestClientAdapter.create(RestClient.create())).build()
        val client = proxyFactory.createClient<ItemsClient>()

        try {
            firstBackend.start()
            secondBackend.start()
            firstBackend.stubFor(get(requestUrl).willReturn(aResponse().withHeader("Content-Type", "text/plain").withBody("first")))
            secondBackend.stubFor(get(requestUrl).willReturn(aResponse().withHeader("Content-Type", "text/plain").withBody("second")))

            val first = client.getItem("item-1", "query", DefaultUriBuilderFactory("${firstBackend.baseUrl()}/backend"))
            val second = client.getItem("item-1", "query", DefaultUriBuilderFactory("${secondBackend.baseUrl()}/backend"))

            assertThat(first).isEqualTo("first")
            assertThat(second).isEqualTo("second")
            firstBackend.verify(1, getRequestedFor(requestUrl))
            secondBackend.verify(1, getRequestedFor(requestUrl))
        } finally {
            secondBackend.stop()
            firstBackend.stop()
        }
    }
}
