package examples.discriminatedOneOf.models

import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.constraints.NotNull
import kotlin.String

public data class AdjustmentStandardOpen(
  @param:JsonProperty("id")
  @get:JsonProperty("id")
  @get:NotNull
  public val id: String,
  @param:JsonProperty("state")
  @get:JsonProperty("state")
  @get:NotNull
  public val state: String,
  @param:JsonProperty("category")
  @get:JsonProperty("category")
  @get:NotNull
  public val category: AdjustmentCategoryStandard,
) : AdjustmentOpen
