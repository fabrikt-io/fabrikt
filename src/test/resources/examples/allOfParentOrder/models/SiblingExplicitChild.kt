package examples.allOfParentOrder.models

import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.constraints.NotNull
import kotlin.String

public data class SiblingExplicitChild(
  @param:JsonProperty("name")
  @get:JsonProperty("name")
  @get:NotNull
  public val name: String,
  @param:JsonProperty("mode")
  @get:JsonProperty("mode")
  @get:NotNull
  public val mode: SiblingExplicitChildMode,
)
