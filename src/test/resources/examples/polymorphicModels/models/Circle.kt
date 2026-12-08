package examples.polymorphicModels.models

import com.fasterxml.jackson.`annotation`.JsonProperty
import java.math.BigDecimal

public data class Circle(
  @param:JsonProperty("radius")
  @get:JsonProperty("radius")
  public val radius: BigDecimal? = null,
)
