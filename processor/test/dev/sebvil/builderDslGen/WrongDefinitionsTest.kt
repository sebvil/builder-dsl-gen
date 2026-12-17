package dev.sebvil.builderDslGen

import com.tschuchort.compiletesting.KotlinCompilation.ExitCode
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.kspSourcesDir
import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi

@OptIn(ExperimentalCompilerApi::class)
val WrongDefinitionsTest by testSuite {

    test("generation fails when class is missing constructor") {
        val result = kotlinCompilation().apply {
            sources = listOf(MISSING_CONSTRUCTOR_DEFINITION)
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "Class MyClass must have a non-empty primary constructor."
    }

    test("generation fails when class has a private constructor") {
        val result = kotlinCompilation().apply {
            sources = listOf(PRIVATE_CONSTRUCTOR_DEFINITION)
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "Class MyClass's primary constructor cannot be private."
    }

    test("generation fails when class has a protected constructor") {
        val result = kotlinCompilation().apply {
            sources = listOf(PROTECTED_CONSTRUCTOR_DEFINITION)
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "Class MyClass's primary constructor cannot be protected."
    }

    test("generation fails when constructor parameter is not a val or var") {
        val result = kotlinCompilation().apply {
            sources = listOf(PLAIN_PARAMETER_DEFINITION)
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "Constructor parameter foo must be a val or var."
    }

    test("internal constructor generates internal declarations") {
        val compilation = kotlinCompilation().apply {
            sources = listOf(INTERNAL_CONSTRUCTOR_DEFINITION)
        }
        val result = compilation.compile()
        result.exitCode shouldBe ExitCode.OK
        val generated = compilation.generatedBuilderSource()
        generated shouldContain "internal class MyClassBuilder"
        generated shouldContain "internal fun buildMyClass"
        generated shouldContain "internal fun MyClass.toBuilder"
    }

    test("generation fails when class is private") {
        val result = kotlinCompilation().apply {
            sources = listOf(PRIVATE_CLASS_DEFINITION)
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "Class MyClass cannot be private."
    }

    test("generation fails when class is protected") {
        val result = kotlinCompilation().apply {
            sources = listOf(PROTECTED_CLASS_DEFINITION)
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "cannot be protected."
    }

    test("generation fails when class is nested in a private class") {
        val result = kotlinCompilation().apply {
            sources = listOf(NESTED_IN_PRIVATE_DEFINITION)
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "cannot be private because its parent Outer is private."
    }

    test("generation fails when class is nested in a protected class") {
        val result = kotlinCompilation().apply {
            sources = listOf(NESTED_IN_PROTECTED_DEFINITION)
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "cannot be protected because its parent Wrapper.Outer is protected."
    }

    test("internal class generates internal declarations") {
        val compilation = kotlinCompilation().apply {
            sources = listOf(INTERNAL_CLASS_DEFINITION)
        }
        val result = compilation.compile()
        result.exitCode shouldBe ExitCode.OK
        val generated = compilation.generatedBuilderSource()
        generated shouldContain "internal class MyClassBuilder"
        generated shouldContain "internal fun buildMyClass"
        generated shouldContain "internal fun MyClass.toBuilder"
    }

    test("class nested in an internal class generates internal declarations") {
        val compilation = kotlinCompilation().apply {
            sources = listOf(NESTED_IN_INTERNAL_DEFINITION)
        }
        val result = compilation.compile()
        result.exitCode shouldBe ExitCode.OK
        compilation.generatedBuilderSource() shouldContain "internal class"
    }

    test("generation fails when class is abstract") {
        val result = kotlinCompilation().apply {
            sources = listOf(NON_CONCRETE_ABSTRACT_DEFINITION)
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "must be a concrete class, but it is abstract"
    }

    test("generation fails when class is sealed") {
        val result = kotlinCompilation().apply {
            sources = listOf(NON_CONCRETE_SEALED_DEFINITION)
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "must be a concrete class, but it is sealed"
    }

    test("generation fails when class is interface") {
        val result = kotlinCompilation().apply {
            sources = listOf(NON_CONCRETE_INTERFACE_DEFINITION)
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "must be a concrete class, but it is an interface"
    }

    test("generation fails when class is object") {
        val result = kotlinCompilation().apply {
            sources = listOf(NON_CONCRETE_OBJECT_DEFINITION)
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "must be a concrete class, but it is an object"
    }

    test("generation fails for private property") {
        val result = kotlinCompilation().apply {
            sources = listOf(PRIVATE_PROPERTY_DEFINITION)
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "Property foo cannot be private."
    }

    test("generation fails for protected property") {
        val result = kotlinCompilation().apply {
            sources = listOf(PROTECTED_PROPERTY_DEFINITION)
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "Property foo cannot be protected."
    }
}

private val NON_CONCRETE_ABSTRACT_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder

@Builder
abstract class MyClass(val foo: Int)
    """.trimIndent()
)

private val NON_CONCRETE_SEALED_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder

@Builder
sealed class MyClass(val foo: Int)
    """.trimIndent()
)

private val NON_CONCRETE_INTERFACE_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder

@Builder
interface MyClass
    """.trimIndent()
)

private val NON_CONCRETE_OBJECT_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder

@Builder
object MyClass
    """.trimIndent()
)

private val PROTECTED_CLASS_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder

open class Outer {
    @Builder
    protected class MyClass(val foo: Int)
}
    """.trimIndent()
)

private val NESTED_IN_PRIVATE_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder

private class Outer {
    @Builder
    class MyClass(val foo: Int)
}
    """.trimIndent()
)

private val NESTED_IN_PROTECTED_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder

open class Wrapper {
    protected class Outer {
        @Builder
        class MyClass(val foo: Int)
    }
}
    """.trimIndent()
)

private val INTERNAL_CLASS_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder

@Builder
internal class MyClass(val foo: Int)
    """.trimIndent()
)

private val NESTED_IN_INTERNAL_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder

internal class Outer {
    @Builder
    class MyClass(val foo: Int)
}
    """.trimIndent()
)

private val UNSUPPORTED_TYPE_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.BuilderRequired

@Builder
data class MyClass<T>(val foo: T)
    """.trimIndent()
)

private val MISSING_CONSTRUCTOR_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.BuilderRequired

@Builder
class MyClass
    """.trimIndent()
)


private val PRIVATE_CONSTRUCTOR_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.BuilderRequired

@Builder
class MyClass private constructor(val foo: Int)
    """.trimIndent()
)

private val PROTECTED_CONSTRUCTOR_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder

@Builder
open class MyClass protected constructor(val foo: Int)
    """.trimIndent()
)

private val PLAIN_PARAMETER_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder

@Builder
class MyClass(foo: Int, val bar: Int)
    """.trimIndent()
)

private val INTERNAL_CONSTRUCTOR_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder

@Builder
class MyClass internal constructor(val foo: Int)
    """.trimIndent()
)

private val PRIVATE_CLASS_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.BuilderRequired

@Builder
private class MyClass(val foo: Int)
    """.trimIndent()
)

private val PRIVATE_PROPERTY_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.BuilderRequired

@Builder
class MyClass(private val foo: Int)
    """.trimIndent()
)

private val PROTECTED_PROPERTY_DEFINITION = SourceFile.kotlin(
    name = "MyClass.kt",
    contents = """
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.BuilderRequired

@Builder
open class MyClass(protected val foo: Int)
    """.trimIndent()
)
@OptIn(ExperimentalCompilerApi::class)
private fun com.tschuchort.compiletesting.KotlinCompilation.generatedBuilderSource(): String =
    kspSourcesDir.walkTopDown().first { it.isFile && it.name.endsWith("Builder.kt") }.readText()
