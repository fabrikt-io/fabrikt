package examples.discriminatedOneOf.models

import jakarta.validation.constraints.NotNull
import kotlin.OptIn
import kotlin.String
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
public data class AdjustmentCorrectionOpen(
  @SerialName("id")
  @get:NotNull
  public val id: String,
  @SerialName("state")
  @get:NotNull
  @EncodeDefault
  @OptIn(ExperimentalSerializationApi::class)
  public val state: String = "open",
  @SerialName("category")
  @get:NotNull
  @EncodeDefault
  @OptIn(ExperimentalSerializationApi::class)
  public val category: String = "correction",
) : AdjustmentOpen
