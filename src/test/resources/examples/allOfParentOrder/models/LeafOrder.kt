package examples.allOfParentOrder.models

import com.fasterxml.jackson.`annotation`.JsonAutoDetect
import com.fasterxml.jackson.`annotation`.JsonCreator
import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.constraints.NotNull
import kotlin.Any
import kotlin.String
import kotlin.collections.MutableMap

@JsonAutoDetect(
  getterVisibility = JsonAutoDetect.Visibility.NONE,
  fieldVisibility = JsonAutoDetect.Visibility.NONE,
)
public data class LeafOrder(
  @param:JsonProperty("id")
  @get:JsonProperty("id")
  @get:NotNull
  override val id: String,
  @param:JsonProperty("intermediateProp")
  @get:JsonProperty("intermediateProp")
  public val intermediateProp: String? = null,
  @param:JsonProperty("leafProp")
  @get:JsonProperty("leafProp")
  public val leafProp: String? = null,
  @get:JsonProperty("kind")
  @get:NotNull
  @param:JsonProperty("kind")
  override val kind: String = "leaf",
  override val properties: MutableMap<String, Any?> = mutableMapOf(),
) : RootOrder(id, properties = properties) {
  @JsonCreator(mode = JsonCreator.Mode.PROPERTIES)
  private constructor(
    @JsonProperty("id") id: String,
    @JsonProperty("intermediateProp") intermediateProp: String? = null,
    @JsonProperty("leafProp") leafProp: String? = null,
    @JsonProperty("kind") kind: String = "leaf",
  ) : this(id, intermediateProp, leafProp, kind, mutableMapOf())
}
