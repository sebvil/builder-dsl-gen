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
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi

@OptIn(ExperimentalCompilerApi::class)
val RequiredAnnotationProcessorTest by testSuite {

    listOf(
        "builder" to MAIN_DEF_BUILDER,
        "dsl" to MAIN_DEF_DSL
    ).forEach { [builderType, source] ->
        test("@Required properties are immutable when using $builderType") {
            val result = KotlinCompilation().apply {
                sources = listOf(DATA_CLASS_DEFINITION, source)
                useKsp2()
                symbolProcessorProviders = mutableListOf(BuilderDslProcessorProvider())
                inheritClassPath = true
                messageOutputStream = System.out // see diagnostics in real time
            }.compile()
            result.exitCode shouldBe ExitCode.COMPILATION_ERROR
            result.diagnosticMessages shouldBe listOf(
                DiagnosticMessage(
                    severity = DiagnosticSeverity.ERROR,
                    message = "'val' cannot be reassigned."
                )
            )
        }
    }
}

private val DATA_CLASS_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.Required

@Builder
data class MyClass(@Required val foo: Int)
    """.trimIndent()
)

private val MAIN_DEF_BUILDER = SourceFile.kotlin(
    name = "main.kt",
    contents = """
fun main() {
    val foo = MyClassBuilder(foo = 0).apply {
        // foo should be immutable, so this should cause a compilation error
        foo = 2
    }
    println(foo)
}
    """.trimIndent()
)

private val MAIN_DEF_DSL = SourceFile.kotlin(
    name = "main.kt",
    contents = """
fun main() {
    val foo = buildMyClass(foo = 0) {
        // foo should be immutable, so this should cause a compilation error
        foo = 2
    }
    println(foo)
}
    """.trimIndent()
)