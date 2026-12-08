package examples.discriminatedOneOf.models

import jakarta.validation.constraints.NotNull
import kotlin.OptIn
import kotlin.String
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
public data class ShipmentInboundScheduledEu(
  @SerialName("id")
  @get:NotNull
  public val id: String,
  @SerialName("direction")
  @get:NotNull
  @EncodeDefault
  @OptIn(ExperimentalSerializationApi::class)
  public val direction: String = "inbound",
  @SerialName("stage")
  @get:NotNull
  @EncodeDefault
  @OptIn(ExperimentalSerializationApi::class)
  public val stage: String = "scheduled",
  @SerialName("region")
  @get:NotNull
  @EncodeDefault
  @OptIn(ExperimentalSerializationApi::class)
  public val region: String = "eu",
) : ShipmentInboundScheduled
