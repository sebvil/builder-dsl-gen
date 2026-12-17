import de.infix.testBalloon.framework.core.testSuite
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.DefaultInt
import dev.sebvil.builderDslGen.DefaultString
import dev.sebvil.builderDslGen.BuilderRequired
import io.kotest.matchers.shouldBe
import other.OtherPackageLeaf

val ToBuilderTest by testSuite {

    testSuite("primitives") {
        val original = AllPrimitives(
            booleanProperty = true,
            byteProperty = 1,
            shortProperty = 2,
            intProperty = 3,
            longProperty = 4L,
            charProperty = 'c',
            floatProperty = 1.5f,
            doubleProperty = 2.5,
            stringProperty = "s",
            uByteProperty = 5u,
            uShortProperty = 6u,
            uIntProperty = 7u,
            uLongProperty = 8u
        )

        test("round trip") {
            original.toBuilder().build() shouldBe original
        }

        test("can be modified") {
            original.toBuilder().apply {
                intProperty = 10
                stringProperty = "changed"
            }.build() shouldBe original.copy(intProperty = 10, stringProperty = "changed")
        }
    }

    testSuite("nullable primitives") {
        test("null values round trip, even when the property has a default annotation") {
            val original = NullableValues(number = null, text = null)
            original.toBuilder().build() shouldBe original
        }

        test("can be set to and from null") {
            NullableValues(number = 1, text = null).toBuilder().apply {
                number = null
                text = "set"
            }.build() shouldBe NullableValues(number = null, text = "set")
        }
    }

    testSuite("default value annotations") {
        test("do not override the instance's values") {
            val original = WithAnnotationsDefaults(false, 0, 0, 0, 0L, 'z', 0f, 0.0, "", 0u, 0u, 0u, 0u)
            original.toBuilder().build() shouldBe original
        }

        test("do not override a required property's value") {
            val original = DefaultAnnotationForRequiredProperty(requiredInt = 7)
            original.toBuilder().build() shouldBe original
        }
    }

    test("required properties round trip") {
        val original = RequiredFieldClass(intProperty = 3, stringProperty = "s")
        original.toBuilder().apply { stringProperty = "t" }.build() shouldBe original.copy(stringProperty = "t")
    }

    testSuite("collections") {
        test("round trip") {
            val original = OptionalCollections(listOf("a"), setOf(1), mapOf("k" to 2), listOf(3), listOf(4))
            original.toBuilder().build() shouldBe original
        }

        test("modifying the builder does not modify the original") {
            val list = mutableListOf("a")
            val set = mutableSetOf(1)
            val map = mutableMapOf("k" to 2)
            val original = OptionalCollections(list = list, set = set, map = map)
            (val list1 = list, val set1 = set, val map1 = map) = original.toBuilder().apply {
                this.list.apply { add("b") }
                this.set.apply { add(3) }
                this.map.apply { put("j", 4) }
            }.build()
            list1 shouldBe listOf("a", "b")
            set1 shouldBe setOf(1, 3)
            map1 shouldBe mapOf("k" to 2, "j" to 4)
            list shouldBe listOf("a")
            set shouldBe setOf(1)
            map shouldBe mapOf("k" to 2)
        }

        test("declared-mutable ones are copied") {
            val original = MutableCollections(mutableListOf(1), mutableSetOf(2), mutableMapOf(3 to 4))
            val builder = original.toBuilder()
            builder.build() shouldBe original
            builder.apply {
                list.apply { add(5) }
                set.apply { add(6) }
                map.apply { put(7, 8) }
            }
            original shouldBe MutableCollections(mutableListOf(1), mutableSetOf(2), mutableMapOf(3 to 4))
        }

        test("nullable ones round trip null") {
            val original = NullableCollections(null, null)
            original.toBuilder().build() shouldBe original
        }

        test("nullable ones are copied") {
            val list = mutableListOf(1)
            val mutableList = mutableListOf(2)
            val original = NullableCollections(list, mutableList)
            val builder = original.toBuilder()
            builder.build() shouldBe original
            builder.apply {
                this.list!!.apply { add(3) }
                this.mutableList!!.apply { add(4) }
            }
            list shouldBe listOf(1)
            mutableList shouldBe listOf(2)
        }

        test("required ones are copied") {
            val list = mutableListOf("a")
            val original = RequiredCollections(list, setOf("s"), mapOf("k" to 1))
            val builder = original.toBuilder()
            builder.build() shouldBe original
            builder.list.apply { add("b") }
            list shouldBe listOf("a")
        }

        test("required declared-mutable one is copied") {
            val list = mutableListOf("a")
            RequiredMutableCollection(list).toBuilder().list.apply { add("b") }
            list shouldBe listOf("a")
        }

        test("required nullable one") {
            RequiredNullableCollection(null).toBuilder().build() shouldBe RequiredNullableCollection(null)
            RequiredNullableCollection(listOf(1)).toBuilder().build() shouldBe RequiredNullableCollection(listOf(1))
        }

        test("declared MutableIterable is copied") {
            val items = mutableListOf(1)
            val original = MutableIterables(optional = items, required = items)
            val builder = original.toBuilder()
            builder.optional.iterator().apply {
                val _ = next()
                remove()
            }
            builder.required.iterator().apply {
                val _ = next()
                remove()
            }
            items shouldBe listOf(1)
        }

        test("projected element types round trip") {
            val original = ProjectedCollections(listOf(1), mapOf("a" to 2))
            original.toBuilder().build() shouldBe original
        }
    }

    testSuite("nested builders") {
        test("nested collections are copied") {
            val tags = mutableListOf("a")
            val original = HasTagged(Tagged(tags), Tagged(tags))
            original.toBuilder().apply {
                tagged.apply { this.tags.apply { add("b") } }
                maybeTagged!!.apply { this.tags.apply { add("c") } }
            }.build() shouldBe HasTagged(Tagged(listOf("a", "b")), Tagged(listOf("a", "c")))
            tags shouldBe listOf("a")
        }

        test("round trip") {
            val original = Root(OptionalNested(Leaf("deep", 4)))
            original.toBuilder().build() shouldBe original
        }

        test("can be modified without modifying the original") {
            val original = Root(OptionalNested(Leaf("deep", 4)))
            original.toBuilder().apply {
                branch.apply {
                    leaf.apply { count = 5 }
                }
            }.build() shouldBe Root(OptionalNested(Leaf("deep", 5)))
            original shouldBe Root(OptionalNested(Leaf("deep", 4)))
        }

        test("dsl function configures the populated builder") {
            OptionalNested(Leaf("kept", 1)).toBuilder().apply {
                leaf { count = 2 }
            }.build() shouldBe OptionalNested(Leaf("kept", 2))
        }

        test("nullable one round trips null") {
            NullableNested(null).toBuilder().build() shouldBe NullableNested(null)
        }

        test("nullable one is populated") {
            NullableNested(Leaf("kept", 1)).toBuilder().apply {
                leaf!!.apply { count = 2 }
            }.build() shouldBe NullableNested(Leaf("kept", 2))
        }

        test("self-referencing class round trips") {
            val original = LinkedNode(1, LinkedNode(2, LinkedNode(3, null)))
            original.toBuilder().build() shouldBe original
        }

        test("required ones are held as the instance") {
            val leaf = Leaf("given", 5)
            (RequiredNested(leaf).toBuilder().leaf === leaf) shouldBe true
            RequiredNullableNested(null).toBuilder().build() shouldBe RequiredNullableNested(null)
        }

        test("nested class with its own required property round trips") {
            val child = HasRequiredLeaf(RequiredPropertyLeaf(id = 9))
            Grandparent(child).toBuilder().build() shouldBe Grandparent(child)
            NullableParent(child).toBuilder().build() shouldBe NullableParent(child)
            val nullable = NullableUnannotatedLeaf(UnannotatedLeaf(1, listOf("a")))
            nullable.toBuilder().build() shouldBe nullable
        }

        test("class from another package") {
            val original = UsesOtherPackage(OtherPackageLeaf(1), null)
            original.toBuilder().build() shouldBe original
        }
    }

    test("class mixing every kind of property") {
        val original = Mixed(
            id = 1,
            name = null,
            count = 2,
            tags = listOf("a"),
            leaf = Leaf("l", 3),
            maybeLeaf = null,
        )
        original.toBuilder().build() shouldBe original
        original.toBuilder().apply {
            count = 9
            tags.apply { add("b") }
            leaf.apply { name = "m" }
        }.build() shouldBe original.copy(count = 9, tags = listOf("a", "b"), leaf = Leaf("m", 3))
    }
}

@Builder
data class AllPrimitives(
    val booleanProperty: Boolean,
    val byteProperty: Byte,
    val shortProperty: Short,
    val intProperty: Int,
    val longProperty: Long,
    val charProperty: Char,
    val floatProperty: Float,
    val doubleProperty: Double,
    val stringProperty: String,
    val uByteProperty: UByte,
    val uShortProperty: UShort,
    val uIntProperty: UInt,
    val uLongProperty: ULong,
)

@Builder
data class NullableValues(@DefaultInt(42) val number: Int?, @DefaultString("default") val text: String?)

@Builder
data class MutableIterables(val optional: MutableIterable<Int>, @BuilderRequired val required: MutableIterable<Int>)

@Builder
data class ProjectedCollections(val numbers: List<Number>, val byName: Map<String, Number>)

@Builder
data class Tagged(val tags: List<String>)

@Builder
data class HasTagged(val tagged: Tagged, val maybeTagged: Tagged?)

@Builder
data class UsesOtherPackage(val leaf: OtherPackageLeaf, val maybeLeaf: OtherPackageLeaf?)

@Builder
data class Mixed(
    @BuilderRequired val id: Int,
    val name: String?,
    val count: Int,
    val tags: List<String>,
    val leaf: Leaf,
    val maybeLeaf: Leaf?,
)
