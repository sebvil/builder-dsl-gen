package dev.sebvil.builderDslGen

import com.tschuchort.compiletesting.DiagnosticMessage
import com.tschuchort.compiletesting.DiagnosticSeverity
import com.tschuchort.compiletesting.KotlinCompilation.ExitCode
import com.tschuchort.compiletesting.SourceFile
import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.shouldBe
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi

@OptIn(ExperimentalCompilerApi::class)
val RequiredAnnotationProcessorTest by testSuite {

    listOf(
        "builder" to MAIN_DEF_BUILDER,
        "dsl" to MAIN_DEF_DSL
    ).forEach { [builderType, source] ->
        test("@BuilderRequired properties are immutable when using $builderType") {
            val result = kotlinCompilation().apply {
                sources = listOf(DATA_CLASS_DEFINITION, source)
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

    test("required nested builder classes are not builder constructor parameters") {
        val result = kotlinCompilation().apply {
            sources = listOf(NESTED_DEFINITION, nestedMain("val person = PersonBuilder(address = Address(\"x\"))"))
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
    }

    test("required nested builder classes are not dsl function parameters") {
        val result = kotlinCompilation().apply {
            sources = listOf(NESTED_DEFINITION, nestedMain("val person = buildPerson(address = Address(\"x\")) { }"))
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
    }

    test("required nested builder classes are provided with a block or an assignment") {
        val result = kotlinCompilation().apply {
            sources = listOf(
                NESTED_DEFINITION,
                nestedMain(
                    """
                    val a = buildPerson { address { street = "x" } }
                    val b = buildPerson { address = Address("x") }
                    """.trimIndent()
                ),
            )
        }.compile()
        result.exitCode shouldBe ExitCode.OK
    }
}

private val NESTED_DEFINITION = SourceFile.kotlin(
    name = "Person.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.BuilderRequired

@Builder
data class Address(@BuilderRequired val street: String)

@Builder
data class Person(val address: Address)
    """.trimIndent()
)

private fun nestedMain(body: String) = SourceFile.kotlin(
    name = "nestedMain.kt",
    contents = "fun main() {\n" + body.prependIndent("    ") + "\n}\n",
)

private val DATA_CLASS_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.BuilderRequired

@Builder
data class MyClass(@BuilderRequired val foo: Int)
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