import de.infix.testBalloon.framework.core.testSuite
import dev.sebvil.builderDslGen.Builder
import io.kotest.matchers.shouldBe
import java.time.DayOfWeek
import java.util.UUID

/** A class without a builder, like one from a third-party library. */
data class Plain(val value: Int)

@Builder
data class PlainHolder(val plain: Plain, val nullablePlain: Plain?, val uuid: UUID, val name: String)

@Builder
data class HasPlainHolder(val holder: PlainHolder, val count: Int)

@Builder
data class OnlyNullablePlain(val plain: Plain?)

val PlainClassesTest by testSuite {

    testSuite("non-null class without a builder") {
        val id = UUID.randomUUID()

        test("is a constructor parameter of the builder") {
            PlainHolderBuilder(plain = Plain(1), uuid = id).build() shouldBe
                PlainHolder(Plain(1), null, id, "")
        }

        test("is a parameter of the dsl function") {
            buildPlainHolder(plain = Plain(2), uuid = id) { name = "x" } shouldBe
                PlainHolder(Plain(2), null, id, "x")
        }

        test("makes a class containing it mandatory too") {
            buildHasPlainHolder(holder = PlainHolder(Plain(3), null, id, "")) { count = 4 }.count shouldBe 4
        }
    }

    testSuite("nullable class without a builder") {
        test("defaults to null and can be set") {
            OnlyNullablePlainBuilder().build() shouldBe OnlyNullablePlain(null)
            buildOnlyNullablePlain { plain = Plain(5) } shouldBe OnlyNullablePlain(Plain(5))
        }
    }

    test("toBuilder copies the values") {
        val holder = PlainHolder(Plain(1), Plain(2), UUID.randomUUID(), "n")
        holder.toBuilder().build() shouldBe holder
    }
}
