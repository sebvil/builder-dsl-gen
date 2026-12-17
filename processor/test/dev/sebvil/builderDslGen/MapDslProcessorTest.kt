package dev.sebvil.builderDslGen

import com.tschuchort.compiletesting.KotlinCompilation.ExitCode
import com.tschuchort.compiletesting.SourceFile
import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.shouldBe
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi

@OptIn(ExperimentalCompilerApi::class)
val MapDslProcessorTest by testSuite {

    test("a map of builder classes gets a block with an entry function taking the key") {
        val result = kotlinCompilation().apply {
            sources = listOf(
                DEFINITION,
                mainWith(
                    """
                    val api = buildApi { paths { path("/pets") { summary = "pets" } } }
                    check(api.paths == mapOf("/pets" to PathItem("pets")))
                    """.trimIndent()
                ),
            )
        }.compile()
        result.exitCode shouldBe ExitCode.OK
    }

    test("a map of other values gets an entry function taking the key and the value") {
        val result = kotlinCompilation().apply {
            sources = listOf(
                DEFINITION,
                mainWith(
                    """
                    val api = buildApi { headers { header("a", 1) } }
                    check(api.headers == mapOf("a" to 1))
                    """.trimIndent()
                ),
            )
        }.compile()
        result.exitCode shouldBe ExitCode.OK
    }

    test("the entry function is named after the singular of the property") {
        val result = kotlinCompilation().apply {
            sources = listOf(DEFINITION, mainWith("buildApi { paths { paths(\"/pets\") { } } }"))
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
    }
}

private val DEFINITION = SourceFile.kotlin(
    name = "Api.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder

@Builder
data class PathItem(val summary: String = "")

@Builder
data class Api(val paths: Map<String, PathItem>, val headers: Map<String, Int>)
    """.trimIndent()
)

private fun mainWith(body: String) = SourceFile.kotlin(
    name = "main.kt",
    contents = "fun main() {\n" + body.prependIndent("    ") + "\n}\n",
)
