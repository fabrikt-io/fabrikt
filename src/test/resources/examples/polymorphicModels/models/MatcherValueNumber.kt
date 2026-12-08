package examples.polymorphicModels.models

import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.constraints.NotNull
import java.math.BigDecimal
import kotlin.String

public data class MatcherValueNumber(
  @param:JsonProperty("unit")
  @get:JsonProperty("unit")
  public val unit: String? = null,
  @param:JsonProperty("value")
  @get:JsonProperty("value")
  @get:NotNull
  public val `value`: BigDecimal,
  @get:JsonProperty("type")
  @get:NotNull
  @param:JsonProperty("type")
  override val type: String = "number",
) : MatcherValue(type = type)
