package dev.sebvil.builderDslGen

import com.tschuchort.compiletesting.KotlinCompilation.ExitCode
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.kspSourcesDir
import com.tschuchort.compiletesting.kspProcessorOptions
import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi

@OptIn(ExperimentalCompilerApi::class)
val BuilderInterfaceProcessorTest by testSuite {

    fun source(interfaceDefinition: String, argument: String) = SourceFile.kotlin(
        name = "MyClass.kt",
        contents = """
import dev.sebvil.builderDslGen.Builder

$interfaceDefinition

@Builder(implements = $argument::class)
class MyClass(val foo: Int)
        """.trimIndent()
    )

    test("generated builder implements the interface") {
        val compilation = kotlinCompilation().apply {
            sources = listOf(source("interface Marker { fun hello(): String = \"hi\" }", "Marker"))
        }
        compilation.compile().exitCode shouldBe ExitCode.OK
        val generated = compilation.kspSourcesDir.walkTopDown()
            .first { it.isFile && it.name.endsWith("Builder.kt") }.readText()
        generated shouldContain "class MyClassBuilder() : Marker"
    }

    test("generation fails when the type is not an interface") {
        val result = kotlinCompilation().apply {
            sources = listOf(source("open class NotInterface", "NotInterface"))
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "but NotInterface is not an interface."
    }

    test("generation fails when the interface is sealed") {
        val result = kotlinCompilation().apply {
            sources = listOf(source("sealed interface Sealed", "Sealed"))
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "is a sealed interface."
    }

    test("generation fails when the interface is generic") {
        val result = kotlinCompilation().apply {
            sources = listOf(source("interface Generic<T>", "Generic"))
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "has type parameters."
    }

    test("generation fails when the interface has abstract members") {
        val result = kotlinCompilation().apply {
            sources = listOf(source("interface Abstract { fun doIt()\nval x: Int }", "Abstract"))
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "abstract members the generated builder cannot implement"
        result.messages shouldContain "doIt"
        result.messages shouldContain "x"
    }

    fun plain(interfaceDefinition: String, annotation: String) = SourceFile.kotlin(
        name = "MyClass.kt",
        contents = """
import dev.sebvil.builderDslGen.Builder

$interfaceDefinition

interface Other

$annotation
class MyClass(val foo: Int)
        """.trimIndent()
    )

    fun withOption(value: String, source: SourceFile) = kotlinCompilation().apply {
        sources = listOf(source)
        kspProcessorOptions["builderDslGen.defaultInterface"] = value
    }

    test("global default interface is used when the annotation does not specify one") {
        val compilation = withOption("Marker", plain("interface Marker", "@Builder"))
        compilation.compile().exitCode shouldBe ExitCode.OK
        compilation.kspSourcesDir.walkTopDown()
            .first { it.isFile && it.name.endsWith("Builder.kt") }.readText() shouldContain "class MyClassBuilder() : Marker"
    }

    test("annotation value wins over the global default") {
        val compilation = withOption("Marker", plain("interface Marker", "@Builder(implements = Other::class)"))
        compilation.compile().exitCode shouldBe ExitCode.OK
        compilation.kspSourcesDir.walkTopDown()
            .first { it.isFile && it.name.endsWith("Builder.kt") }.readText() shouldContain "class MyClassBuilder() : Other"
    }

    test("global default fails when the interface cannot be found") {
        val result = withOption("does.not.Exist", plain("interface Marker", "@Builder")).compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "interface does.not.Exist could not be found"
    }

    test("global default fails when the type is not an interface") {
        val result = withOption("Plain", plain("open class Plain", "@Builder")).compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "Plain is not an interface"
    }

    val dslMarkerDefinition = """
@DslMarker
annotation class MyDsl

@MyDsl
interface Scope

@Builder(implements = Scope::class)
data class PathItem(val summary: String = "")

@Builder(implements = Scope::class)
data class Api(val paths: Map<String, PathItem>, val name: String = "")

@Builder(implements = Scope::class)
data class Leaf(val value: Int)

@Builder(implements = Scope::class)
data class Root(@dev.sebvil.builderDslGen.BuilderRequired val leaf: Leaf, val label: String = "")
    """.trimIndent()

    fun dslSource(body: String) = listOf(
        SourceFile.kotlin("Defs.kt", "import dev.sebvil.builderDslGen.Builder\n\n$dslMarkerDefinition"),
        SourceFile.kotlin("main.kt", "fun main() {\n$body\n}"),
    )

    test("dsl marker prevents calling the outer builder from a map scope block") {
        val result = kotlinCompilation().apply {
            sources = dslSource("buildApi { paths { name = \"x\" } }")
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
    }

    test("dsl marker prevents calling the outer builder from a map entry block") {
        val result = kotlinCompilation().apply {
            sources = dslSource("buildApi { paths { path(\"/a\") { name = \"x\" } } }")
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
    }

    test("dsl marker prevents calling the outer builder from a nested builder block") {
        val result = kotlinCompilation().apply {
            sources = dslSource("buildRoot { leaf { label = \"x\" } }")
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
    }

    test("blocks still compile when they only use their own receiver") {
        val result = kotlinCompilation().apply {
            sources = dslSource("buildApi { name = \"x\"; paths { path(\"/a\") { summary = \"s\" } } }\nbuildRoot { label = \"x\"; leaf { value = 1 } }")
        }.compile()
        result.exitCode shouldBe ExitCode.OK
    }
}
