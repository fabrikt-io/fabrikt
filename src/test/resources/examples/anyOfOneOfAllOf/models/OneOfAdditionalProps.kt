package examples.anyOfOneOfAllOf.models

import com.fasterxml.jackson.`annotation`.JsonAnyGetter
import com.fasterxml.jackson.`annotation`.JsonAnySetter
import com.fasterxml.jackson.`annotation`.JsonAutoDetect
import com.fasterxml.jackson.`annotation`.JsonCreator
import com.fasterxml.jackson.`annotation`.JsonProperty
import kotlin.Any
import kotlin.String
import kotlin.collections.Map
import kotlin.collections.MutableMap

@JsonAutoDetect(
  getterVisibility = JsonAutoDetect.Visibility.NONE,
  fieldVisibility = JsonAutoDetect.Visibility.NONE,
)
public data class OneOfAdditionalProps(
  @param:JsonProperty("second_nested_any_of_prop")
  @get:JsonProperty("second_nested_any_of_prop")
  public val secondNestedAnyOfProp: String? = null,
  public val properties: MutableMap<String, Any?> = mutableMapOf(),
) {
  @JsonCreator(mode = JsonCreator.Mode.PROPERTIES)
  private constructor(@JsonProperty("second_nested_any_of_prop") secondNestedAnyOfProp: String? = null) : this(secondNestedAnyOfProp, mutableMapOf())

  @JsonAnyGetter
  public fun `get`(): Map<String, Any?> = properties

  @JsonAnySetter
  public fun `set`(name: String, `value`: Any?) {
    properties[name] = value
  }
}
