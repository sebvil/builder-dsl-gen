import de.infix.testBalloon.framework.core.testSuite
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.Required
import io.kotest.matchers.shouldBe

val CollectionsTest by testSuite {

    testSuite("optional immutable collections") {
        test("List is held as MutableList and copied in build") {
            val builder = OptionalCollectionsBuilder()
            val held: MutableList<String> = builder.list
            held.add("a")
            val first = builder.build()
            held.add("b")
            first.list shouldBe listOf("a")
            builder.build().list shouldBe listOf("a", "b")
        }

        test("Set is held as MutableSet and copied in build") {
            val builder = OptionalCollectionsBuilder()
            val held: MutableSet<Int> = builder.set
            held.add(1)
            val built = builder.build()
            held.add(2)
            built.set shouldBe setOf(1)
        }

        test("Map is held as MutableMap and copied in build") {
            val builder = OptionalCollectionsBuilder()
            val held: MutableMap<String, Int> = builder.map
            held["a"] = 1
            val built = builder.build()
            held["b"] = 2
            built.map shouldBe mapOf("a" to 1)
        }

        test("Collection and Iterable are held as mutable collections and copied in build") {
            val builder = OptionalCollectionsBuilder()
            val collection: MutableCollection<Int> = builder.collection
            val iterable: MutableList<Int> = builder.iterable
            collection.add(1)
            iterable.add(2)
            val built = builder.build()
            collection.add(3)
            iterable.add(4)
            built.collection.toList() shouldBe listOf(1)
            built.iterable.toList() shouldBe listOf(2)
        }

        test("defaults are empty") {
            OptionalCollectionsBuilder().build() shouldBe OptionalCollections()
        }

        test("dsl") {
            buildOptionalCollections { list.add("x") }.list shouldBe listOf("x")
        }

        test("nested types and element nullability are preserved") {
            val builder = NestedCollectionsBuilder()
            val held: MutableList<List<Int?>?> = builder.list
            held.add(listOf(null))
            held.add(null)
            builder.map["a"] = setOf(1)
            builder.build() shouldBe NestedCollections(listOf(listOf(null), null), mapOf("a" to setOf(1)))
        }
    }

    testSuite("optional declared-mutable collections") {
        test("are passed through without copying") {
            val builder = MutableCollectionsBuilder()
            builder.list.add(1)
            builder.set.add(2)
            builder.map[3] = 4
            val built = builder.build()
            (built.list === builder.list) shouldBe true
            (built.set === builder.set) shouldBe true
            (built.map === builder.map) shouldBe true
            built.list shouldBe listOf(1)
            built.set shouldBe setOf(2)
            built.map shouldBe mapOf(3 to 4)
        }
    }

    testSuite("nullable collections") {
        test("default to null") {
            val builder = NullableCollectionsBuilder()
            builder.list shouldBe null
            builder.mutableList shouldBe null
            builder.build() shouldBe NullableCollections(null, null)
        }

        test("are copied when set and null stays null") {
            val builder = NullableCollectionsBuilder()
            val source = mutableListOf(1)
            builder.list = source
            val built = builder.build()
            source.add(2)
            built.list shouldBe listOf(1)
            builder.list = null
            builder.build().list shouldBe null
        }
    }

    testSuite("required collections") {
        test("immutable ones are accepted immutable and held mutable without mutating the input") {
            val source = listOf("a")
            val builder = RequiredCollectionsBuilder(list = source, set = setOf("s"), map = mapOf("k" to 1))
            val held: MutableList<String> = builder.list
            held.add("b")
            builder.build() shouldBe RequiredCollections(listOf("a", "b"), setOf("s"), mapOf("k" to 1))
            source shouldBe listOf("a")
        }

        test("dsl") {
            buildRequiredCollections(list = listOf("x"), set = emptySet(), map = emptyMap()) {
                list.add("y")
            }.list shouldBe listOf("x", "y")
        }

        test("declared-mutable one is accepted mutable and shared") {
            val source = mutableListOf("a")
            val builder = RequiredMutableCollectionBuilder(list = source)
            (builder.list === source) shouldBe true
            (builder.build().list === source) shouldBe true
        }

        test("nullable one") {
            RequiredNullableCollectionBuilder(list = null).build().list shouldBe null
            val builder = RequiredNullableCollectionBuilder(list = listOf(1))
            builder.list!!.add(2)
            builder.build().list shouldBe listOf(1, 2)
        }
    }

    test("java.util and custom collections are not given special treatment") {
        val builder = NonStdlibCollectionsBuilder()
        builder.items.add(1)
        val built = builder.build()
        built.items shouldBe listOf(1)
        built.javaList shouldBe java.util.ArrayList<String>()
    }
}

@Builder
data class OptionalCollections(
    val list: List<String> = emptyList(),
    val set: Set<Int> = emptySet(),
    val map: Map<String, Int> = emptyMap(),
    val collection: Collection<Int> = emptyList(),
    val iterable: Iterable<Int> = emptyList(),
)

@Builder
data class NestedCollections(val list: List<List<Int?>?>, val map: Map<String, Set<Int>>)

@Builder
data class MutableCollections(
    val list: MutableList<Int>,
    val set: MutableSet<Int>,
    val map: MutableMap<Int, Int>,
)

@Builder
data class NullableCollections(val list: List<Int>?, val mutableList: MutableList<Int>?)

@Builder
data class RequiredCollections(
    @Required val list: List<String>,
    @Required val set: Set<String>,
    @Required val map: Map<String, Int>,
)

@Builder
data class RequiredMutableCollection(@Required val list: MutableList<String>)

@Builder
data class RequiredNullableCollection(@Required val list: List<Int>?)

class CustomList<T>

// Unsupported property types are skipped by the generator, so they need defaults.
@Builder
data class NonStdlibCollections(
    val javaList: java.util.ArrayList<String> = java.util.ArrayList(),
    val custom: CustomList<Int> = CustomList(),
    val items: List<Int>,
)
