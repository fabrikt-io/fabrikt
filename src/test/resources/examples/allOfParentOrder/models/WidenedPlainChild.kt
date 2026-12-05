package examples.allOfParentOrder.models

import com.fasterxml.jackson.`annotation`.JsonIgnore
import com.fasterxml.jackson.`annotation`.JsonIgnoreProperties
import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.constraints.NotNull
import kotlin.Any
import kotlin.String
import kotlin.collections.MutableMap

@JsonIgnoreProperties("__properties__")
public data class WidenedPlainChild(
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
  override val kind: String = "plainSibling",
  @get:JsonIgnore
  @param:JsonProperty("__properties__")
  override val properties: MutableMap<String, Any?> = mutableMapOf(),
) : WidenedParent(id, properties = properties)
