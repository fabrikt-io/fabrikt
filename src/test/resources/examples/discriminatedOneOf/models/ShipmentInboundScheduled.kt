package examples.discriminatedOneOf.models

import com.fasterxml.jackson.`annotation`.JsonSubTypes
import com.fasterxml.jackson.`annotation`.JsonTypeInfo

@JsonTypeInfo(
  use = JsonTypeInfo.Id.NAME,
  include = JsonTypeInfo.As.EXISTING_PROPERTY,
  property = "region",
  visible = true,
)
@JsonSubTypes(JsonSubTypes.Type(value = ShipmentInboundScheduledEu::class, name = "eu"))
public sealed interface ShipmentInboundScheduled : ShipmentInbound, ActiveInboundShipment
