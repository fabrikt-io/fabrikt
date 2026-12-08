package com.cjbooms.fabrikt.models.kotlinx

import com.example.discriminated.models.ActiveInboundShipment
import com.example.discriminated.models.Adjustment
import com.example.discriminated.models.AdjustmentCategoryStandard
import com.example.discriminated.models.AdjustmentClosed
import com.example.discriminated.models.AdjustmentCorrectionOpen
import com.example.discriminated.models.AdjustmentOpen
import com.example.discriminated.models.AdjustmentStandardOpen
import com.example.discriminated.models.Shipment
import com.example.discriminated.models.ShipmentInbound
import com.example.discriminated.models.ShipmentInboundDraft
import com.example.discriminated.models.ShipmentInboundDraftEu
import com.example.discriminated.models.ShipmentInboundScheduledEu
import com.example.discriminated.models.ShipmentOutbound
import com.example.models.InlinePhoneEnvelope
import com.example.models.LandlinePhone
import com.example.models.Module
import com.example.models.ModuleA
import com.example.models.Phone
import com.example.models.State
import com.example.models.StateA
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class KotlinxSerializationOneOfPolymorphicTest {

    @Test
    fun `must deserialize an inline union nested inside another inline object`() {
        val payload = """{"details":{"phone":{"type":"landline","number":"123","area_code":"456"}}}"""
        val result = kotlinx.serialization.json.Json.decodeFromString<InlinePhoneEnvelope>(payload)

        assertThat(result.details!!.phone).isEqualTo(LandlinePhone(number = "123", areaCode = "456"))
        assertThat(kotlinx.serialization.json.Json.decodeFromString<InlinePhoneEnvelope>(kotlinx.serialization.json.Json.encodeToString(result))).isEqualTo(result)
    }

    @Nested
    inner class DefaultClassDiscriminator {

        /**
         * "Phone" class hierarchy uses the default polymorphic discriminator "type"
         */

        @Test
        fun `must serialize Phone with type info`() {
            val phone: Phone = LandlinePhone(number = "1234567890", areaCode = "123")
            val json = kotlinx.serialization.json.Json.encodeToString(phone)

            // Note that "type" is added because we are serializing a subtype of Phone
            // (See https://github.com/Kotlin/kotlinx.serialization/blob/master/docs/polymorphism.md#sealed-classes)
            assertThat(json).isEqualTo("""
            {"type":"landline","number":"1234567890","area_code":"123"}
        """.trimIndent())
        }

        @Test
        fun `must serialize LandlinePhone without type info`() {
            val phone: LandlinePhone = LandlinePhone(number = "1234567890", areaCode = "123")
            val json = kotlinx.serialization.json.Json.encodeToString(phone)

            // Note that "type" is not added because we are serializing the specific class LandlinePhone
            // (See https://github.com/Kotlin/kotlinx.serialization/blob/master/docs/polymorphism.md#sealed-classes)
            assertThat(json).isEqualTo("""
            {"number":"1234567890","area_code":"123"}
        """.trimIndent())
        }

        @Test
        fun `must deserialize Phone into LandlinePhone`() {
            val json = """
            {"type":"landline","number":"1234567890","area_code":"123"}
        """.trimIndent()
            val phone: Phone = kotlinx.serialization.json.Json.decodeFromString(json)
            assertThat(phone).isEqualTo(LandlinePhone(number = "1234567890", areaCode = "123"))
        }

        @Test
        fun `must deserialize LandlinePhone specific class`() {
            val json = """
            {"number":"1234567890","area_code":"123"}
        """.trimIndent()
            val phone: LandlinePhone = kotlinx.serialization.json.Json.decodeFromString(json)
            assertThat(phone).isEqualTo(LandlinePhone(number = "1234567890", areaCode = "123"))
        }
    }

    @OptIn(ExperimentalSerializationApi::class)
    @Nested
    inner class ExplicitClassDiscriminator {

        /**
         * "Module" class hierarchy uses "moduleType" as discriminator
         */

        @Test
        fun `must serialize Module with type info`() {
            val module: Module = ModuleA
            val json = kotlinx.serialization.json.Json.encodeToString(module)

            // Note that "moduleType" is added because we are serializing a subtype of Module
            // (See https://github.com/Kotlin/kotlinx.serialization/blob/master/docs/polymorphism.md#sealed-classes)
            assertThat(json).isEqualTo(
                """
                {"moduleType":"a"}
            """.trimIndent()
            )
        }

        @Test
        fun `must serialize ModuleA without type info`() {
            val module: ModuleA = ModuleA
            val json = kotlinx.serialization.json.Json.encodeToString(module)

            // Note that "moduleType" is not added because we are serializing the specific class ModuleA
            // (See https://github.com/Kotlin/kotlinx.serialization/blob/master/docs/polymorphism.md#sealed-classes)
            assertThat(json).isEqualTo(
                """
                {}
            """.trimIndent()
            )
        }

        @Test
        fun `must deserialize Module into ModuleA`() {
            val json = """
                {"moduleType":"a"}
            """.trimIndent()
            val module: Module = kotlinx.serialization.json.Json.decodeFromString(json)
            assertThat(module).isEqualTo(ModuleA)
        }

        @Test
        fun `must deserialize ModuleA specific class`() {
            val json = """
                {}
            """.trimIndent()
            val module: ModuleA = kotlinx.serialization.json.Json.decodeFromString(json)
            assertThat(module).isEqualTo(ModuleA)
        }
    }

    @OptIn(ExperimentalSerializationApi::class)
    @Nested
    inner class EnumDiscriminator {

        /**
         * "State" class hierarchy uses enum "status" as discriminator
         */

        @Test
        fun `must serialize State with type info`() {
            val module: State = StateA
            val json = kotlinx.serialization.json.Json.encodeToString(module)

            // Note that "moduleType" is added because we are serializing a subtype of Module
            // (See https://github.com/Kotlin/kotlinx.serialization/blob/master/docs/polymorphism.md#sealed-classes)
            assertThat(json).isEqualTo(
                """
                {"status":"a"}
            """.trimIndent()
            )
        }

        @Test
        fun `must deserialize State into StateA`() {
            val json = """
                {"status":"a"}
            """.trimIndent()
            val state: State = kotlinx.serialization.json.Json.decodeFromString(json)
            assertThat(state).isEqualTo(StateA)
        }
    }

    @Nested
    inner class NestedMultiDiscriminatorOneOf {
        @Test
        fun `must round-trip 3-level nested oneOf through top-level union with default Json`() {
            val draft: Shipment = ShipmentInboundDraftEu(id = "s1")
            val json = Json.encodeToString(draft)
            assertThat(json).isEqualTo("""{"id":"s1","direction":"inbound","stage":"draft","region":"eu"}""")
            assertThat(Json.decodeFromString<Shipment>(json)).isEqualTo(draft)

            val scheduled: Shipment = ShipmentInboundScheduledEu(id = "s2")
            assertThat(Json.decodeFromString<Shipment>(Json.encodeToString(scheduled))).isEqualTo(scheduled)

            val outbound: Shipment = ShipmentOutbound(id = "s3")
            assertThat(Json.decodeFromString<Shipment>(Json.encodeToString(outbound))).isEqualTo(outbound)
        }

        @Test
        fun `must round-trip intermediate unions and concrete leaf`() {
            val json = """{"id":"s1","direction":"inbound","stage":"draft","region":"eu"}"""
            val expected = ShipmentInboundDraftEu(id = "s1")

            assertThat(Json.decodeFromString<ShipmentInbound>(json)).isEqualTo(expected)
            assertThat(Json.decodeFromString<ShipmentInboundDraft>(json)).isEqualTo(expected)
            assertThat(Json.decodeFromString<ShipmentInboundDraftEu>(json)).isEqualTo(expected)

            val asIntermediate: ShipmentInbound = expected
            assertThat(Json.encodeToString(asIntermediate)).isEqualTo(json)
        }

        @Test
        fun `must round-trip shared leaf through second union`() {
            val active: ActiveInboundShipment = ShipmentInboundDraftEu(id = "s1")
            assertThat(Json.decodeFromString<ActiveInboundShipment>(Json.encodeToString(active))).isEqualTo(active)
        }

        @Test
        fun `must round-trip nested oneOf with many-to-one discriminator mapping`() {
            val manual: Adjustment = AdjustmentStandardOpen(id = "a1", category = AdjustmentCategoryStandard.MANUAL)
            assertThat(Json.decodeFromString<Adjustment>(Json.encodeToString(manual))).isEqualTo(manual)

            val other: AdjustmentOpen = AdjustmentStandardOpen(id = "a2", category = AdjustmentCategoryStandard.OTHER)
            assertThat(Json.decodeFromString<Adjustment>(Json.encodeToString(other))).isEqualTo(other)

            val correction: Adjustment = AdjustmentCorrectionOpen(id = "a3")
            assertThat(Json.decodeFromString<Adjustment>(Json.encodeToString(correction))).isEqualTo(correction)

            val closed: Adjustment = AdjustmentClosed(id = "a4")
            assertThat(Json.decodeFromString<Adjustment>(Json.encodeToString(closed))).isEqualTo(closed)
        }

        @Test
        fun `must throw SerializationException on unknown or missing discriminator`() {
            val unknownDirection = """{"id":"s1","direction":"sideways","stage":"draft","region":"eu"}"""
            assertThatThrownBy { Json.decodeFromString<Shipment>(unknownDirection) }
                .isInstanceOf(SerializationException::class.java)

            val missingRegion = """{"id":"s1","direction":"inbound","stage":"draft"}"""
            assertThatThrownBy { Json.decodeFromString<Shipment>(missingRegion) }
                .isInstanceOf(SerializationException::class.java)
        }
    }
}
