import de.infix.testBalloon.framework.core.testSuite
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.DefaultEnum
import dev.sebvil.builderDslGen.BuilderRequired
import io.kotest.matchers.shouldBe
import other.OtherPackageColor
import other.OtherPackageHolder

val EnumsTest by testSuite {

    testSuite("defaults") {
        listOf(
            "builder" to EnumDefaultsBuilder(requiredNullable = null).build(),
            "dsl" to buildEnumDefaults(requiredNullable = null) { }
        ).forEach { [testCase, result] ->
            test("$testCase uses the annotated entry, or null for nullable ones without an annotation") {
                result shouldBe EnumDefaults(
                    color = Color.GREEN,
                    nullableWithDefault = Color.BLUE,
                    nullable = null,
                    required = Color.RED,
                    requiredNullable = null,
                )
            }
        }

        test("required nullable one without an annotation must be passed") {
            EnumDefaultsBuilder(requiredNullable = Color.BLUE).build().requiredNullable shouldBe Color.BLUE
        }
    }

    testSuite("modifying") {
        test("optional ones are vars, and nullable ones can be set to null") {
            buildEnumDefaults(requiredNullable = null) {
                color = Color.RED
                nullableWithDefault = null
                nullable = Color.GREEN
            } shouldBe EnumDefaults(Color.RED, null, Color.GREEN, Color.RED, null)
        }

        test("required one with a default can be overridden") {
            EnumDefaultsBuilder(required = Color.BLUE, requiredNullable = null).build().required shouldBe Color.BLUE
        }
    }

    testSuite("non-null without a default annotation") {
        test("is a constructor parameter of the builder") {
            MandatoryEnumBuilder(color = Color.BLUE).build() shouldBe MandatoryEnum(Color.BLUE, 0)
        }

        test("is a parameter of the dsl function") {
            buildMandatoryEnum(color = Color.GREEN) { count = 1 } shouldBe MandatoryEnum(Color.GREEN, 1)
        }

        test("makes a class containing it mandatory too") {
            buildHasMandatoryEnum(child = MandatoryEnum(Color.RED, 2)) { }.child shouldBe
                    MandatoryEnum(Color.RED, 2)
        }

        test("is passed to the nested dsl function of a nullable nested class") {
            buildHasNullableMandatoryEnum {
                child(color = Color.BLUE) { count = 3 }
            } shouldBe HasNullableMandatoryEnum(MandatoryEnum(Color.BLUE, 3))
        }
    }

    test("class whose enums all have defaults can be nested without being passed") {
        buildHasDefaultedEnum {
            child { color = Color.BLUE }
        }.child.color shouldBe Color.BLUE
    }

    testSuite("declared elsewhere") {
        test("in another package, or nested in a class") {
            buildForeignEnums { } shouldBe ForeignEnums(
                otherPackage = OtherPackageColor.GREEN,
                nestedInOtherPackage = OtherPackageHolder.Size.LARGE,
                nested = Outer.Inner.Mode.ON,
                kotlinLibrary = AnnotationTarget.FIELD,
                javaLibrary = java.time.DayOfWeek.FRIDAY,
            )
        }

        test("without defaults") {
            val builder = RequiredForeignEnumsBuilder(
                otherPackage = OtherPackageColor.RED,
                nested = Outer.Inner.Mode.OFF,
            )
            builder.build() shouldBe RequiredForeignEnums(OtherPackageColor.RED, Outer.Inner.Mode.OFF)
        }
    }

    test("entry names that need escaping") {
        EscapedEntryBuilder().build().value shouldBe Keyword.`in`
    }

    testSuite("in collections") {
        test("can be added to") {
            buildEnumCollections {
                list.apply { add(Color.RED) }
                set.apply { add(OtherPackageColor.GREEN) }
                map.apply { put(Color.BLUE, Outer.Inner.Mode.ON) }
            } shouldBe EnumCollections(
                list = listOf(Color.RED),
                set = setOf(OtherPackageColor.GREEN),
                map = mapOf(Color.BLUE to Outer.Inner.Mode.ON),
                nullableElements = emptyList(),
            )
        }

        test("toBuilder copies them") {
            val list = mutableListOf(Color.RED)
            val original = EnumCollections(list, emptySet(), emptyMap(), listOf(null, Color.BLUE))
            val builder = original.toBuilder()
            builder.build() shouldBe original
            builder.list.apply { add(Color.GREEN) }
            list shouldBe listOf(Color.RED)
        }
    }

    testSuite("toBuilder") {
        test("does not replace the instance's values with defaults") {
            val original = EnumDefaults(Color.RED, null, null, Color.BLUE, null)
            original.toBuilder().build() shouldBe original
        }

        test("can be modified") {
            val original = EnumDefaults(Color.RED, Color.RED, Color.RED, Color.RED, Color.RED)
            original.toBuilder().apply {
                color = Color.BLUE
                nullable = null
            }.build() shouldBe original.copy(color = Color.BLUE, nullable = null)
        }

        test("mandatory and nested ones round trip") {
            val original = HasNullableMandatoryEnum(MandatoryEnum(Color.GREEN, 4))
            original.toBuilder().build() shouldBe original
            val defaulted = HasDefaultedEnum(DefaultedEnum(Color.BLUE))
            defaulted.toBuilder().build() shouldBe defaulted
        }
    }
}

enum class Color { RED, GREEN, BLUE }

class Outer {
    class Inner {
        enum class Mode { ON, OFF }
    }
}

@Suppress("EnumEntryName")
enum class Keyword { `in`, other }

@Builder
data class EnumDefaults(
    @DefaultEnum("GREEN") val color: Color,
    @DefaultEnum("BLUE") val nullableWithDefault: Color?,
    val nullable: Color?,
    @BuilderRequired @DefaultEnum("RED") val required: Color,
    @BuilderRequired val requiredNullable: Color? = null,
)

@Builder
data class MandatoryEnum(val color: Color, val count: Int)

@Builder
data class HasMandatoryEnum(val child: MandatoryEnum)

@Builder
data class HasNullableMandatoryEnum(val child: MandatoryEnum?)

@Builder
data class DefaultedEnum(@DefaultEnum("RED") val color: Color)

@Builder
data class HasDefaultedEnum(val child: DefaultedEnum)

@Builder
data class ForeignEnums(
    @DefaultEnum("GREEN") val otherPackage: OtherPackageColor,
    @DefaultEnum("LARGE") val nestedInOtherPackage: OtherPackageHolder.Size,
    @DefaultEnum("ON") val nested: Outer.Inner.Mode,
    @DefaultEnum("FIELD") val kotlinLibrary: AnnotationTarget,
    @DefaultEnum("FRIDAY") val javaLibrary: java.time.DayOfWeek,
)

@Builder
data class RequiredForeignEnums(val otherPackage: OtherPackageColor, val nested: Outer.Inner.Mode)

@Builder
data class EscapedEntry(@DefaultEnum("in") val value: Keyword)

@Builder
data class EnumCollections(
    val list: List<Color>,
    val set: Set<OtherPackageColor>,
    val map: Map<Color, Outer.Inner.Mode>,
    val nullableElements: List<Color?>,
)
