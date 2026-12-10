package dev.sebvil.builderDslGen

import com.tschuchort.compiletesting.KotlinCompilation.ExitCode
import com.tschuchort.compiletesting.SourceFile
import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi

@OptIn(ExperimentalCompilerApi::class)
val WrongDefinitionsTest by testSuite {


    test("generation fails when using unsupported property type") {
        val result = kotlinCompilation().apply {
            sources = listOf(UNSUPPORTED_TYPE_DEFINITION)
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "Property foo has unsupported type."
    }

    test("generation fails when class is missing constructor") {
        val result = kotlinCompilation().apply {
            sources = listOf(MISSING_CONSTRUCTOR_DEFINITION)
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "Class MyClass must have a primary constructor."
    }

    test("generation fails when class has a private constructor") {
        val result = kotlinCompilation().apply {
            sources = listOf(PRIVATE_CONSTRUCTOR_DEFINITION)
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "Class MyClass's primary constructor cannot be private."
    }

    test("generation fails when class is private") {
        val result = kotlinCompilation().apply {
            sources = listOf(PRIVATE_CLASS_DEFINITION)
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "Class MyClass cannot be private."
    }
}

private val UNSUPPORTED_TYPE_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.Required

@Builder
data class MyClass(val foo: Foo)

data class Foo(val bar: Int)
    """.trimIndent()
)

private val MISSING_CONSTRUCTOR_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.Required

@Builder
class MyClass
    """.trimIndent()
)


private val PRIVATE_CONSTRUCTOR_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.Required

@Builder
class MyClass private constructor(val foo: Int)
    """.trimIndent()
)

private val PRIVATE_CLASS_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.Required

@Builder
private class MyClass(val foo: Int)
    """.trimIndent()
)