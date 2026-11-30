package examples.discriminatedOneOf.models

import com.fasterxml.jackson.`annotation`.JsonProperty
import kotlin.String

public data class DiscriminatorOnlyCount(
  @param:JsonProperty("column")
  @get:JsonProperty("column")
  public val column: String? = null,
)
