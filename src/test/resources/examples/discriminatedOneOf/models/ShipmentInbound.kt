package examples.discriminatedOneOf.models

import com.fasterxml.jackson.`annotation`.JsonSubTypes
import com.fasterxml.jackson.`annotation`.JsonTypeInfo

@JsonTypeInfo(
  use = JsonTypeInfo.Id.NAME,
  include = JsonTypeInfo.As.EXISTING_PROPERTY,
  property = "stage",
  visible = true,
)
@JsonSubTypes(JsonSubTypes.Type(value = ShipmentInboundDraft::class, name = "draft"),JsonSubTypes.Type(value = ShipmentInboundScheduled::class, name = "scheduled"))
public sealed interface ShipmentInbound : Shipment
