package examples.externalReferences.targeted.models

import com.fasterxml.jackson.`annotation`.JsonProperty
import kotlin.String

public data class ExternalPathResponse(
  @param:JsonProperty("label")
  @get:JsonProperty("label")
  public val label: String? = null,
)
