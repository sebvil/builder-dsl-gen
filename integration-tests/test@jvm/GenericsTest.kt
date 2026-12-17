import de.infix.testBalloon.framework.core.testSuite
import dev.sebvil.builderDslGen.Builder
import io.kotest.matchers.shouldBe

val GenericsTest by testSuite {

    testSuite("Builder produces right data class when all properties are set") {
        test("for a class with a single generic value") {
            SingleValueGenericBuilder(foo = 1).build() shouldBe SingleValueGeneric(foo = 1)
        }

        test("for a class with a multiple generic value") {
            MultipleValueGenericBuilder(foo = 1, bar = "hello").build() shouldBe MultipleValueGeneric(
                foo = 1,
                bar = "hello"
            )
        }
    }

    testSuite("DSL produces right data class when all properties are set") {
        test("for a class with a single generic value") {
            buildSingleValueGeneric(foo = 1) {} shouldBe SingleValueGeneric(foo = 1)
        }

        test("for a class with a multiple generic value") {
            buildMultipleValueGeneric(foo = 1, bar = "hello") {} shouldBe MultipleValueGeneric(
                foo = 1,
                bar = "hello"
            )
        }
    }

    testSuite("Generic nested classes") {
        test("optional generic class is built by a nested builder") {
            Box<Int>(items = emptyList()) shouldBe BoxBuilder<Int>().build()
            buildBoxHolder { box { items.add(1) } } shouldBe BoxHolder(Box(listOf(1)))
        }

        test("nullable generic class defaults to null and can be configured") {
            NullableBoxHolderBuilder<String>().build() shouldBe NullableBoxHolder(null)
            buildNullableBoxHolder { box { items.add("a") } } shouldBe
                    NullableBoxHolder(Box(listOf("a")))
        }

        test("toBuilder keeps nested generic values") {
            val builder = BoxHolder(Box(listOf(1, 2))).toBuilder()
            builder.box { items.add(3) }
            builder.build() shouldBe BoxHolder(Box(listOf(1, 2, 3)))
        }

        test("generic class with a star projection is passed to the builder") {
            val box: Box<*> = Box(listOf(1))
            StarBoxHolderBuilder(box = box).build() shouldBe StarBoxHolder(box)
            buildStarGeneric(foo = SingleValueGeneric("x")) {} shouldBe StarGeneric(SingleValueGeneric("x"))
        }

        test("nested generic with required values") {
            buildNestedGeneric<Int> { foo = SingleValueGeneric(1) } shouldBe NestedGeneric(SingleValueGeneric(1))
        }
    }

    testSuite("Nullable and bounded type parameters") {
        test("nullable type parameter defaults to null") {
            NullableGenericBuilder<String>().build() shouldBe NullableGeneric<String>(null)
            buildNullableGeneric { foo = "a" } shouldBe NullableGeneric("a")
        }

        test("bounded type parameter") {
            buildBoundedGeneric(foo = 3) {} shouldBe BoundedGeneric(3)
        }
    }

    testSuite("Declaration-site variance") {
        test("out type parameter") {
            val built: OutVariance<Any> = buildOutVariance(foo = "a") { items.add("b") }
            built shouldBe OutVariance("a", listOf("b"))
            OutVariance("a", listOf("b")).toBuilder().build() shouldBe OutVariance("a", listOf("b"))
        }

        test("in type parameter") {
            val handler = object : Handler<CharSequence> {
                override fun handle(value: CharSequence) = value.toString()
            }
            val built: InVariance<String> = InVariance(handler).toBuilder().build().let {
                @Suppress("UNCHECKED_CAST")
                it as InVariance<String>
            }
            built.handler.handle("x") shouldBe "x"
            buildInVariance(handler = handler) {}.handler shouldBe handler
        }

        test("nested class with an out type parameter") {
            buildOutBoxHolder { box { items.add("a") } } shouldBe OutBoxHolder(OutBox(listOf("a")))
            OutBoxHolder(OutBox(listOf("a"))).toBuilder().build() shouldBe OutBoxHolder(OutBox(listOf("a")))
        }
    }

    testSuite("Use-site variance") {
        test("out projected collection") {
            buildUseSiteOut { items.add("a") }.items shouldBe listOf("a")
            UseSiteOut(mutableListOf("a")).toBuilder().build().items shouldBe listOf("a")
        }

        test("in projected collection") {
            buildUseSiteIn { items.add("a") }.items shouldBe listOf("a")
            UseSiteIn<String>(mutableListOf<Any>("a")).toBuilder().build().items shouldBe listOf("a")
        }

        test("out projected nested class is passed to the builder") {
            val box = Box(listOf("a"))
            buildUseSiteProjectedNested(box = box) {} shouldBe UseSiteProjectedNested(box)
        }

        test("in projected nested class is passed to the builder") {
            buildUseSiteInNested(box = Box<Any>(listOf("a"))) {} shouldBe UseSiteInNested(Box<Any>(listOf("a")))
        }
    }
}

@Builder
data class SingleValueGeneric<T>(val foo: T)

@Builder
data class MultipleValueGeneric<T, U>(val foo: T, val bar: U)

@Builder
data class NestedGeneric<T>(val foo: SingleValueGeneric<T>)

@Builder
data class StarGeneric(val foo: SingleValueGeneric<*>)

// Generic classes whose builder is optional, so a parent builder can hold it.
@Builder
data class Box<T>(val items: List<T>)

@Builder
data class BoxHolder<T>(val box: Box<T>)

@Builder
data class NullableBoxHolder<T>(val box: Box<T>?)

@Builder
data class StarBoxHolder(val box: Box<*>)

@Builder
data class NullableGeneric<T>(val foo: T?)

@Builder
data class BoundedGeneric<T : Comparable<T>>(val foo: T)

// Declaration-site variance.
@Builder
data class OutVariance<out T>(val foo: T, val items: List<T>)

interface Handler<in T> {
    fun handle(value: T): String
}

@Builder
data class InVariance<in T>(val handler: Handler<T>)

@Builder
data class OutBox<out T>(val items: List<T>)

@Builder
data class OutBoxHolder<out T>(val box: OutBox<T>)

// Use-site variance.
@Builder
data class UseSiteOut<T>(val items: MutableList<out T>)

@Builder
data class UseSiteIn<T>(val items: MutableList<in T>)

@Builder
data class UseSiteProjectedNested(val box: Box<out CharSequence>)

@Builder
data class UseSiteInNested(val box: Box<in String>)
