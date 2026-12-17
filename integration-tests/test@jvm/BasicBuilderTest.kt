import de.infix.testBalloon.framework.core.testSuite
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.BuilderRequired
import io.kotest.matchers.shouldBe

val BasicBuilderTest by testSuite {

    testSuite("Builder produces right data class when all properties are set") {
        listOf(
            BasicClass(intProperty = 0, stringProperty = ""),
            BasicClass(intProperty = 1, stringProperty = ""),
            BasicClass(intProperty = 0, stringProperty = "hello")
        ).forEach { dataClass ->
            test("for $dataClass") {
                BasicClassBuilder().apply {
                    intProperty = dataClass.intProperty
                    stringProperty = dataClass.stringProperty
                }.build() shouldBe dataClass
            }
        }
    }

    testSuite("DSL produces right data class when all properties are set") {
        listOf(
            BasicClass(intProperty = 0, stringProperty = ""),
            BasicClass(intProperty = 1, stringProperty = ""),
            BasicClass(intProperty = 0, stringProperty = "hello")
        ).forEach { dataClass ->
            test("for $dataClass") {
                buildBasicClass {
                    intProperty = dataClass.intProperty
                    stringProperty = dataClass.stringProperty
                } shouldBe dataClass
            }
        }
    }

    testSuite("with required field") {
        testSuite("Builder produces right data class when all properties are set") {
            listOf(
                RequiredFieldClass(intProperty = 0, stringProperty = ""),
                RequiredFieldClass(intProperty = 1, stringProperty = ""),
                RequiredFieldClass(intProperty = 0, stringProperty = "hello")
            ).forEach { dataClass ->
                test("for $dataClass") {
                    RequiredFieldClassBuilder(intProperty = dataClass.intProperty).apply {
                        stringProperty = dataClass.stringProperty
                    }.build() shouldBe dataClass
                }
            }
        }

        testSuite("DSL produces right data class when all properties are set") {
            listOf(
                RequiredFieldClass(intProperty = 0, stringProperty = ""),
                RequiredFieldClass(intProperty = 1, stringProperty = ""),
                RequiredFieldClass(intProperty = 0, stringProperty = "hello")
            ).forEach { dataClass ->
                test("for $dataClass") {
                    buildRequiredFieldClass(intProperty = dataClass.intProperty) {
                        stringProperty = dataClass.stringProperty
                    } shouldBe dataClass
                }
            }
        }
    }


}

@Builder
data class BasicClass(
    val intProperty: Int,
    val stringProperty: String,
)

@Builder
data class RequiredFieldClass(
    @BuilderRequired val intProperty: Int,
    val stringProperty: String,
)