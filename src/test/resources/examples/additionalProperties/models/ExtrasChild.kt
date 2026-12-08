package examples.additionalProperties.models

import com.fasterxml.jackson.`annotation`.JsonIgnore
import com.fasterxml.jackson.`annotation`.JsonIgnoreProperties
import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.constraints.NotNull
import kotlin.Any
import kotlin.String
import kotlin.collections.MutableMap

@JsonIgnoreProperties("__properties__")
public data class ExtrasChild(
  @param:JsonProperty("properties")
  @get:JsonProperty("properties")
  @get:NotNull
  public val properties: String,
  @param:JsonProperty("propertiesExtra")
  @get:JsonProperty("propertiesExtra")
  @get:NotNull
  public val propertiesExtra: String,
  @get:JsonProperty("kind")
  @get:NotNull
  @param:JsonProperty("kind")
  override val kind: String = "child",
  @get:JsonIgnore
  @param:JsonProperty("__properties__")
  override val propertiesExtraExtra: MutableMap<String, Any?> = mutableMapOf(),
) : ExtrasParent(propertiesExtraExtra = propertiesExtraExtra)
