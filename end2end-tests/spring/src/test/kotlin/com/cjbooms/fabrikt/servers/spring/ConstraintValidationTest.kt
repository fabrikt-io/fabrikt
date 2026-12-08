package com.cjbooms.fabrikt.servers.spring

import com.example.openapi310.models.ContainsConstrainedMap
import jakarta.validation.Validation
import jakarta.validation.ValidatorFactory
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import org.assertj.core.api.Assertions.assertThat
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import kotlin.reflect.KClass

/**
 * Map key annotations only reach the bytecode with `-Xemit-jvm-type-annotations`, so the generated source alone does not
 * show that Hibernate Validator checks `propertyNames`.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ConstraintValidationTest {
    private lateinit var factory: ValidatorFactory

    @BeforeAll
    fun openValidator() {
        factory =
            Validation
                .byDefaultProvider()
                .configure()
                .messageInterpolator(ParameterMessageInterpolator())
                .buildValidatorFactory()
    }

    @AfterAll
    fun closeValidator() {
        if (::factory.isInitialized) factory.close()
    }

    @Test
    fun `map keys within propertyNames are valid`() {
        assertThat(violations(mapOf("team" to "core"))).isEmpty()
    }

    @Test
    fun `map keys enforce the propertyNames pattern`() {
        assertThat(violations(mapOf("Team" to "core"))).containsExactly(Pattern::class)
    }

    @Test
    fun `map keys enforce the propertyNames maxLength`() {
        assertThat(violations(mapOf("a".repeat(64) to "core"))).containsExactly(Size::class)
    }

    private fun violations(labels: Map<String, String?>): List<KClass<out Annotation>> =
        factory.validator
            .validate(ContainsConstrainedMap(labels = labels))
            .map { it.constraintDescriptor.annotation.annotationClass }
}
