package examples.customObjectMapping.models

import com.fasterxml.jackson.`annotation`.JsonProperty
import examples.customObjectMapping.Merchant
import examples.customObjectMapping.MerchantId
import jakarta.validation.Valid
import jakarta.validation.constraints.NotNull
import kotlin.String
import kotlin.collections.List
import kotlin.collections.Map

public data class MerchantOrders(
  @param:JsonProperty("merchant_id")
  @get:JsonProperty("merchant_id")
  @get:NotNull
  public val merchantId: MerchantId,
  @param:JsonProperty("merchant")
  @get:JsonProperty("merchant")
  @get:NotNull
  @get:Valid
  public val merchant: Merchant,
  @param:JsonProperty("partner_ids")
  @get:JsonProperty("partner_ids")
  @get:NotNull
  public val partnerIds: List<MerchantId>,
  @param:JsonProperty("partner_ids_by_region")
  @get:JsonProperty("partner_ids_by_region")
  @get:NotNull
  public val partnerIdsByRegion: Map<String, MerchantId?>,
)
