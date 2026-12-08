package examples.discriminatedOneOf.models

import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.constraints.NotNull
import kotlin.String

public data class AdjustmentClosed(
  @param:JsonProperty("id")
  @get:JsonProperty("id")
  @get:NotNull
  public val id: String,
  @get:JsonProperty("state")
  @get:NotNull
  @param:JsonProperty("state")
  public val state: String = "closed",
) : Adjustment
