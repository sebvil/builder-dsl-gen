import de.infix.testBalloon.framework.core.testSuite
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.Required
import io.kotest.matchers.shouldBe

val CollectionsTest by testSuite {

    testSuite("optional immutable collections") {
        test("List is held as MutableList and copied in build") {
            lateinit var held: MutableList<String>
            val builder = OptionalCollectionsBuilder().apply {
                held = list
                list.apply { add("a") }
            }
            val first = builder.build()
            builder.list.apply { add("b") }
            first.list shouldBe listOf("a")
            builder.build().list shouldBe listOf("a", "b")
            (held === builder.list) shouldBe true
        }

        test("Set is held as MutableSet and copied in build") {
            val builder = OptionalCollectionsBuilder().apply {
                val held: MutableSet<Int> = set
                held.apply { add(1) }
            }
            val built = builder.build()
            builder.set.apply { add(2) }
            built.set shouldBe setOf(1)
        }

        test("Map is held as MutableMap and copied in build") {
            val builder = OptionalCollectionsBuilder().apply {
                val held: MutableMap<String, Int> = map
                held.apply { put("a", 1) }
            }
            val built = builder.build()
            builder.map.apply { put("b", 2) }
            built.map shouldBe mapOf("a" to 1)
        }

        test("Collection and Iterable are held as mutable collections and copied in build") {
            val builder = OptionalCollectionsBuilder().apply {
                val heldCollection: MutableCollection<Int> = collection
                val heldIterable: MutableList<Int> = iterable
                heldCollection.apply { add(1) }
                heldIterable.apply { add(2) }
            }
            val built = builder.build()
            builder.collection.apply { add(3) }
            builder.iterable.apply { add(4) }
            built.collection.toList() shouldBe listOf(1)
            built.iterable.toList() shouldBe listOf(2)
        }

        test("defaults are empty") {
            OptionalCollectionsBuilder().build() shouldBe OptionalCollections()
        }

        test("dsl") {
            buildOptionalCollections { list.apply { add("x") } }.list shouldBe listOf("x")
        }

        test("nested types and element nullability are preserved") {
            val builder = NestedCollectionsBuilder().apply {
                val held: MutableList<List<Int?>?> = list
                held.apply {
                    add(listOf(null))
                    add(null)
                }
                map.apply { put("a", setOf(1)) }
            }
            builder.build() shouldBe NestedCollections(listOf(listOf(null), null), mapOf("a" to setOf(1)))
        }
    }

    testSuite("optional declared-mutable collections") {
        test("are passed through without copying") {
            val builder = MutableCollectionsBuilder().apply {
                list.apply { add(1) }
                set.apply { add(2) }
                map.apply { put(3, 4) }
            }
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
            val source = mutableListOf(1)
            val builder = NullableCollectionsBuilder().apply { list = source }
            val built = builder.build()
            source.apply { add(2) }
            built.list shouldBe listOf(1)
            builder.apply { list = null }
            builder.build().list shouldBe null
        }
    }

    testSuite("required collections") {
        test("immutable ones are accepted immutable and held mutable without mutating the input") {
            val source = listOf("a")
            val builder = RequiredCollectionsBuilder(list = source, set = setOf("s"), map = mapOf("k" to 1)).apply {
                val held: MutableList<String> = list
                held.apply { add("b") }
            }
            builder.build() shouldBe RequiredCollections(listOf("a", "b"), setOf("s"), mapOf("k" to 1))
            source shouldBe listOf("a")
        }

        test("dsl") {
            buildRequiredCollections(list = listOf("x"), set = emptySet(), map = emptyMap()) {
                list.apply { add("y") }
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
            val builder = RequiredNullableCollectionBuilder(list = listOf(1)).apply {
                list!!.apply { add(2) }
            }
            builder.build().list shouldBe listOf(1, 2)
        }
    }

    test("java.util and custom collections are not given special treatment") {
        val builder = NonStdlibCollectionsBuilder().apply { items.apply { add(1) } }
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
