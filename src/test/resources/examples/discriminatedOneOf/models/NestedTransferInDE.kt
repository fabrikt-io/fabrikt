package examples.discriminatedOneOf.models

import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.constraints.NotNull
import kotlin.String

public data class NestedTransferInDE(
  @param:JsonProperty("id")
  @get:JsonProperty("id")
  @get:NotNull
  public val id: String,
  @param:JsonProperty("direction")
  @get:JsonProperty("direction")
  @get:NotNull
  public val direction: NestedTransferInDEDirection,
  @get:JsonProperty("country")
  @get:NotNull
  @param:JsonProperty("country")
  public val country: NestedTransferInDECountry = NestedTransferInDECountry.DE,
) : NestedTransferIn
