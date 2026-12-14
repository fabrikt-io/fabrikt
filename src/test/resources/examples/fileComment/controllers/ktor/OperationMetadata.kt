//
// This file was generated from an OpenAPI specification by Fabrikt.
// DO NOT EDIT. Any changes will be overwritten the next time the code is generated.
// To update, modify the specification and re-generate.
//
package examples.fileComment.controllers

import io.ktor.http.HttpMethod
import io.ktor.util.AttributeKey
import kotlin.Any
import kotlin.String
import kotlin.collections.List
import kotlin.collections.Map

public data class OperationMetadata(
  public val operationId: String?,
  public val path: String,
  public val method: HttpMethod,
  public val security: List<Map<String, List<String>>>,
  public val extensions: Map<String, Any?>,
)

public val OperationMetadataKey: AttributeKey<OperationMetadata> = 
    AttributeKey("OperationMetadata")
