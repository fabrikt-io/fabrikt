package examples.polymorphicModels.models

import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.constraints.NotNull
import kotlin.String

public data class MatcherValueString(
  @param:JsonProperty("value")
  @get:JsonProperty("value")
  @get:NotNull
  public val `value`: String,
  @get:JsonProperty("type")
  @get:NotNull
  @param:JsonProperty("type")
  override val type: String = "string",
) : MatcherValue(type = type)
