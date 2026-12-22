package examples.customObjectMapping.models

import com.fasterxml.jackson.`annotation`.JsonProperty
import examples.customObjectMapping.Labels
import examples.customObjectMapping.Quantity
import examples.customObjectMapping.Sku
import jakarta.validation.Valid
import jakarta.validation.constraints.DecimalMax
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import kotlin.Int
import kotlin.String
import kotlin.collections.List
import kotlin.collections.Map

public data class OrderLine(
  @param:JsonProperty("quantity")
  @get:JsonProperty("quantity")
  @get:NotNull
  public val quantity: Quantity,
  @param:JsonProperty(
    "unmapped_quantity",
    required = true,
  )
  @get:JsonProperty("unmapped_quantity")
  @get:NotNull
  @get:DecimalMin(
    value = "1",
    inclusive = true,
  )
  @get:DecimalMax(
    value = "100",
    inclusive = true,
  )
  public val unmappedQuantity: Int,
  @param:JsonProperty("sku")
  @get:JsonProperty("sku")
  @get:NotNull
  public val sku: Sku,
  @param:JsonProperty("labels")
  @get:JsonProperty("labels")
  @get:NotNull
  @get:Valid
  public val labels: Labels,
  @param:JsonProperty("substitute_skus")
  @get:JsonProperty("substitute_skus")
  @get:NotNull
  @get:Size(max = 2)
  public val substituteSkus: List<Sku>,
  @param:JsonProperty("quantity_by_warehouse")
  @get:JsonProperty("quantity_by_warehouse")
  @get:NotNull
  @get:Size(max = 2)
  public val quantityByWarehouse: Map<String, Quantity?>,
)
