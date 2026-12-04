package examples.modelSuffix.models

import com.fasterxml.jackson.`annotation`.JsonAnyGetter
import com.fasterxml.jackson.`annotation`.JsonAnySetter
import com.fasterxml.jackson.`annotation`.JsonAutoDetect
import com.fasterxml.jackson.`annotation`.JsonCreator
import com.fasterxml.jackson.`annotation`.JsonProperty
import kotlin.Int
import kotlin.String
import kotlin.collections.Map
import kotlin.collections.MutableMap

@JsonAutoDetect(
  getterVisibility = JsonAutoDetect.Visibility.NONE,
  fieldVisibility = JsonAutoDetect.Visibility.NONE,
)
public data class MapHolderDtoInlinedComplexObjectWithTypedMapDto(
  @param:JsonProperty("text")
  @get:JsonProperty("text")
  public val text: String? = null,
  @param:JsonProperty("code")
  @get:JsonProperty("code")
  public val code: Int? = null,
  public val properties:
      MutableMap<String, InlinedComplexObjectWithTypedMapValueDto?> = mutableMapOf(),
) {
  @JsonCreator(mode = JsonCreator.Mode.PROPERTIES)
  private constructor(@JsonProperty("text") text: String? = null, @JsonProperty("code") code: Int? = null) : this(text, code, mutableMapOf())

  @JsonAnyGetter
  public fun `get`(): Map<String, InlinedComplexObjectWithTypedMapValueDto?> = properties

  @JsonAnySetter
  public fun `set`(name: String, `value`: InlinedComplexObjectWithTypedMapValueDto?) {
    properties[name] = value
  }
}
