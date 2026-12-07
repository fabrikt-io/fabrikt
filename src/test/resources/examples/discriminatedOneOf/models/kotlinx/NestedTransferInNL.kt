package examples.discriminatedOneOf.models

import jakarta.validation.constraints.NotNull
import kotlin.OptIn
import kotlin.String
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
public data class NestedTransferInNL(
  @SerialName("id")
  @get:NotNull
  public val id: String,
  @SerialName("direction")
  @get:NotNull
  @EncodeDefault
  @OptIn(ExperimentalSerializationApi::class)
  public val direction: NestedTransferInNLDirection = NestedTransferInNLDirection.IN,
  @SerialName("country")
  @get:NotNull
  @EncodeDefault
  @OptIn(ExperimentalSerializationApi::class)
  public val country: NestedTransferInNLCountry = NestedTransferInNLCountry.NL,
) : NestedTransferIn
