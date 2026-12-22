package examples.discriminatedOneOf.models

import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.Valid
import jakarta.validation.constraints.NotNull

public data class ShipmentInboundNotificationData(
  @param:JsonProperty("shipment")
  @get:JsonProperty("shipment")
  @get:NotNull
  @get:Valid
  public val shipment: ShipmentInbound,
)
