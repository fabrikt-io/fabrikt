package examples.additionalProperties.models

import com.fasterxml.jackson.`annotation`.JsonAnyGetter
import com.fasterxml.jackson.`annotation`.JsonAnySetter
import com.fasterxml.jackson.`annotation`.JsonIgnore
import com.fasterxml.jackson.`annotation`.JsonIgnoreProperties
import com.fasterxml.jackson.`annotation`.JsonProperty
import com.fasterxml.jackson.`annotation`.JsonSubTypes
import com.fasterxml.jackson.`annotation`.JsonTypeInfo
import kotlin.Any
import kotlin.String
import kotlin.collections.Map
import kotlin.collections.MutableMap

@JsonTypeInfo(
  use = JsonTypeInfo.Id.NAME,
  include = JsonTypeInfo.As.EXISTING_PROPERTY,
  property = "kind",
  visible = true,
)
@JsonSubTypes(JsonSubTypes.Type(value = ExtrasChild::class, name = "child"))
@JsonIgnoreProperties("__properties__")
public sealed class ExtrasParent(
  @get:JsonIgnore
  @param:JsonProperty("__properties__")
  public open val propertiesExtraExtra: MutableMap<String, Any?> = mutableMapOf(),
) {
  public abstract val kind: String

  @JsonAnyGetter
  public open fun `get`(): Map<String, Any?> = propertiesExtraExtra

  @JsonAnySetter
  public open fun `set`(name: String, `value`: Any?) {
    propertiesExtraExtra[name] = value
  }
}
