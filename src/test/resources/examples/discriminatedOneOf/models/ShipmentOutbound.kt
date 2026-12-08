package examples.discriminatedOneOf.models

import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.constraints.NotNull
import kotlin.String

public data class ShipmentOutbound(
  @param:JsonProperty("id")
  @get:JsonProperty("id")
  @get:NotNull
  public val id: String,
  @get:JsonProperty("direction")
  @get:NotNull
  @param:JsonProperty("direction")
  public val direction: String = "outbound",
) : Shipment
