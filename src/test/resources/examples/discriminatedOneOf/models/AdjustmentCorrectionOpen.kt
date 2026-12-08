package examples.discriminatedOneOf.models

import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.constraints.NotNull
import kotlin.String

public data class AdjustmentCorrectionOpen(
  @param:JsonProperty("id")
  @get:JsonProperty("id")
  @get:NotNull
  public val id: String,
  @param:JsonProperty("state")
  @get:JsonProperty("state")
  @get:NotNull
  public val state: String,
  @get:JsonProperty("category")
  @get:NotNull
  @param:JsonProperty("category")
  public val category: String = "correction",
) : AdjustmentOpen
