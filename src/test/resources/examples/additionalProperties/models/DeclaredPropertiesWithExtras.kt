package examples.additionalProperties.models

import com.fasterxml.jackson.`annotation`.JsonAnyGetter
import com.fasterxml.jackson.`annotation`.JsonAnySetter
import com.fasterxml.jackson.`annotation`.JsonIgnore
import com.fasterxml.jackson.`annotation`.JsonIgnoreProperties
import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.constraints.NotNull
import kotlin.Any
import kotlin.String
import kotlin.collections.Map
import kotlin.collections.MutableMap

@JsonIgnoreProperties("__properties__")
public data class DeclaredPropertiesWithExtras(
  @param:JsonProperty("properties")
  @get:JsonProperty("properties")
  @get:NotNull
  public val properties: String,
  @get:JsonIgnore
  @param:JsonProperty("__properties__")
  public val additionalProperties: MutableMap<String, Any?> = mutableMapOf(),
) {
  @JsonAnyGetter
  public fun `get`(): Map<String, Any?> = additionalProperties

  @JsonAnySetter
  public fun `set`(name: String, `value`: Any?) {
    additionalProperties[name] = value
  }
}
