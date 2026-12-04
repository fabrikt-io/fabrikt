package examples.allOfParentOrder.models

import com.fasterxml.jackson.`annotation`.JsonAutoDetect
import com.fasterxml.jackson.`annotation`.JsonCreator
import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.constraints.NotNull
import kotlin.Any
import kotlin.Int
import kotlin.String
import kotlin.collections.MutableMap

@JsonAutoDetect(
  getterVisibility = JsonAutoDetect.Visibility.NONE,
  fieldVisibility = JsonAutoDetect.Visibility.NONE,
)
public data class WidenedIntChild(
  @param:JsonProperty("id")
  @get:JsonProperty("id")
  @get:NotNull
  override val id: String,
  @param:JsonProperty("count")
  @get:JsonProperty("count")
  public val count: Int? = null,
  @get:JsonProperty("kind")
  @get:NotNull
  @param:JsonProperty("kind")
  override val kind: String = "intChild",
  override val properties: MutableMap<String, Any?> = mutableMapOf(),
) : WidenedParent(id, properties = properties) {
  @JsonCreator(mode = JsonCreator.Mode.PROPERTIES)
  private constructor(
    @JsonProperty("id") id: String,
    @JsonProperty("count") count: Int? = null,
    @JsonProperty("kind") kind: String = "intChild",
  ) : this(id, count, kind, mutableMapOf())
}
