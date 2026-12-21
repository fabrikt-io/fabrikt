package com.cjbooms.fabrikt.clients

import com.example.schematypemapping.MerchantId
import com.example.schematypemapping.client.MerchantsOrdersClient
import com.example.schematypemapping.models.MerchantOrders
import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.aResponse
import com.github.tomakehurst.wiremock.client.WireMock.get
import com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.options
import okhttp3.OkHttpClient
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.kotlinModule
import java.util.UUID

class SchemaTypeMappingClientTest {
    private val merchant = "0f8fad5b-d9cb-469f-a165-70867728950e"
    private val partnerA = "7c9e6679-7425-40de-944b-e07fc1f90ae7"
    private val partnerB = "16fd2706-8baf-433b-82eb-8c7fada847da"
    private val reseller = "6ba7b810-9dad-11d1-80b4-00c04fd430c8"

    @Test
    fun `mapped schema types reach the wire as their raw values`() {
        val server = WireMockServer(options().dynamicPort())
        server.start()
        try {
            server.stubFor(
                get(urlPathEqualTo("/merchants/$merchant/orders")).willReturn(
                    aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("""{"merchant_id":"$merchant","partner_ids":["$partnerA","$partnerB"],"partner_ids_by_region":{"eu":"$partnerA"}}"""),
                ),
            )
            val mapper = JsonMapper.builder().addModule(kotlinModule()).build()

            val response =
                MerchantsOrdersClient(mapper, server.baseUrl(), OkHttpClient())
                    .getMerchantOrders(merchantId(merchant), listOf(merchantId(partnerA), merchantId(partnerB)), merchantId(reseller))

            val request = server.findAll(getRequestedFor(urlPathEqualTo("/merchants/$merchant/orders"))).single()
            assertThat(request.url).isEqualTo("/merchants/$merchant/orders?partner_ids=$partnerA&partner_ids=$partnerB")
            assertThat(request.getHeader("X-Reseller-Id")).isEqualTo(reseller)
            assertThat(response.data).isEqualTo(
                MerchantOrders(merchantId(merchant), listOf(merchantId(partnerA), merchantId(partnerB)), mapOf("eu" to merchantId(partnerA))),
            )
        } finally {
            server.stop()
        }
    }

    private fun merchantId(value: String) = MerchantId(UUID.fromString(value))
}
