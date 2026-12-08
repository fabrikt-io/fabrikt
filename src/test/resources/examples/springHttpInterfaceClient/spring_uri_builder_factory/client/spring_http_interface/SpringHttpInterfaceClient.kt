package examples.springHttpInterfaceClient.client

import examples.springHttpInterfaceClient.models.FirstModel
import examples.springHttpInterfaceClient.models.PostBody
import examples.springHttpInterfaceClient.models.QueryResult
import examples.springHttpInterfaceClient.models.Responses
import org.springframework.web.bind.`annotation`.PathVariable
import org.springframework.web.bind.`annotation`.RequestBody
import org.springframework.web.bind.`annotation`.RequestHeader
import org.springframework.web.bind.`annotation`.RequestParam
import org.springframework.web.service.`annotation`.HttpExchange
import org.springframework.web.util.UriBuilderFactory
import kotlin.Any
import kotlin.Boolean
import kotlin.Int
import kotlin.String
import kotlin.Suppress
import kotlin.collections.List
import kotlin.collections.Map

@Suppress("unused")
public interface ItemsClient {
    /**
     *
     *
     * @param id
     * @param uriBuilderFactory
     */
    @HttpExchange(
        url = "/items/{id}",
        method = "GET",
        accept = ["text/plain"],
    )
    public fun getItem(
        @PathVariable("id") id: String,
        @RequestParam("uriBuilderFactory") uriBuilderFactory: String,
        uriBuilderFactory_: UriBuilderFactory,
        @RequestHeader additionalHeaders: Map<String, Any> = emptyMap(),
        @RequestParam additionalQueryParameters: Map<String, Any> = emptyMap(),
    ): String
}

@Suppress("unused")
public interface ExamplePath1Client {
    /**
     * GET example path 1
     *
     * @param explodeListQueryParam
     * @param queryParam2
     * @param headerParam1
     * @param headerParam2
     */
    @HttpExchange(
        url = "/example-path-1",
        method = "GET",
        accept = ["application/vnd.custom.media+json"],
    )
    public fun getExamplePath1(
        @RequestParam("explode_list_query_param") explodeListQueryParam: List<String>? = null,
        @RequestParam("query_param2") queryParam2: Int? = null,
        @RequestHeader("header_param1") headerParam1: String? = null,
        @RequestHeader("header_param2") headerParam2: String? = null,
        uriBuilderFactory: UriBuilderFactory,
        @RequestHeader additionalHeaders: Map<String, Any> = emptyMap(),
        @RequestParam additionalQueryParameters: Map<String, Any> = emptyMap(),
    ): QueryResult

    /**
     * POST example path 1
     *
     * @param postBody
     * @param explodeListQueryParam
     */
    @HttpExchange(
        url = "/example-path-1",
        method = "POST",
        contentType = "application/json",
    )
    public fun postExamplePath1(
        @RequestBody postBody: PostBody,
        @RequestParam("explode_list_query_param") explodeListQueryParam: List<String>? = null,
        uriBuilderFactory: UriBuilderFactory,
        @RequestHeader additionalHeaders: Map<String, Any> = emptyMap(),
        @RequestParam additionalQueryParameters: Map<String, Any> = emptyMap(),
    )
}

@Suppress("unused")
public interface ExamplePath2Client {
    /**
     * GET example path 2
     *
     * @param pathParam The resource id
     * @param limit
     * @param queryParam2
     * @param ifNoneMatch The RFC7232 If-None-Match header field
     */
    @HttpExchange(
        url = "/example-path-2/{path_param}",
        method = "GET",
        accept = ["application/json"],
    )
    public fun getExamplePath2PathParam(
        @PathVariable("path_param") pathParam: String,
        @RequestParam("limit") limit: Int = 500,
        @RequestParam("query_param2") queryParam2: Int? = null,
        @RequestHeader("If-None-Match") ifNoneMatch: String? = null,
        uriBuilderFactory: UriBuilderFactory,
        @RequestHeader additionalHeaders: Map<String, Any> = emptyMap(),
        @RequestParam additionalQueryParameters: Map<String, Any> = emptyMap(),
    ): Responses

    /**
     * HEAD example path 2
     *
     * @param pathParam The resource id
     * @param queryParam3
     * @param ifNoneMatch The RFC7232 If-None-Match header field
     */
    @HttpExchange(
        url = "/example-path-2/{path_param}",
        method = "HEAD",
    )
    public fun headOperationIdExample(
        @PathVariable("path_param") pathParam: String,
        @RequestParam("query_param3") queryParam3: Boolean? = null,
        @RequestHeader("If-None-Match") ifNoneMatch: String? = null,
        uriBuilderFactory: UriBuilderFactory,
        @RequestHeader additionalHeaders: Map<String, Any> = emptyMap(),
        @RequestParam additionalQueryParameters: Map<String, Any> = emptyMap(),
    )

    /**
     * PUT example path 2
     *
     * @param firstModel
     * @param pathParam The resource id
     * @param ifMatch The RFC7232 If-Match header field
     */
    @HttpExchange(
        url = "/example-path-2/{path_param}",
        method = "PUT",
        contentType = "application/json",
    )
    public fun putExamplePath2PathParam(
        @RequestBody firstModel: FirstModel?,
        @PathVariable("path_param") pathParam: String,
        @RequestHeader("If-Match") ifMatch: String,
        uriBuilderFactory: UriBuilderFactory,
        @RequestHeader additionalHeaders: Map<String, Any> = emptyMap(),
        @RequestParam additionalQueryParameters: Map<String, Any> = emptyMap(),
    )
}

@Suppress("unused")
public interface ExamplePath3SubresourceClient {
    /**
     * PUT example path 3
     *
     * @param firstModel
     * @param pathParam The resource id
     * @param ifMatch The RFC7232 If-Match header field
     * @param csvListQueryParam
     */
    @HttpExchange(
        url = "/example-path-3/{path_param}/subresource",
        method = "PUT",
        contentType = "application/json",
    )
    public fun putExamplePath3PathParamSubresource(
        @RequestBody firstModel: FirstModel?,
        @PathVariable("path_param") pathParam: String,
        @RequestHeader("If-Match") ifMatch: String,
        @RequestParam("csv_list_query_param") csvListQueryParam: List<String>? = null,
        uriBuilderFactory: UriBuilderFactory,
        @RequestHeader additionalHeaders: Map<String, Any> = emptyMap(),
        @RequestParam additionalQueryParameters: Map<String, Any> = emptyMap(),
    )
}
