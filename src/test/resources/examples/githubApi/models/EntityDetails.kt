package examples.githubApi.models

import com.fasterxml.jackson.`annotation`.JsonAnyGetter
import com.fasterxml.jackson.`annotation`.JsonAnySetter
import com.fasterxml.jackson.`annotation`.JsonAutoDetect
import com.fasterxml.jackson.`annotation`.JsonCreator
import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.constraints.NotNull
import kotlin.Any
import kotlin.String
import kotlin.collections.Map
import kotlin.collections.MutableMap

/**
 * Describes the SQL entity we are requesting events for.
 */
@JsonAutoDetect(
  getterVisibility = JsonAutoDetect.Visibility.NONE,
  fieldVisibility = JsonAutoDetect.Visibility.NONE,
)
public data class EntityDetails(
  /**
   * The value from the table:column which is being monitored by ferit.
   */
  @param:JsonProperty("id")
  @get:JsonProperty("id")
  @get:NotNull
  public val id: String,
  public val properties: MutableMap<String, Any?> = mutableMapOf(),
) {
  @JsonCreator(mode = JsonCreator.Mode.PROPERTIES)
  private constructor(@JsonProperty("id") id: String) : this(id, mutableMapOf())

  @JsonAnyGetter
  public fun `get`(): Map<String, Any?> = properties

  @JsonAnySetter
  public fun `set`(name: String, `value`: Any?) {
    properties[name] = value
  }
}
