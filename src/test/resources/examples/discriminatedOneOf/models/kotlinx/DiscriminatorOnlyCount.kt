package examples.discriminatedOneOf.models

import kotlin.String
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
public data class DiscriminatorOnlyCount(
  @SerialName("column")
  public val column: String? = null,
)
