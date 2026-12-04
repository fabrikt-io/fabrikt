package examples.allOfParentOrder.models

import com.fasterxml.jackson.`annotation`.JsonAutoDetect
import com.fasterxml.jackson.`annotation`.JsonCreator
import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.constraints.NotNull
import kotlin.String
import kotlin.collections.MutableMap

@JsonAutoDetect(
  getterVisibility = JsonAutoDetect.Visibility.NONE,
  fieldVisibility = JsonAutoDetect.Visibility.NONE,
)
public data class TypedPlainChild(
  @param:JsonProperty("id")
  @get:JsonProperty("id")
  @get:NotNull
  override val id: String,
  @param:JsonProperty("name")
  @get:JsonProperty("name")
  public val name: String? = null,
  @get:JsonProperty("kind")
  @get:NotNull
  @param:JsonProperty("kind")
  override val kind: String = "plainChild",
  override val properties: MutableMap<String, String?> = mutableMapOf(),
) : TypedParent(id, properties = properties) {
  @JsonCreator(mode = JsonCreator.Mode.PROPERTIES)
  private constructor(
    @JsonProperty("id") id: String,
    @JsonProperty("name") name: String? = null,
    @JsonProperty("kind") kind: String = "plainChild",
  ) : this(id, name, kind, mutableMapOf())
}
