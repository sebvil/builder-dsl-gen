import de.infix.testBalloon.framework.core.testSuite
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.DefaultBoolean
import dev.sebvil.builderDslGen.DefaultByte
import dev.sebvil.builderDslGen.DefaultChar
import dev.sebvil.builderDslGen.DefaultDouble
import dev.sebvil.builderDslGen.DefaultFloat
import dev.sebvil.builderDslGen.DefaultInt
import dev.sebvil.builderDslGen.DefaultLong
import dev.sebvil.builderDslGen.DefaultShort
import dev.sebvil.builderDslGen.DefaultString
import dev.sebvil.builderDslGen.DefaultUByte
import dev.sebvil.builderDslGen.DefaultUInt
import dev.sebvil.builderDslGen.DefaultULong
import dev.sebvil.builderDslGen.DefaultUShort
import dev.sebvil.builderDslGen.BuilderRequired
import io.kotest.matchers.shouldBe

val DefaultValuesTest by testSuite {

    testSuite("without annotations") {
        listOf(
            "builder" to WithoutAnnotationsDefaultsBuilder().build(),
            "dsl" to buildWithoutAnnotationsDefaults { }
        ).forEach { [testCase, result] ->
            test("$testCase uses correct defaults when there are no annotations") {
                result shouldBe WithoutAnnotationsDefaults(
                    booleanProperty = false,
                    byteProperty = 0,
                    shortProperty = 0,
                    intProperty = 0,
                    longProperty = 0,
                    charProperty = Char(0),
                    floatProperty = 0.0f,
                    doubleProperty = 0.0,
                    stringProperty = "",
                    uByteProperty = 0u,
                    uShortProperty = 0u,
                    uIntProperty = 0u,
                    uLongProperty = 0u,
                )
            }
        }
    }

    testSuite("with annotations") {
        listOf(
            "builder" to WithAnnotationsDefaultsBuilder().build(),
            "dsl" to buildWithAnnotationsDefaults { }
        ).forEach { [testCase, result] ->
            test("$testCase uses the value from the default-value annotation") {
                result shouldBe WithAnnotationsDefaults(
                    booleanProperty = true,
                    byteProperty = 5,
                    shortProperty = 6,
                    intProperty = 42,
                    longProperty = 7L,
                    charProperty = 'a',
                    floatProperty = 1.5f,
                    doubleProperty = 2.5,
                    stringProperty = "hello",
                    uByteProperty = 1u,
                    uShortProperty = 2u,
                    uIntProperty = 3u,
                    uLongProperty = 4u,
                )
            }
        }
    }

    testSuite("nullable without annotations") {
        listOf(
            "builder" to NullableDefaultsBuilder().build(),
            "dsl" to buildNullableDefaults { }
        ).forEach { [testCase, result] ->
            test("$testCase defaults to null when the property is nullable and has no annotation") {
                result shouldBe NullableDefaults(
                    booleanProperty = null,
                    byteProperty = null,
                    shortProperty = null,
                    intProperty = null,
                    longProperty = null,
                    charProperty = null,
                    floatProperty = null,
                    doubleProperty = null,
                    stringProperty = null,
                    uByteProperty = null,
                    uShortProperty = null,
                    uIntProperty = null,
                    uLongProperty = null,
                )
            }
        }
    }

    testSuite("required property with annotation") {
        listOf(
            "builder" to DefaultAnnotationForRequiredPropertyBuilder().build(),
            "dsl" to buildDefaultAnnotationForRequiredProperty() { }
        ).forEach { [testCase, result] ->
            test("$testCase defaults to null when the property is nullable and has no annotation") {
                result shouldBe DefaultAnnotationForRequiredProperty(
                    requiredInt = 42
                )
            }
        }
    }

    testSuite("special decimal values are generated properly") {
        listOf(
            "builder" to DefaultSpecialDecimalsBuilder().build(),
            "dsl" to buildDefaultSpecialDecimals {}
        ).forEach { [testCase, result] ->
            test("when using $testCase") {
                result shouldBe DefaultSpecialDecimals(
                    negativeInfinity = Double.NEGATIVE_INFINITY,
                    positiveInfinity = Double.POSITIVE_INFINITY,
                    nan = Double.NaN,
                    negativeInfinityF = Float.NEGATIVE_INFINITY,
                    positiveInfinityF = Float.POSITIVE_INFINITY,
                    nanF = Float.NaN
                )
            }
        }
    }
}

@Builder
data class WithoutAnnotationsDefaults(
    val booleanProperty: Boolean,
    val byteProperty: Byte,
    val shortProperty: Short,
    val intProperty: Int,
    val longProperty: Long,
    val charProperty: Char,
    val floatProperty: Float,
    val doubleProperty: Double,
    val stringProperty: String,
    val uByteProperty: UByte,
    val uShortProperty: UShort,
    val uIntProperty: UInt,
    val uLongProperty: ULong,
)

@Builder
data class WithAnnotationsDefaults(
    @DefaultBoolean(true) val booleanProperty: Boolean,
    @DefaultByte(5) val byteProperty: Byte,
    @DefaultShort(6) val shortProperty: Short,
    @DefaultInt(42) val intProperty: Int,
    @DefaultLong(7L) val longProperty: Long,
    @DefaultChar('a') val charProperty: Char,
    @DefaultFloat(1.5f) val floatProperty: Float,
    @DefaultDouble(2.5) val doubleProperty: Double,
    @DefaultString("hello") val stringProperty: String,
    @DefaultUByte(1u) val uByteProperty: UByte,
    @DefaultUShort(2u) val uShortProperty: UShort,
    @DefaultUInt(3u) val uIntProperty: UInt,
    @DefaultULong(4u) val uLongProperty: ULong,
)

@Builder
data class NullableDefaults(
    val booleanProperty: Boolean?,
    val byteProperty: Byte?,
    val shortProperty: Short?,
    val intProperty: Int?,
    val longProperty: Long?,
    val charProperty: Char?,
    val floatProperty: Float?,
    val doubleProperty: Double?,
    val stringProperty: String?,
    val uByteProperty: UByte?,
    val uShortProperty: UShort?,
    val uIntProperty: UInt?,
    val uLongProperty: ULong?,
)


@Builder
data class DefaultAnnotationForRequiredProperty(@BuilderRequired @DefaultInt(42) val requiredInt: Int)

@Builder
data class DefaultSpecialDecimals(
    @DefaultDouble(Double.NEGATIVE_INFINITY) val negativeInfinity: Double,
    @DefaultDouble(Double.POSITIVE_INFINITY) val positiveInfinity: Double,
    @DefaultDouble(Double.NaN) val nan: Double,
    @DefaultFloat(Float.NEGATIVE_INFINITY) val negativeInfinityF: Float,
    @DefaultFloat(Float.POSITIVE_INFINITY) val positiveInfinityF: Float,
    @DefaultFloat(Float.NaN) val nanF: Float,
)