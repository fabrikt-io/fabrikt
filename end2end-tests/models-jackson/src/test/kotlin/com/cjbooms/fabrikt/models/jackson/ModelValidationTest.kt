package com.cjbooms.fabrikt.models.jackson

import com.example.schematypemapping.Labels
import com.example.schematypemapping.Quantity
import com.example.schematypemapping.Sku
import com.example.schematypemapping.models.OrderLine
import com.example.validation.models.AllOfEnumValue
import com.example.validation.models.AnyOfEnumValue
import com.example.validation.models.ConstrainedEnum
import com.example.validation.models.DateTimeValue
import com.example.validation.models.DecimalValue
import com.example.validation.models.DirectEnumValue
import com.example.validation.models.InlineEnumValue
import com.example.validation.models.InlineEnumValueValue
import com.example.validation.models.IntegerValue
import com.example.validation.models.ListValue
import com.example.validation.models.MapValue
import com.example.validation.models.MappedObject
import com.example.validation.models.MergePatchValue
import com.example.validation.models.NameCollisionHolder
import com.example.validation.models.NestedListValue
import com.example.validation.models.NestedSetValue
import com.example.validation.models.NestedValue
import com.example.validation.models.Status
import com.example.validation.models.StringValue
import com.example.validation.models.TypedMapValue
import com.example.validation.models.UuidValue
import com.example.validation.models.ValueValue
import com.example.validationcustomtypes.models.CustomTypeValue
import com.example.validationcustomtypes.models.MappedObjectValue
import com.fasterxml.jackson.databind.exc.ValueInstantiationException
import jakarta.validation.Validation
import jakarta.validation.ValidatorFactory
import jakarta.validation.constraints.DecimalMax
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.openapitools.jackson.nullable.JsonNullable
import java.math.BigDecimal
import java.time.OffsetDateTime
import java.util.Currency
import java.util.UUID
import java.util.logging.Handler
import java.util.logging.Level
import java.util.logging.LogRecord
import java.util.logging.Logger
import kotlin.reflect.KClass
import com.example.validationstrings.models.DateTimeValue as DateTimeStringValue
import com.example.validationstrings.models.UuidValue as UuidStringValue

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ModelValidationTest {
    private lateinit var factory: ValidatorFactory

    @Test
    fun `normalized component name collisions retain their own fields and constraints`() {
        val mapper = Helpers.mapper()
        val payload = """{"first":{"size":1},"second":{"name":"ok"},"items":[{"size":2}],"byName":{"x":{"name":"map"}}}"""
        val model = mapper.readValue(payload, NameCollisionHolder::class.java)

        assertThat(model.first.size).isEqualTo(1)
        assertThat(model.second.name).isEqualTo("ok")
        assertThat(model.items!!.single().size).isEqualTo(2)
        assertThat(model.byName!!.getValue("x")!!.name).isEqualTo("map")
        assertThat(factory.validator.validate(model)).isEmpty()
        assertThat(mapper.readValue(mapper.writeValueAsString(model), NameCollisionHolder::class.java)).isEqualTo(model)

        val invalid = mapper.readValue("""{"first":{"size":0},"second":{"name":"x"}}""", NameCollisionHolder::class.java)
        assertThat(factory.validator.validate(invalid).map { it.propertyPath.toString() })
            .containsExactlyInAnyOrder("first.size", "second.name")
    }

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
    fun `string constraints accept a valid string`() {
        val model = StringValue(value = "ready")

        assertThat(factory.validator.validate(model)).isEmpty()
    }

    @Test
    fun `integer bounds accept an interior value`() {
        val model = IntegerValue(value = 5)

        assertThat(factory.validator.validate(model)).isEmpty()
    }

    @Test
    fun `decimal bounds accept an interior value`() {
        val model = DecimalValue(value = BigDecimal("5.5"))

        assertThat(factory.validator.validate(model)).isEmpty()
    }

    @Test
    fun `list size accepts a valid list`() {
        val model = ListValue(
            value = listOf("aa", "ready"),
            nullableValues = listOf(null, "ok"),
            setValues = linkedSetOf("ready"),
            nestedValues = listOf(listOf("aa")),
        )

        assertThat(factory.validator.validate(model)).isEmpty()
    }

    @Test
    fun `nested object validation accepts a valid child`() {
        val model = NestedValue(value = StringValue(value = "ready"))

        assertThat(factory.validator.validate(model)).isEmpty()
    }

    @Test
    fun `nested list validation accepts valid children`() {
        val model = NestedListValue(value = listOf(StringValue(value = "ready")))

        assertThat(factory.validator.validate(model)).isEmpty()
    }

    @Test
    fun `referenced enum with string constraints validates without exceptions`() {
        val model = DirectEnumValue(value = ConstrainedEnum.READY, values = listOf(ConstrainedEnum.READY))

        assertThat(factory.validator.validate(model)).isEmpty()
    }

    @Test
    fun `inline enum with string constraints validates without exceptions`() {
        val model = InlineEnumValue(value = InlineEnumValueValue.READY)

        assertThat(factory.validator.validate(model)).isEmpty()
    }

    @Test
    fun `allOf enum with string constraints validates without exceptions`() {
        val model = AllOfEnumValue(value = Status.READY)

        assertThat(factory.validator.validate(model)).isEmpty()
    }

    @Test
    fun `anyOf enum with string constraints validates without exceptions`() {
        val model = AnyOfEnumValue(value = Status.READY)

        assertThat(factory.validator.validate(model)).isEmpty()
    }

    @Test
    fun `UUID as string accepts a valid value`() {
        val model = UuidStringValue(value = "123e4567-e89b-12d3-a456-426614174000")

        assertThat(factory.validator.validate(model)).isEmpty()
    }

    @Test
    fun `UUID with string constraints validates without exceptions`() {
        val value = UUID.fromString("123e4567-e89b-12d3-a456-426614174000")
        val model = UuidValue(value = value, values = listOf(value))

        assertThat(factory.validator.validate(model)).isEmpty()
    }

    @Test
    fun `UUID as string enforces minimum length`() {
        assertViolation(
            model = UuidStringValue(value = "abc"),
            propertyPath = "value",
            constraint = Size::class,
        )
    }

    @Test
    fun `UUID as string enforces its pattern`() {
        assertViolation(
            model = UuidStringValue(value = "123E4567-E89B-12D3-A456-426614174000"),
            propertyPath = "value",
            constraint = Pattern::class,
        )
    }

    @Test
    fun `custom mapped type with string constraints validates without exceptions`() {
        val model = CustomTypeValue(value = EUR, values = listOf(EUR))

        assertThat(factory.validator.validate(model)).isEmpty()
    }

    @Test
    fun `list of custom mapped type enforces maximum size`() {
        assertViolation(
            model = CustomTypeValue(value = EUR, values = listOf(EUR, USD, GBP)),
            propertyPath = "values",
            constraint = Size::class,
        )
    }

    @Test
    fun `custom mapped object cascades validation`() {
        assertViolation(
            model = MappedObjectValue(value = MappedObject(value = "a"), values = listOf(MappedObject(value = "ab"))),
            propertyPath = "value.value",
            constraint = Size::class,
        )
    }

    @Test
    fun `list of custom mapped object cascades validation to elements`() {
        assertViolation(
            model = MappedObjectValue(value = MappedObject(value = "ab"), values = listOf(MappedObject(value = "a"))),
            propertyPath = "values[0].value",
            constraint = Size::class,
        )
    }

    @Test
    fun `mapped schema types with constraints validate without exceptions`() {
        assertThat(factory.validator.validate(orderLine())).isEmpty()
    }

    @Test
    fun `mapped numeric type enforces the schema bound itself`() {
        val mapper = Helpers.mapper()
        val valid = mapper.writeValueAsString(orderLine())

        assertThat(mapper.readValue(valid, OrderLine::class.java)).isEqualTo(orderLine())
        assertThatThrownBy { mapper.readValue(valid.replace("\"quantity\":5", "\"quantity\":101"), OrderLine::class.java) }
            .isInstanceOf(ValueInstantiationException::class.java)
            .hasMessageContaining("quantity must be between 1 and 100")
    }

    @Test
    fun `unmapped numeric property keeps its bound next to mapped types`() {
        assertViolation(
            model = orderLine().copy(unmappedQuantity = 101),
            propertyPath = "unmappedQuantity",
            constraint = DecimalMax::class,
        )
    }

    @Test
    fun `list of mapped schema type enforces maximum size`() {
        assertViolation(
            model = orderLine().copy(substituteSkus = listOf(Sku("ABC-2"), Sku("ABC-3"), Sku("ABC-4"))),
            propertyPath = "substituteSkus",
            constraint = Size::class,
        )
    }

    @Test
    fun `date-time with string constraints validates without exceptions`() {
        val model = DateTimeValue(value = OffsetDateTime.parse("2026-01-01T00:00:00Z"))

        assertThat(factory.validator.validate(model)).isEmpty()
    }

    @Test
    fun `date-time as string accepts a valid value`() {
        val model = DateTimeStringValue(value = "2026-01-01T00:00:00Z")

        assertThat(factory.validator.validate(model)).isEmpty()
    }

    @Test
    fun `date-time as string enforces its pattern`() {
        assertViolation(
            model = DateTimeStringValue(value = "01/01/2026"),
            propertyPath = "value",
            constraint = Pattern::class,
        )
    }

    @Test
    fun `string enforces minimum length`() {
        assertViolation(
            model = StringValue(value = "a"),
            propertyPath = "value",
            constraint = Size::class,
        )
    }

    @Test
    fun `string enforces maximum length`() {
        assertViolation(
            model = StringValue(value = "abcdef"),
            propertyPath = "value",
            constraint = Size::class,
        )
    }

    @Test
    fun `string pattern rejects uppercase letters`() {
        assertViolation(
            model = StringValue(value = "READY"),
            propertyPath = "value",
            constraint = Pattern::class,
        )
    }

    @Test
    fun `integer enforces its lower bound`() {
        assertViolation(
            model = IntegerValue(value = 0),
            propertyPath = "value",
            constraint = DecimalMin::class,
        )
    }

    @Test
    fun `integer enforces its upper bound`() {
        assertViolation(
            model = IntegerValue(value = 11),
            propertyPath = "value",
            constraint = DecimalMax::class,
        )
    }

    @Test
    fun `decimal excludes its lower bound`() {
        assertViolation(
            model = DecimalValue(value = BigDecimal("1.5")),
            propertyPath = "value",
            constraint = DecimalMin::class,
        )
    }

    @Test
    fun `decimal excludes its upper bound`() {
        assertViolation(
            model = DecimalValue(value = BigDecimal("9.5")),
            propertyPath = "value",
            constraint = DecimalMax::class,
        )
    }

    @Test
    fun `list enforces minimum size`() {
        assertViolation(
            model = ListValue(value = emptyList()),
            propertyPath = "value",
            constraint = Size::class,
        )
    }

    @Test
    fun `list enforces maximum size`() {
        assertViolation(
            model = ListValue(value = listOf("aa", "bb", "cc")),
            propertyPath = "value",
            constraint = Size::class,
        )
    }

    @Test
    fun `string array elements enforce minimum length`() {
        assertViolation(ListValue(value = listOf("a")), "value[0].<list element>", Size::class)
    }

    @Test
    fun `string array elements enforce maximum length`() {
        assertViolation(ListValue(value = listOf("abcdef")), "value[0].<list element>", Size::class)
    }

    @Test
    fun `string array elements enforce their pattern`() {
        assertViolation(ListValue(value = listOf("READY")), "value[0].<list element>", Pattern::class)
    }

    @Test
    fun `nullable string array elements still validate non-null values`() {
        assertViolation(
            ListValue(value = listOf("ready"), nullableValues = listOf(null, "a")),
            "nullableValues[1].<list element>",
            Size::class,
        )
    }

    @Test
    fun `string set elements enforce their pattern`() {
        assertViolation(
            ListValue(value = listOf("ready"), setValues = linkedSetOf("READY")),
            "setValues[].<iterable element>",
            Pattern::class,
        )
    }

    @Test
    fun `nested string array elements enforce maximum length`() {
        assertViolation(
            ListValue(value = listOf("ready"), nestedValues = listOf(listOf("abcdef"))),
            "nestedValues[0].<list element>[0].<list element>",
            Size::class,
        )
    }

    @Test
    fun `UUID array elements generated as strings enforce string constraints`() {
        assertViolation(
            UuidStringValue(value = "123e4567-e89b-12d3-a456-426614174000", values = listOf("abc")),
            "values[0].<list element>",
            Size::class,
        )
    }

    @Test
    fun `nested object validation reports the child property`() {
        assertViolation(
            model = NestedValue(value = StringValue(value = "READY")),
            propertyPath = "value.value",
            constraint = Pattern::class,
        )
    }

    @Test
    fun `nested list validation reports the child index and property`() {
        assertViolation(
            model = NestedListValue(value = listOf(StringValue(value = "READY"))),
            propertyPath = "value[0].value",
            constraint = Pattern::class,
        )
    }

    @Test
    fun `nested set validation reports the child property`() {
        assertViolation(
            model = NestedSetValue(value = linkedSetOf(StringValue(value = "READY"))),
            propertyPath = "value[].value",
            constraint = Pattern::class,
        )
    }

    @Test
    fun `map value validation reports the child property`() {
        assertViolation(
            model = MapValue(value = mapOf("first" to StringValue(value = "READY"))),
            propertyPath = "value[first].value",
            constraint = Pattern::class,
        )
    }

    @Test
    fun `nested set validation accepts valid children`() {
        val model = NestedSetValue(value = linkedSetOf(StringValue(value = "ready")))

        assertThat(factory.validator.validate(model)).isEmpty()
    }

    @Test
    fun `map value validation accepts valid children`() {
        val model = MapValue(value = mapOf("first" to StringValue(value = "ready")))

        assertThat(factory.validator.validate(model)).isEmpty()
    }

    @Test
    fun `typed map value validation reports the child property`() {
        assertViolation(
            model = TypedMapValue(value = mapOf("first" to ValueValue(text = "READY"))),
            propertyPath = "value[first].text",
            constraint = Pattern::class,
        )
    }

    @Test
    fun `typed map value validation accepts valid children`() {
        val model = TypedMapValue(value = mapOf("first" to ValueValue(text = "ready")))

        assertThat(factory.validator.validate(model)).isEmpty()
    }

    @Test
    fun `merge patch accepts an absent value`() {
        assertThat(factory.validator.validate(MergePatchValue())).isEmpty()
    }

    @Test
    fun `merge patch accepts a present value`() {
        val model = MergePatchValue(value = JsonNullable.of(listOf("Alice")))

        assertThat(factory.validator.validate(model)).isEmpty()
    }

    @Test
    fun `merge patch rejects an explicit null for a non-nullable property`() {
        assertViolation(
            model = MergePatchValue(value = JsonNullable.of(null)),
            propertyPath = "value",
            constraint = NotNull::class,
        )
    }

    @Test
    fun `merge patch accepts an explicit null for a nullable property`() {
        val model = MergePatchValue(nullableValue = JsonNullable.of(null))

        assertThat(factory.validator.validate(model)).isEmpty()
    }

    @Test
    fun `generated models do not use the deprecated container level Valid`() {
        // A fresh factory forces metadata building, which is when HV000271 is reported.
        val warnings =
            captureHibernateWarnings {
                freshValidator().use { validating ->
                    validating.validator.validate(
                        NestedListValue(value = listOf(StringValue(value = "ready"))),
                    )
                    validating.validator.validate(
                        NestedSetValue(value = linkedSetOf(StringValue(value = "ready"))),
                    )
                    validating.validator.validate(
                        MapValue(value = mapOf("first" to StringValue(value = "ready"))),
                    )
                    validating.validator.validate(
                        TypedMapValue(value = mapOf("first" to ValueValue(text = "ready"))),
                    )
                }
            }

        assertThat(warnings)
            .describedAs("container-level @Valid deprecation warnings")
            .noneMatch { it.contains("HV000271") }
    }

    @Test
    fun `the deprecated container level Valid is detected`() {
        // Positive control: proves the capture above would fail if fabrikt regressed to `@Valid List<T>`.
        val warnings =
            captureHibernateWarnings {
                freshValidator().use { validating ->
                    validating.validator.validate(LegacyContainerValidModel())
                }
            }

        assertThat(warnings).anyMatch { it.contains("HV000271") }
    }

    private fun orderLine() =
        OrderLine(
            quantity = Quantity(5),
            unmappedQuantity = 5,
            sku = Sku("ABC-1"),
            labels = Labels(mapOf("color" to "red")),
            substituteSkus = listOf(Sku("ABC-2")),
            quantityByWarehouse = mapOf("east" to Quantity(5)),
        )

    private fun freshValidator(): ValidatorFactory =
        Validation.byDefaultProvider().configure()
            .messageInterpolator(ParameterMessageInterpolator())
            .buildValidatorFactory()

    private inline fun captureHibernateWarnings(block: () -> Unit): List<String> {
        val messages = mutableListOf<String>()
        val logger = Logger.getLogger("org.hibernate.validator")
        val handler =
            object : Handler() {
                override fun publish(record: LogRecord) {
                    messages += record.message
                }

                override fun flush() = Unit

                override fun close() = Unit
            }
        val previousLevel = logger.level
        logger.addHandler(handler)
        logger.level = Level.ALL
        try {
            block()
        } finally {
            logger.removeHandler(handler)
            logger.level = previousLevel
        }
        return messages
    }

    private fun assertViolation(
        model: Any,
        propertyPath: String,
        constraint: KClass<out Annotation>,
    ) {
        val violations = factory.validator.validate(model)

        assertThat(violations).hasSize(1)
        val violation = violations.single()
        assertThat(violation.propertyPath.toString()).isEqualTo(propertyPath)
        assertThat(violation.constraintDescriptor.annotation.annotationClass).isEqualTo(constraint)
    }

    private companion object {
        val EUR: Currency = Currency.getInstance("EUR")
        val USD: Currency = Currency.getInstance("USD")
        val GBP: Currency = Currency.getInstance("GBP")
    }
}
