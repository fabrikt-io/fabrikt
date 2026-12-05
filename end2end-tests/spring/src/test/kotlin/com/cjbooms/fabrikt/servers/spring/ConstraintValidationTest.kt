package com.cjbooms.fabrikt.servers.spring

import com.example.controllers.ContactsController
import com.example.models.Contact
import jakarta.validation.ConstraintViolation
import jakarta.validation.Validation
import jakarta.validation.ValidatorFactory
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import org.assertj.core.api.Assertions.assertThat
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.springframework.http.ResponseEntity
import kotlin.reflect.KClass

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ConstraintValidationTest {
    private lateinit var factory: ValidatorFactory

    private val controller =
        object : ContactsController {
            override fun getContacts(
                email: String,
                tags: List<String>,
            ): ResponseEntity<Unit> = ResponseEntity.noContent().build()
        }

    private val getContacts =
        ContactsController::class.java.getMethod("getContacts", String::class.java, List::class.java)

    @BeforeAll
    fun openValidator() {
        factory = Validation.byDefaultProvider().configure()
            .messageInterpolator(ParameterMessageInterpolator())
            .buildValidatorFactory()
    }

    @AfterAll
    fun closeValidator() {
        if (::factory.isInitialized) factory.close()
    }

    @Test
    fun `parameters and properties within their constraints are valid`() {
        assertThat(parameterViolations()).isEmpty()
        assertThat(propertyViolations()).isEmpty()
    }

    @Test
    fun `email format rejects a value without an at sign`() {
        assertThat(parameterViolations(email = "ada.example.com")).containsExactly("email" to Email::class)
        assertThat(propertyViolations(email = "ada.example.com")).containsExactly("email" to Email::class)
    }

    @Test
    fun `array parameter enforces minItems`() {
        assertThat(parameterViolations(tags = emptyList())).containsExactly("tags" to Size::class)
    }

    @Test
    fun `array parameter enforces maxItems`() {
        assertThat(parameterViolations(tags = listOf("a", "b", "c"))).containsExactly("tags" to Size::class)
    }

    @Test
    fun `map enforces minProperties`() {
        assertThat(propertyViolations(labels = emptyMap())).containsExactly("labels" to Size::class)
    }

    @Test
    fun `map enforces maxProperties`() {
        assertThat(propertyViolations(labels = mapOf("a" to "1", "b" to "2", "c" to "3")))
            .containsExactly("labels" to Size::class)
    }

    @Test
    fun `map keys enforce the propertyNames pattern`() {
        assertThat(propertyViolations(labels = mapOf("Team" to "core"))).containsExactly("<map key>" to Pattern::class)
    }

    @Test
    fun `map keys enforce the propertyNames maxLength`() {
        assertThat(propertyViolations(labels = mapOf("toolong" to "core"))).containsExactly("<map key>" to Size::class)
    }

    private fun parameterViolations(
        email: String = "ada@example.com",
        tags: List<String> = listOf("a"),
    ): List<Pair<String, KClass<out Annotation>>> =
        factory.validator.forExecutables()
            .validateParameters(controller, getContacts, arrayOf(email, tags))
            .map { it.leafAndConstraint() }

    private fun propertyViolations(
        email: String = "ada@example.com",
        labels: Map<String, String?> = mapOf("team" to "core"),
    ): List<Pair<String, KClass<out Annotation>>> =
        factory.validator
            .validate(Contact(email = email, labels = labels))
            .map { it.leafAndConstraint() }

    private fun ConstraintViolation<*>.leafAndConstraint(): Pair<String, KClass<out Annotation>> =
        propertyPath.last().name to constraintDescriptor.annotation.annotationClass
}
