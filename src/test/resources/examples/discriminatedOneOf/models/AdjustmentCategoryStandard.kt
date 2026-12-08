package examples.discriminatedOneOf.models

import com.fasterxml.jackson.`annotation`.JsonValue
import kotlin.String
import kotlin.collections.Map

public enum class AdjustmentCategoryStandard(
  @JsonValue
  public val `value`: String,
) {
  MANUAL("manual"),
  OTHER("other"),
  ;

  override fun toString(): String = value

  public companion object {
    private val mapping: Map<String, AdjustmentCategoryStandard> =
        entries.associateBy(AdjustmentCategoryStandard::value)

    public fun fromValue(`value`: String): AdjustmentCategoryStandard? = mapping[value]
  }
}
