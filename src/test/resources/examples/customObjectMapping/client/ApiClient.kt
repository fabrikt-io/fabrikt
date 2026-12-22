package examples.customObjectMapping.client

import examples.customObjectMapping.MerchantId
import examples.customObjectMapping.Money
import examples.customObjectMapping.Quantity
import examples.customObjectMapping.models.MerchantOrders
import examples.customObjectMapping.models.Order
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.jacksonTypeRef
import kotlin.Int
import kotlin.String
import kotlin.Suppress
import kotlin.collections.List
import kotlin.collections.Map
import kotlin.jvm.Throws

@Suppress("unused")
public class OrdersClient(
    private val objectMapper: JsonMapper,
    private val baseUrl: String,
    private val okHttpClient: OkHttpClient,
) {
    /**
     *
     *
     * @param money
     */
    @Throws(ApiException::class)
    public fun createOrder(
        money: Money,
        additionalHeaders: Map<String, String> = emptyMap(),
        additionalQueryParameters: Map<String, String> = emptyMap(),
    ): ApiResponse<Order> {
        val httpUrl: HttpUrl =
            "$baseUrl/orders"
                .toHttpUrl()
                .newBuilder()
                .also { builder -> additionalQueryParameters.forEach { builder.queryParam(it.key, it.value) } }
                .build()

        val headerBuilder = Headers.Builder()
        additionalHeaders.forEach { headerBuilder.header(it.key, it.value) }
        val httpHeaders: Headers = headerBuilder.build()

        val request: Request =
            Request
                .Builder()
                .url(httpUrl)
                .headers(httpHeaders)
                .post(objectMapper.writeValueAsString(money).toRequestBody("application/json".toMediaType()))
                .build()

        return request.execute(okHttpClient, objectMapper, jacksonTypeRef())
    }
}

@Suppress("unused")
public class MerchantsOrdersClient(
    private val objectMapper: JsonMapper,
    private val baseUrl: String,
    private val okHttpClient: OkHttpClient,
) {
    /**
     *
     *
     * @param merchantId
     * @param partnerIds
     * @param xResellerId
     * @param xMinQuantity
     * @param xMaxResults
     */
    @Throws(ApiException::class)
    public fun getMerchantOrders(
        merchantId: MerchantId,
        partnerIds: List<MerchantId>? = null,
        xResellerId: MerchantId? = null,
        xMinQuantity: Quantity? = null,
        xMaxResults: Int? = null,
        additionalHeaders: Map<String, String> = emptyMap(),
        additionalQueryParameters: Map<String, String> = emptyMap(),
    ): ApiResponse<MerchantOrders> {
        val httpUrl: HttpUrl =
            "$baseUrl/merchants/{merchant_id}/orders"
                .pathParam("{merchant_id}" to merchantId)
                .toHttpUrl()
                .newBuilder()
                .queryParam("partner_ids", partnerIds, true)
                .also { builder -> additionalQueryParameters.forEach { builder.queryParam(it.key, it.value) } }
                .build()

        val headerBuilder =
            Headers
                .Builder()
                .`header`("X-Reseller-Id", xResellerId)
                .`header`("X-Min-Quantity", xMinQuantity)
                .`header`("X-Max-Results", xMaxResults)
        additionalHeaders.forEach { headerBuilder.header(it.key, it.value) }
        val httpHeaders: Headers = headerBuilder.build()

        val request: Request =
            Request
                .Builder()
                .url(httpUrl)
                .headers(httpHeaders)
                .get()
                .build()

        return request.execute(okHttpClient, objectMapper, jacksonTypeRef())
    }
}
