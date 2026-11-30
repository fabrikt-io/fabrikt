package examples.allOfParentOrder.models

import jakarta.validation.constraints.NotNull
import kotlin.String
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
public data class SiblingBase(
  @SerialName("name")
  @get:NotNull
  public val name: String,
)
