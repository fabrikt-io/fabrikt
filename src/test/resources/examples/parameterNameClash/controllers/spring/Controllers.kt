package examples.parameterNameClash.controllers

import examples.parameterNameClash.models.SomeObject
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Controller
import org.springframework.validation.`annotation`.Validated
import org.springframework.web.bind.`annotation`.PathVariable
import org.springframework.web.bind.`annotation`.RequestBody
import org.springframework.web.bind.`annotation`.RequestMapping
import org.springframework.web.bind.`annotation`.RequestMethod
import org.springframework.web.bind.`annotation`.RequestParam
import javax.validation.Valid
import javax.validation.constraints.Size
import kotlin.String
import kotlin.Unit

@Controller
@Validated
@RequestMapping("")
public interface ExampleController {
    /**
     * Returns 100% of the matching records
     * The merchant key must be prefixed by `key%3D`.
     * A literal %S is prose here, not a format specifier.
     *
     * @param pathB Identifier, percent-encoded (%3D is '=')
     * @param queryB
     */
    @RequestMapping(
        value = ["/example/{b}"],
        produces = [],
        method = [RequestMethod.GET],
    )
    public fun getById(
        @Size(max = 36) @PathVariable(value = "b", required = true) pathB: String,
        @Size(max = 36) @RequestParam(value = "b", required = true) queryB: String,
    ): ResponseEntity<Unit>

    /**
     *
     *
     * @param bodySomeObject example
     * @param querySomeObject
     */
    @RequestMapping(
        value = ["/example"],
        produces = [],
        method = [RequestMethod.POST],
        consumes = ["application/json"],
    )
    public fun post(
        @RequestBody @Valid bodySomeObject: SomeObject?,
        @RequestParam(value = "someObject", required = true) querySomeObject: String,
    ): ResponseEntity<Unit>
}
