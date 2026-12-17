import de.infix.testBalloon.framework.core.testSuite
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.DefaultInt
import dev.sebvil.builderDslGen.DefaultString
import dev.sebvil.builderDslGen.BuilderRequired
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe

val NestedBuildersTest by testSuite {

    testSuite("optional nested class") {
        test("defaults to a builder that produces the nested defaults") {
            OptionalNestedBuilder().build() shouldBe OptionalNested(Leaf(name = "leaf", count = 0))
        }

        test("nested builder can be modified directly") {
            OptionalNestedBuilder().apply {
                leaf.apply { count = 3 }
            }.build() shouldBe OptionalNested(Leaf(name = "leaf", count = 3))
        }

        test("dsl function configures the nested class") {
            buildOptionalNested {
                leaf { name = "dsl" }
            } shouldBe OptionalNested(Leaf(name = "dsl", count = 0))
        }

        test("repeated dsl calls configure the same builder") {
            buildOptionalNested {
                leaf { name = "dsl" }
                leaf { count = 2 }
            } shouldBe OptionalNested(Leaf(name = "dsl", count = 2))
        }
    }

    testSuite("nullable nested class") {
        test("defaults to null") {
            val builder = NullableNestedBuilder()
            builder.leaf shouldBe null
            builder.build() shouldBe NullableNested(null)
        }

        test("dsl function creates the builder") {
            buildNullableNested { leaf { } } shouldBe NullableNested(Leaf(name = "leaf", count = 0))
        }

        test("repeated dsl calls configure the same builder") {
            buildNullableNested {
                leaf { name = "dsl" }
                leaf { count = 2 }
            } shouldBe NullableNested(Leaf(name = "dsl", count = 2))
        }

        test("can refer to its own class") {
            buildLinkedNode {
                next {
                    value = 2
                    next { value = 3 }
                }
            } shouldBe LinkedNode(0, LinkedNode(2, LinkedNode(3, null)))
        }
    }

    testSuite("required nested class") {
        test("is not a builder constructor or dsl parameter") {
            RequiredNestedBuilder().apply { leaf { name = "x" } }.build() shouldBe RequiredNested(Leaf("x", 0))
            buildRequiredNested { leaf { count = 2 } } shouldBe RequiredNested(Leaf("leaf", 2))
        }

        test("can be assigned") {
            val leaf = Leaf("given", 5)
            val builder = RequiredNestedBuilder().apply { this.leaf = leaf }
            val held: Leaf = builder.leaf
            (held === leaf) shouldBe true
            builder.build() shouldBe RequiredNested(leaf)
            buildRequiredNested { this.leaf = leaf } shouldBe RequiredNested(leaf)
        }

        test("an empty block counts as provided") {
            buildRequiredNested { leaf { } } shouldBe RequiredNested(Leaf("leaf", 0))
        }

        test("repeated blocks configure the same builder") {
            buildRequiredNested {
                leaf { name = "dsl" }
                leaf { count = 2 }
            } shouldBe RequiredNested(Leaf("dsl", 2))
        }

        test("a block replaces an assigned value and the other way around") {
            buildRequiredNested {
                leaf = Leaf("assigned", 1)
                leaf { count = 3 }
            } shouldBe RequiredNested(Leaf("leaf", 3))
            buildRequiredNested {
                leaf { count = 3 }
                leaf = Leaf("assigned", 1)
            } shouldBe RequiredNested(Leaf("assigned", 1))
        }

        test("fails naming the property when never provided") {
            shouldThrow<IllegalStateException> { buildRequiredNested { } }
                .message shouldBe "RequiredNested.leaf: required block was never provided"
            shouldThrow<IllegalStateException> { RequiredNestedBuilder().build() }
                .message shouldBe "RequiredNested.leaf: required block was never provided"
        }
    }

    testSuite("nested class with its own required property") {
        val leaf = RequiredPropertyLeaf(id = 9)

        test("is provided with a block without being annotated") {
            buildHasRequiredLeaf { leaf { id = 9 } } shouldBe HasRequiredLeaf(leaf)
        }

        test("can be assigned") {
            val builder = HasRequiredLeafBuilder().apply { this.leaf = leaf }
            val held: RequiredPropertyLeaf = builder.leaf
            held shouldBe leaf
            builder.build() shouldBe HasRequiredLeaf(leaf)
            buildHasRequiredLeaf { this.leaf = leaf } shouldBe HasRequiredLeaf(leaf)
        }

        test("required properties with a default are provided by it") {
            buildHasRequiredLeaf { leaf { } } shouldBe HasRequiredLeaf(RequiredPropertyLeaf(id = 0))
        }

        test("fails naming the property when never provided") {
            shouldThrow<IllegalStateException> { buildHasRequiredLeaf { } }
                .message shouldBe "HasRequiredLeaf.leaf: required block was never provided"
        }

        test("fails naming the full path of a missing required property in the block") {
            shouldThrow<IllegalStateException> { buildHasUnannotatedLeaf { leaf { name = "a" } } }
                .message shouldBe "HasUnannotatedLeaf.leaf.id is required"
            shouldThrow<IllegalStateException> { buildHasUnannotatedLeaf { leaf { id = 1 } } }
                .message shouldBe "HasUnannotatedLeaf.leaf.name is required"
            buildHasUnannotatedLeaf { leaf { id = 1; name = "a" } } shouldBe
                    HasUnannotatedLeaf(UnannotatedLeaf(1, "a"))
        }

        test("failure paths include every level") {
            shouldThrow<IllegalStateException> { buildGrandparent { child { } } }
                .message shouldBe "Grandparent.child.leaf: required block was never provided"
            shouldThrow<IllegalStateException> { buildGrandparent { } }
                .message shouldBe "Grandparent.child: required block was never provided"
            buildGrandparent { child { leaf { id = 4 } } } shouldBe Grandparent(HasRequiredLeaf(RequiredPropertyLeaf(4)))
        }

        test("applies transitively") {
            val child = HasRequiredLeaf(leaf)
            buildGrandparent { this.child = child } shouldBe Grandparent(child)
        }

        test("stays optional when nullable in the parent") {
            buildNullableRequiredLeaf { } shouldBe NullableRequiredLeaf(null)
            buildNullableRequiredLeaf { leaf { } } shouldBe NullableRequiredLeaf(RequiredPropertyLeaf(id = 0))
        }

        test("dsl function takes required properties that have no default annotation") {
            buildNullableUnannotatedLeaf {
                leaf(id = 9, name = "a") { }
            } shouldBe NullableUnannotatedLeaf(UnannotatedLeaf(9, "a"))
        }

        test("a nullable parent's dsl function no longer takes the required nested class") {
            buildNullableParent {
                child { leaf { id = 1 } }
            } shouldBe NullableParent(HasRequiredLeaf(RequiredPropertyLeaf(1)))
            shouldThrow<IllegalStateException> { buildNullableParent { child { } } }
                .message shouldBe "HasRequiredLeaf.leaf: required block was never provided"
        }
    }

    testSuite("required nullable nested class") {
        test("accepts null") {
            RequiredNullableNestedBuilder(leaf = null).build() shouldBe RequiredNullableNested(null)
        }

        test("constructor and dsl take the class itself") {
            val expected = RequiredNullableNested(Leaf("given", 5))
            RequiredNullableNestedBuilder(leaf = Leaf("given", 5)).build() shouldBe expected
            buildRequiredNullableNested(leaf = Leaf("given", 5)) { } shouldBe expected
        }
    }

    testSuite("deeply nested classes") {
        test("default all the way down") {
            RootBuilder().build() shouldBe Root(OptionalNested(Leaf("leaf", 0)))
        }

        test("can be configured with nested dsl functions") {
            buildRoot {
                branch {
                    leaf { count = 7 }
                }
            } shouldBe Root(OptionalNested(Leaf("leaf", 7)))
        }
    }

    testSuite("collections of builder classes") {
        test("hold built instances") {
            buildLeaves {
                leaves.apply {
                    add(buildLeaf { count = 1 })
                    add(buildLeaf { count = 2 })
                }
            } shouldBe Leaves(listOf(Leaf("leaf", 1), Leaf("leaf", 2)))
        }
    }
}

@Builder
data class Leaf(
    @DefaultString("leaf") val name: String,
    val count: Int,
)

@Builder
data class OptionalNested(val leaf: Leaf)

@Builder
data class NullableNested(val leaf: Leaf?)

@Builder
data class RequiredNested(@BuilderRequired val leaf: Leaf)

@Builder
data class RequiredNullableNested(@BuilderRequired val leaf: Leaf?)

@Builder
data class RequiredPropertyLeaf(@BuilderRequired @DefaultInt(0) val id: Int)

@Builder
data class HasRequiredLeaf(val leaf: RequiredPropertyLeaf)

@Builder
data class Grandparent(val child: HasRequiredLeaf)

@Builder
data class NullableRequiredLeaf(val leaf: RequiredPropertyLeaf?)

@Builder
data class NullableParent(val child: HasRequiredLeaf?)

@Builder
data class UnannotatedLeaf(@BuilderRequired val id: Int, @BuilderRequired val name: String)

@Builder
data class NullableUnannotatedLeaf(val leaf: UnannotatedLeaf?)

@Builder
data class HasUnannotatedLeaf(val leaf: UnannotatedLeaf)

@Builder
data class Root(val branch: OptionalNested)

@Builder
data class LinkedNode(val value: Int, val next: LinkedNode?)

@Builder
data class Leaves(val leaves: List<Leaf>)
