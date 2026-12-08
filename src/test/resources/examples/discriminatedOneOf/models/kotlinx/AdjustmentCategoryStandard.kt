package examples.discriminatedOneOf.models

import kotlin.String
import kotlin.collections.Map
import kotlinx.serialization.SerialName

public enum class AdjustmentCategoryStandard(
  public val `value`: String,
) {
  @SerialName("manual")
  MANUAL("manual"),
  @SerialName("other")
  OTHER("other"),
  ;

  override fun toString(): String = value

  public companion object {
    private val mapping: Map<String, AdjustmentCategoryStandard> =
        entries.associateBy(AdjustmentCategoryStandard::value)

    public fun fromValue(`value`: String): AdjustmentCategoryStandard? = mapping[value]
  }
}
