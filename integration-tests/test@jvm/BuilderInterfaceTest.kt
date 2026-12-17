import de.infix.testBalloon.framework.core.testSuite
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.BuilderRequired
import io.kotest.matchers.shouldBe

interface Describable {
    val prefix: String get() = "built"
    fun describe(): String = "$prefix thing"
}

@Builder(implements = Describable::class)
data class DescribableThing(val value: Int)

@Builder(implements = Describable::class)
data class RequiredDescribableThing(@BuilderRequired val value: Int)

val BuilderInterfaceTest by testSuite {
    test("builder can be used as the interface") {
        val describable: Describable = DescribableThingBuilder()
        describable.describe() shouldBe "built thing"
    }

    test("builder with required properties still builds") {
        val builder = RequiredDescribableThingBuilder(value = 3)
        (builder as Describable).prefix shouldBe "built"
        builder.build() shouldBe RequiredDescribableThing(3)
    }

    test("dsl is unaffected") {
        buildDescribableThing { value = 2 } shouldBe DescribableThing(2)
    }
}
