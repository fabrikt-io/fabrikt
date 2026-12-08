package examples.discriminatedOneOf.models

import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.constraints.NotNull
import kotlin.String

public data class ShipmentInboundScheduledEu(
  @param:JsonProperty("id")
  @get:JsonProperty("id")
  @get:NotNull
  public val id: String,
  @param:JsonProperty("direction")
  @get:JsonProperty("direction")
  @get:NotNull
  public val direction: String,
  @param:JsonProperty("stage")
  @get:JsonProperty("stage")
  @get:NotNull
  public val stage: String,
  @get:JsonProperty("region")
  @get:NotNull
  @param:JsonProperty("region")
  public val region: String = "eu",
) : ShipmentInboundScheduled
