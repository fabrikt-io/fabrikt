package examples.polymorphicModels.models

import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.constraints.NotNull
import kotlin.String

public data class MatcherValueScalar(
  @get:JsonProperty("type")
  @get:NotNull
  override val type: String,
  @param:JsonProperty("unit")
  @get:JsonProperty("unit")
  public val unit: String? = null,
) : MatcherValue(type = type)
