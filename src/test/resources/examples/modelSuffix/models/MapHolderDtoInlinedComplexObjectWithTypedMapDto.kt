package examples.modelSuffix.models

import com.fasterxml.jackson.`annotation`.JsonAnyGetter
import com.fasterxml.jackson.`annotation`.JsonAnySetter
import com.fasterxml.jackson.`annotation`.JsonIgnore
import com.fasterxml.jackson.`annotation`.JsonIgnoreProperties
import com.fasterxml.jackson.`annotation`.JsonProperty
import kotlin.Int
import kotlin.String
import kotlin.collections.Map
import kotlin.collections.MutableMap

@JsonIgnoreProperties("__properties__")
public data class MapHolderDtoInlinedComplexObjectWithTypedMapDto(
  @param:JsonProperty("text")
  @get:JsonProperty("text")
  public val text: String? = null,
  @param:JsonProperty("code")
  @get:JsonProperty("code")
  public val code: Int? = null,
  @get:JsonIgnore
  @param:JsonProperty("__properties__")
  public val properties:
      MutableMap<String, InlinedComplexObjectWithTypedMapValueDto?> = mutableMapOf(),
) {
  @JsonAnyGetter
  public fun `get`(): Map<String, InlinedComplexObjectWithTypedMapValueDto?> = properties

  @JsonAnySetter
  public fun `set`(name: String, `value`: InlinedComplexObjectWithTypedMapValueDto?) {
    properties[name] = value
  }
}
