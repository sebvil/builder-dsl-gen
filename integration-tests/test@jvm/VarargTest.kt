import de.infix.testBalloon.framework.core.testSuite
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.BuilderRequired
import io.kotest.matchers.shouldBe

val VarargTest by testSuite {

    test("object vararg is held as a list and passed as an array") {
        val builder = ObjectVararg(1).toBuilder().apply { names.apply { add("a") } }
        builder.build().names.toList() shouldBe listOf("a")
        ObjectVarargBuilder().build().names.toList() shouldBe emptyList()
    }

    test("primitive vararg is held as a list and passed as a primitive array") {
        val built = buildPrimitiveVararg { numbers.apply { addAll(listOf(1, 2, 3)) } }
        built.numbers.toList() shouldBe listOf(1, 2, 3)
    }

    test("nullable elements are preserved") {
        buildNullableVararg { values.apply { add(null); add("x") } }.values.toList() shouldBe listOf(null, "x")
    }

    test("toBuilder copies varargs") {
        val original = PrimitiveVararg(4, 5)
        val builder = original.toBuilder()
        builder.numbers.apply { add(6) }
        builder.build().numbers.toList() shouldBe listOf(4, 5, 6)
        original.numbers.toList() shouldBe listOf(4, 5)
    }

    test("required vararg is passed as a list") {
        val builder = RequiredVarargBuilder(names = listOf("a")).apply { names.apply { add("b") } }
        builder.build().names.toList() shouldBe listOf("a", "b")
        RequiredVararg("x").toBuilder().build().names.toList() shouldBe listOf("x")
    }

    test("vararg after other parameters") {
        val built = buildMixedVararg { id = 7; tags.apply { add("t") } }
        built.id shouldBe 7
        built.tags.toList() shouldBe listOf("t")
    }
}

@Builder
class ObjectVararg(val id: Int, vararg val names: String)

@Builder
class PrimitiveVararg(vararg val numbers: Int)

@Builder
class NullableVararg(vararg val values: String?)

@Builder
class RequiredVararg(@BuilderRequired vararg val names: String)

@Builder
class MixedVararg(val id: Int = 0, vararg val tags: String)
