package examples.discriminatedOneOf.models

import jakarta.validation.Valid
import jakarta.validation.constraints.NotNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
public data class ShipmentInboundNotificationData(
  @SerialName("shipment")
  @get:NotNull
  @get:Valid
  public val shipment: ShipmentInbound,
)
