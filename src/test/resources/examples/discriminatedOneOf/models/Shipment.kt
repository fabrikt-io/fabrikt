package examples.discriminatedOneOf.models

import com.fasterxml.jackson.`annotation`.JsonSubTypes
import com.fasterxml.jackson.`annotation`.JsonTypeInfo

@JsonTypeInfo(
  use = JsonTypeInfo.Id.NAME,
  include = JsonTypeInfo.As.EXISTING_PROPERTY,
  property = "direction",
  visible = true,
)
@JsonSubTypes(JsonSubTypes.Type(value = ShipmentInbound::class, name = "inbound"),JsonSubTypes.Type(value = ShipmentOutbound::class, name = "outbound"))
public sealed interface Shipment
