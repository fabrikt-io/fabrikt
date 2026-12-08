package examples.discriminatedOneOf.models

import com.fasterxml.jackson.`annotation`.JsonSubTypes
import com.fasterxml.jackson.`annotation`.JsonTypeInfo

@JsonTypeInfo(
  use = JsonTypeInfo.Id.NAME,
  include = JsonTypeInfo.As.EXISTING_PROPERTY,
  property = "state",
  visible = true,
)
@JsonSubTypes(JsonSubTypes.Type(value = AdjustmentOpen::class, name = "open"),JsonSubTypes.Type(value = AdjustmentClosed::class, name = "closed"))
public sealed interface Adjustment
