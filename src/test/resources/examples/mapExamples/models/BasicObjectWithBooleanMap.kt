package examples.mapExamples.models

import com.fasterxml.jackson.`annotation`.JsonAnyGetter
import com.fasterxml.jackson.`annotation`.JsonAnySetter
import com.fasterxml.jackson.`annotation`.JsonAutoDetect
import com.fasterxml.jackson.`annotation`.JsonCreator
import com.fasterxml.jackson.`annotation`.JsonProperty
import kotlin.Boolean
import kotlin.String
import kotlin.collections.Map
import kotlin.collections.MutableMap

@JsonAutoDetect(
  getterVisibility = JsonAutoDetect.Visibility.NONE,
  fieldVisibility = JsonAutoDetect.Visibility.NONE,
)
public data class BasicObjectWithBooleanMap(
  @param:JsonProperty("one")
  @get:JsonProperty("one")
  public val one: String? = null,
  public val properties: MutableMap<String, Boolean?> = mutableMapOf(),
) {
  @JsonCreator(mode = JsonCreator.Mode.PROPERTIES)
  private constructor(@JsonProperty("one") one: String? = null) : this(one, mutableMapOf())

  @JsonAnyGetter
  public fun `get`(): Map<String, Boolean?> = properties

  @JsonAnySetter
  public fun `set`(name: String, `value`: Boolean?) {
    properties[name] = value
  }
}
