package com.example.controllers

import io.ktor.http.HttpMethod
import io.ktor.util.AttributeKey
import javax.`annotation`.processing.Generated
import kotlin.Any
import kotlin.String
import kotlin.collections.List
import kotlin.collections.Map

@Generated(
    value = ["io.fabrikt.cli.CodeGen"],
    comments = "Generated with Fabrikt v27.0.1",
)
public data class OperationMetadata(
    public val operationId: String?,
    public val path: String,
    public val method: HttpMethod,
    public val security: List<Map<String, List<String>>>,
    public val extensions: Map<String, Any?>,
)

public val OperationMetadataKey: AttributeKey<OperationMetadata> =
    AttributeKey("OperationMetadata")
