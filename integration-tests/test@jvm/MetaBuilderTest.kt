import de.infix.testBalloon.framework.core.testSuite
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.BuilderRequired
import dev.sebvil.builderDslGen.MetaBuilder
import io.kotest.matchers.shouldBe

interface MetaMarker {
    fun marker(): String = "meta"
}

@MetaBuilder(implements = MetaMarker::class)
annotation class Model

@MetaBuilder
annotation class PlainModel

@Model
data class MetaThing(val value: Int = 0)

@PlainModel
@Builder
data class DoubleAnnotatedThing(@BuilderRequired val name: String)

@PlainModel
data class MetaParent(val child: MetaChild, val label: String = "")

@Model
data class MetaChild(val value: Int = 0)

val MetaBuilderTest by testSuite {
    test("meta-annotated class gets a builder and dsl") {
        buildMetaThing { value = 4 } shouldBe MetaThing(4)
    }

    test("meta-annotation implements is applied") {
        val marker: MetaMarker = MetaThingBuilder()
        marker.marker() shouldBe "meta"
    }

    test("class with builder and meta-annotation builds once") {
        DoubleAnnotatedThingBuilder(name = "a").build() shouldBe DoubleAnnotatedThing("a")
    }

    test("meta-annotated classes nest as builders") {
        buildMetaParent { child { value = 2 } } shouldBe MetaParent(MetaChild(2))
    }
}
