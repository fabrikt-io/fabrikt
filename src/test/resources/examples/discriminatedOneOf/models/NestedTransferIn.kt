package examples.discriminatedOneOf.models

import com.fasterxml.jackson.`annotation`.JsonSubTypes
import com.fasterxml.jackson.`annotation`.JsonTypeInfo

@JsonTypeInfo(
  use = JsonTypeInfo.Id.NAME,
  include = JsonTypeInfo.As.EXISTING_PROPERTY,
  property = "country",
  visible = true,
)
@JsonSubTypes(JsonSubTypes.Type(value = NestedTransferInDE::class, name = "DE"),JsonSubTypes.Type(value = NestedTransferInNL::class, name = "NL"))
public sealed interface NestedTransferIn : NestedTransfer
