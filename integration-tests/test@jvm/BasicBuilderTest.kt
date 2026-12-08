import de.infix.testBalloon.framework.core.testSuite
import dev.sebvil.builderDslGen.Builder
import io.kotest.matchers.shouldBe

val BasicBuilderTest by testSuite {
    test("a") {

    }

    testSuite("builder produces right data class when all properties are set") {
        listOf(
            Bar(intProperty = 0, stringProperty = ""),
            Bar(intProperty = 1, stringProperty = ""),
            Bar(intProperty = 0, stringProperty = "hello")
        ).forEach { dataClass ->
            test("for $dataClass") {
                BarBuilder().apply {
                    intProperty = dataClass.intProperty
                    stringProperty = dataClass.stringProperty
                }.build() shouldBe dataClass
            }
        }
    }


}

@Builder
data class Bar(
    val intProperty: Int,
    val stringProperty: String,
)