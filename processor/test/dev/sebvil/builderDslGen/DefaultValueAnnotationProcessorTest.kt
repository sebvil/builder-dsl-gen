package dev.sebvil.builderDslGen

import com.tschuchort.compiletesting.KotlinCompilation.ExitCode
import com.tschuchort.compiletesting.SourceFile
import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.shouldBe
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi

@OptIn(ExperimentalCompilerApi::class)
val DefaultValueAnnotationProcessorTest by testSuite {

    test("processor errors when the wrong default-value annotation is used") {
        val result = kotlinCompilation().apply {
            sources = listOf(WRONG_ANNOTATION_DATA_CLASS)
        }.compile()

        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContainMessage
                "Property foo only supports the DefaultInt annotation."
    }

    test("processor errors when a default-value annotation is used on an unsupported type") {
        val result = kotlinCompilation().apply {
            sources = listOf(UNSUPPORTED_TYPE_DATA_CLASS)
        }.compile()

        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContainMessage
                "does not support default value annotations."
    }

    test("processor errors when more than one default-value annotation is used") {
        val result = kotlinCompilation().apply {
            sources = listOf(MULTIPLE_ANNOTATIONS_DATA_CLASS)
        }.compile()

        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContainMessage
                "Property foo has more than one default value annotation."
    }

    test("processor errors when DefaultEnum names an unknown entry") {
        val result = kotlinCompilation().apply {
            sources = listOf(enumDataClass("""@DefaultEnum("PURPLE") val foo: Color"""))
        }.compile()

        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContainMessage
                "Property foo has default \"PURPLE\", which is not an entry of Color. Entries: RED, GREEN."
    }

    test("processor errors when another default-value annotation is used on an enum") {
        val result = kotlinCompilation().apply {
            sources = listOf(enumDataClass("""@DefaultString("RED") val foo: Color"""))
        }.compile()

        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContainMessage
                "Property foo only supports the DefaultEnum annotation."
    }

    test("processor errors when DefaultEnum is used on a primitive") {
        val result = kotlinCompilation().apply {
            sources = listOf(enumDataClass("""@DefaultEnum("RED") val foo: Int"""))
        }.compile()

        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContainMessage
                "Property foo only supports the DefaultInt annotation."
    }

    test("processor errors when DefaultEnum is used on a collection of enums") {
        val result = kotlinCompilation().apply {
            sources = listOf(enumDataClass("""@DefaultEnum("RED") val foo: List<Color>"""))
        }.compile()

        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContainMessage
                "does not support default value annotations."
    }
}

private infix fun String.shouldContainMessage(expected: String) {
    (this contains expected) shouldBe true
}

private infix fun String.contains(other: String): Boolean = this.contains(other, ignoreCase = false)

private val WRONG_ANNOTATION_DATA_CLASS = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.DefaultString

@Builder
data class MyClass(@DefaultString("hello") val foo: Int)
    """.trimIndent()
)

private val UNSUPPORTED_TYPE_DATA_CLASS = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.DefaultInt

@Builder
data class MyClass(@DefaultInt(1) val foo: List<Int>)
    """.trimIndent()
)

private val MULTIPLE_ANNOTATIONS_DATA_CLASS = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.DefaultInt
import dev.sebvil.builderDslGen.DefaultLong

@Builder
data class MyClass(@DefaultInt(1) @DefaultLong(2L) val foo: Int)
    """.trimIndent()
)

private fun enumDataClass(parameter: String) = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.DefaultEnum
import dev.sebvil.builderDslGen.DefaultString

enum class Color { RED, GREEN }

@Builder
data class MyClass($parameter)
    """.trimIndent()
)
