package examples.discriminatedOneOf.models

import com.fasterxml.jackson.`annotation`.JsonSubTypes
import com.fasterxml.jackson.`annotation`.JsonTypeInfo

@JsonTypeInfo(
  use = JsonTypeInfo.Id.NAME,
  include = JsonTypeInfo.As.EXISTING_PROPERTY,
  property = "category",
  visible = true,
)
@JsonSubTypes(JsonSubTypes.Type(value = AdjustmentStandardOpen::class, name = "manual"),JsonSubTypes.Type(value = AdjustmentStandardOpen::class, name = "other"),JsonSubTypes.Type(value = AdjustmentCorrectionOpen::class, name = "correction"))
public sealed interface AdjustmentOpen : Adjustment
