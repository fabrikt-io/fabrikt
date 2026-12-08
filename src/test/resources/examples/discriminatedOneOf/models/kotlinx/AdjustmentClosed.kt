package examples.discriminatedOneOf.models

import jakarta.validation.constraints.NotNull
import kotlin.OptIn
import kotlin.String
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
public data class AdjustmentClosed(
  @SerialName("id")
  @get:NotNull
  public val id: String,
  @SerialName("state")
  @get:NotNull
  @EncodeDefault
  @OptIn(ExperimentalSerializationApi::class)
  public val state: String = "closed",
) : Adjustment
