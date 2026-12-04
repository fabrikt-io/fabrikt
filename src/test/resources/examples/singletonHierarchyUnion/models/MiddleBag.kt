package examples.singletonHierarchyUnion.models

import com.fasterxml.jackson.`annotation`.JsonAnyGetter
import com.fasterxml.jackson.`annotation`.JsonAnySetter
import com.fasterxml.jackson.`annotation`.JsonAutoDetect
import com.fasterxml.jackson.`annotation`.JsonCreator
import com.fasterxml.jackson.`annotation`.JsonProperty
import kotlin.String
import kotlin.collections.Map
import kotlin.collections.MutableMap

@JsonAutoDetect(
  getterVisibility = JsonAutoDetect.Visibility.NONE,
  fieldVisibility = JsonAutoDetect.Visibility.NONE,
)
public data class MiddleBag(
  @param:JsonProperty("tag")
  @get:JsonProperty("tag")
  public val tag: String? = null,
  public val properties: MutableMap<String, MiddleContract?> = mutableMapOf(),
) {
  @JsonCreator(mode = JsonCreator.Mode.PROPERTIES)
  private constructor(@JsonProperty("tag") tag: String? = null) : this(tag, mutableMapOf())

  @JsonAnyGetter
  public fun `get`(): Map<String, MiddleContract?> = properties

  @JsonAnySetter
  public fun `set`(name: String, `value`: MiddleContract?) {
    properties[name] = value
  }
}
