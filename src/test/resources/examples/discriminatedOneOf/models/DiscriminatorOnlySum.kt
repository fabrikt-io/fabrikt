package examples.discriminatedOneOf.models

import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.constraints.NotNull
import kotlin.String

public data class DiscriminatorOnlySum(
  @param:JsonProperty("column")
  @get:JsonProperty("column")
  @get:NotNull
  public val column: String,
)
