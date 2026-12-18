package examples.customObjectMapping.controllers

import examples.customObjectMapping.MerchantId
import examples.customObjectMapping.Money
import examples.customObjectMapping.models.MerchantOrders
import examples.customObjectMapping.models.Order
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Controller
import org.springframework.validation.`annotation`.Validated
import org.springframework.web.bind.`annotation`.PathVariable
import org.springframework.web.bind.`annotation`.RequestBody
import org.springframework.web.bind.`annotation`.RequestHeader
import org.springframework.web.bind.`annotation`.RequestMapping
import org.springframework.web.bind.`annotation`.RequestMethod
import org.springframework.web.bind.`annotation`.RequestParam
import javax.validation.Valid
import kotlin.collections.List

@Controller
@Validated
@RequestMapping("")
public interface OrdersController {
    /**
     *
     *
     * @param money
     */
    @RequestMapping(
        value = ["/orders"],
        produces = ["application/json"],
        method = [RequestMethod.POST],
        consumes = ["application/json"],
    )
    public fun createOrder(
        @RequestBody @Valid money: Money,
    ): ResponseEntity<Order>
}

@Controller
@Validated
@RequestMapping("")
public interface MerchantsOrdersController {
    /**
     *
     *
     * @param merchantId
     * @param partnerIds
     * @param xResellerId
     */
    @RequestMapping(
        value = ["/merchants/{merchant_id}/orders"],
        produces = ["application/json"],
        method = [RequestMethod.GET],
    )
    public fun getMerchantOrders(
        @PathVariable(value = "merchant_id", required = true) merchantId: MerchantId,
        @RequestParam(value = "partner_ids", required = false) partnerIds: List<MerchantId>?,
        @RequestHeader(value = "X-Reseller-Id", required = false) xResellerId: MerchantId?,
    ): ResponseEntity<MerchantOrders>
}
