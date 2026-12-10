package dev.sebvil.builderDslGen

import com.tschuchort.compiletesting.DiagnosticMessage
import com.tschuchort.compiletesting.DiagnosticSeverity
import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.KotlinCompilation.ExitCode
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.symbolProcessorProviders
import com.tschuchort.compiletesting.useKsp2
import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi

@OptIn(ExperimentalCompilerApi::class)
val UnsupportedTypeTes by testSuite {


    test("generation fails when using unsupported property type") {
        val result = kotlinCompilation().apply {
            sources = listOf(DATA_CLASS_DEFINITION)
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "Property foo has unsupported type."
    }
}

private val DATA_CLASS_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.Required

@Builder
data class MyClass(val foo: Foo)

data class Foo(val bar: Int)
    """.trimIndent()
)
