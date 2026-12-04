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
public data class IntermediateOrder(
  @param:JsonProperty("id")
  @get:JsonProperty("id")
  @get:NotNull
  override val id: String,
  @get:JsonProperty("kind")
  @get:NotNull
  override val kind: String,
  @param:JsonProperty("intermediateProp")
  @get:JsonProperty("intermediateProp")
  public val intermediateProp: String? = null,
  override val properties: MutableMap<String, Any?> = mutableMapOf(),
) : RootOrder(id, properties = properties) {
  @JsonCreator(mode = JsonCreator.Mode.PROPERTIES)
  private constructor(
    @JsonProperty("id") id: String,
    kind: String,
    @JsonProperty("intermediateProp") intermediateProp: String? = null,
  ) : this(id, kind, intermediateProp, mutableMapOf())
}
