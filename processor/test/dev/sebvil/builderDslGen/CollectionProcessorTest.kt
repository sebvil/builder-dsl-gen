package dev.sebvil.builderDslGen

import com.tschuchort.compiletesting.KotlinCompilation.ExitCode
import com.tschuchort.compiletesting.SourceFile
import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.shouldBe
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi

/**
 * Each case compiles a data class annotated with @Builder plus a `check()` function that exercises the generated
 * builder. `check()` returns "ok" or a description of the first failed expectation; any compile error (for example a
 * wrong generated type) fails the test with the compiler output.
 */
@OptIn(ExperimentalCompilerApi::class)
val CollectionProcessorTest by testSuite {

    fun runCase(dataClass: String, check: String): String {
        val result = kotlinCompilation().apply {
            sources = listOf(
                SourceFile.kotlin(
                    "Case.kt",
                    """
                    import dev.sebvil.builderDslGen.Builder
                    import dev.sebvil.builderDslGen.Required

                    $dataClass

                    fun check(): String {
                        $check
                        return "ok"
                    }
                    """.trimIndent()
                )
            )
        }.compile()
        result.exitCode shouldBe ExitCode.OK
        val method = result.classLoader.loadClass("CaseKt").getMethod("check")
        return method.invoke(null) as String
    }

    fun case(name: String, dataClass: String, check: String) {
        test(name) { runCase(dataClass, check) shouldBe "ok" }
    }

    case(
        "optional immutable List is held as MutableList and copied in build",
        "@Builder data class A(val items: List<String>)",
        """
        val builder = ABuilder()
        val mutable: MutableList<String> = builder.items
        if (A(emptyList()) != builder.build()) return "empty default expected"
        mutable.add("a")
        val first = builder.build()
        mutable.add("b")
        if (first.items != listOf("a")) return "build must copy the list, got ${'$'}{first.items}"
        if (builder.build().items != listOf("a", "b")) return "second build wrong"
        if (buildA { items.add("x") }.items != listOf("x")) return "dsl wrong"
        """
    )

    case(
        "optional immutable Set is held as MutableSet",
        "@Builder data class A(val items: Set<Int>)",
        """
        val builder = ABuilder()
        val mutable: MutableSet<Int> = builder.items
        mutable.add(1)
        val built = builder.build()
        mutable.add(2)
        if (built.items != setOf(1)) return "build must copy the set"
        """
    )

    case(
        "optional immutable Map is held as MutableMap",
        "@Builder data class A(val items: Map<String, Int>)",
        """
        val builder = ABuilder()
        val mutable: MutableMap<String, Int> = builder.items
        mutable["a"] = 1
        val built = builder.build()
        mutable["b"] = 2
        if (built.items != mapOf("a" to 1)) return "build must copy the map"
        """
    )

    case(
        "optional Collection and Iterable are held as mutable collections",
        "@Builder data class A(val c: Collection<Int>, val i: Iterable<Int>)",
        """
        val builder = ABuilder()
        val c: MutableCollection<Int> = builder.c
        val i: MutableList<Int> = builder.i
        c.add(1)
        i.add(2)
        val built = builder.build()
        c.add(3)
        i.add(4)
        if (built.c.toList() != listOf(1) || built.i.toList() != listOf(2)) return "build must copy"
        """
    )

    case(
        "optional declared-mutable collections are passed through without copying",
        "@Builder data class A(val l: MutableList<Int>, val s: MutableSet<Int>, val m: MutableMap<Int, Int>)",
        """
        val builder = ABuilder()
        builder.l.add(1)
        builder.s.add(2)
        builder.m[3] = 4
        val built = builder.build()
        if (built.l !== builder.l || built.s !== builder.s || built.m !== builder.m) return "must pass same instance"
        if (built.l != listOf(1) || built.s != setOf(2) || built.m != mapOf(3 to 4)) return "contents wrong"
        """
    )

    case(
        "optional nullable collections default to null and are copied when set",
        "@Builder data class A(val l: List<Int>?, val ml: MutableList<Int>?)",
        """
        val builder = ABuilder()
        if (builder.l != null || builder.ml != null) return "defaults must be null"
        if (builder.build() != A(null, null)) return "build must pass null"
        val mutable: MutableList<Int>? = builder.l
        val source = mutableListOf(1)
        builder.l = source
        val built = builder.build()
        source.add(2)
        if (built.l != listOf(1)) return "build must copy"
        builder.l = null
        if (builder.build().l != null) return "null must stay null"
        """
    )

    case(
        "required immutable collections are accepted immutable and held mutable in a read-only property",
        "@Builder data class A(@Required val l: List<String>, @Required val s: Set<String>, @Required val m: Map<String, Int>)",
        """
        val source = listOf("a")
        val builder = ABuilder(l = source, s = setOf("s"), m = mapOf("k" to 1))
        val held: MutableList<String> = builder.l
        held.add("b")
        val built = builder.build()
        if (built.l != listOf("a", "b") || built.s != setOf("s") || built.m != mapOf("k" to 1)) return "wrong contents"
        if (source != listOf("a")) return "must not mutate the caller's list"
        if (buildA(l = listOf("x"), s = emptySet(), m = emptyMap()) { l.add("y") }.l != listOf("x", "y")) return "dsl wrong"
        """
    )

    case(
        "required declared-mutable collection is accepted mutable and shared",
        "@Builder data class A(@Required val l: MutableList<String>)",
        """
        val source = mutableListOf("a")
        val builder = ABuilder(l = source)
        if (builder.l !== source) return "must hold the same instance"
        if (builder.build().l !== source) return "build must pass the same instance"
        """
    )

    case(
        "required nullable collection",
        "@Builder data class A(@Required val l: List<Int>?)",
        """
        if (ABuilder(l = null).build().l != null) return "null expected"
        val builder = ABuilder(l = listOf(1))
        builder.l!!.add(2)
        if (builder.build().l != listOf(1, 2)) return "wrong contents"
        """
    )

    case(
        "nested collections and element nullability are preserved",
        "@Builder data class A(val l: List<List<Int?>?>, val m: Map<String, Set<Int>>)",
        """
        val builder = ABuilder()
        val l: MutableList<List<Int?>?> = builder.l
        val m: MutableMap<String, Set<Int>> = builder.m
        l.add(listOf(null)); l.add(null); m["a"] = setOf(1)
        if (builder.build() != A(listOf(listOf(null), null), mapOf("a" to setOf(1)))) return "wrong contents"
        """
    )

    test("java.util and custom collections get no special treatment") {
        val result = kotlinCompilation().apply {
            sources = listOf(
                SourceFile.kotlin(
                    "Case.kt",
                    """
                    import dev.sebvil.builderDslGen.Builder

                    class MyList<T>
                    @Builder
                    data class A(
                        val javaList: java.util.ArrayList<String> = java.util.ArrayList(),
                        val custom: MyList<Int> = MyList(),
                        val items: List<Int>,
                    )
                    """.trimIndent()
                )
            )
        }.compile()
        result.exitCode shouldBe ExitCode.OK
        val fields = result.classLoader.loadClass("ABuilder").declaredFields.map { it.name }
        fields shouldBe listOf("items")
    }
}
