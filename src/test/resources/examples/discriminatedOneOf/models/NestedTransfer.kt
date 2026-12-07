package examples.discriminatedOneOf.models

import com.fasterxml.jackson.`annotation`.JsonSubTypes
import com.fasterxml.jackson.`annotation`.JsonTypeInfo

@JsonTypeInfo(
  use = JsonTypeInfo.Id.NAME,
  include = JsonTypeInfo.As.EXISTING_PROPERTY,
  property = "direction",
  visible = true,
)
@JsonSubTypes(JsonSubTypes.Type(value = NestedTransferIn::class, name = "in"),JsonSubTypes.Type(value = NestedTransferOut::class, name = "out"))
public sealed interface NestedTransfer
