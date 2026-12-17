package dev.sebvil.builderDslGen

import com.tschuchort.compiletesting.KotlinCompilation.ExitCode
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.kspSourcesDir
import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi

@OptIn(ExperimentalCompilerApi::class)
val CustomDefaultProcessorTest by testSuite {

    fun source(contents: String) = SourceFile.kotlin(
        name = "MyClass.kt",
        contents = """
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.BuilderRequired
import dev.sebvil.builderDslGen.DefaultString
import dev.sebvil.builderDslGen.MetaDefault
import dev.sebvil.builderDslGen.TypeConverter

class Money(val value: String)

object MoneyConverter : TypeConverter<String, Money> {
    override fun convert(value: String) = Money(value)
}

class MoneyClassConverter : TypeConverter<String, Money> {
    override fun convert(value: String) = Money(value)
}

@MetaDefault(MoneyConverter::class)
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class DefaultMoney(val value: String)

@MetaDefault(MoneyClassConverter::class)
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class DefaultMoneyClass(val value: String)

$contents
        """.trimIndent()
    )

    fun compile(contents: String) = kotlinCompilation().apply { sources = listOf(source(contents)) }

    test("an object converter is used directly") {
        val compilation = compile("@Builder\nclass MyClass(@DefaultMoney(\"5\") val foo: Money)")
        compilation.compile().exitCode shouldBe ExitCode.OK
        compilation.kspSourcesDir.walkTopDown().single { it.name == "MyClassBuilder.kt" }.readText() shouldContain
                "MoneyConverter.convert(\"5\")"
    }

    test("a class converter is constructed") {
        val compilation = compile("@Builder\nclass MyClass(@DefaultMoneyClass(\"5\") val foo: Money)")
        compilation.compile().exitCode shouldBe ExitCode.OK
        compilation.kspSourcesDir.walkTopDown().single { it.name == "MyClassBuilder.kt" }.readText() shouldContain
                "MoneyClassConverter().convert(\"5\")"
    }

    test("a nullable property is supported") {
        compile("@Builder\nclass MyClass(@DefaultMoney(\"5\") val foo: Money?)").compile().exitCode shouldBe ExitCode.OK
    }

    test("processor errors when the converter output does not match the property type") {
        val result = compile("@Builder\nclass MyClass(@DefaultMoney(\"5\") val foo: Int)").compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain
                "Property foo of type kotlin.Int cannot use @DefaultMoney, because converter MoneyConverter produces Money."
    }

    test("processor errors when the converter output is nullable and the property is not") {
        val result = compile(
            """
object NullableConverter : TypeConverter<String, Money?> {
    override fun convert(value: String): Money? = null
}

@MetaDefault(NullableConverter::class)
annotation class DefaultNullable(val value: String)

@Builder
class MyClass(@DefaultNullable("5") val foo: Money)
            """.trimIndent()
        ).compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "cannot use @DefaultNullable"
    }

    test("processor errors when the annotation parameter does not match the converter input") {
        val result = compile(
            """
@MetaDefault(MoneyConverter::class)
annotation class DefaultWrong(val value: Int)

@Builder
class MyClass(@DefaultWrong(5) val foo: Money)
            """.trimIndent()
        ).compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain
                "@DefaultWrong has a parameter of type kotlin.Int, but converter MoneyConverter converts from kotlin.String."
    }

    test("processor errors when the annotation does not have exactly one parameter") {
        val result = compile(
            """
@MetaDefault(MoneyConverter::class)
annotation class DefaultTwo(val value: String, val other: String)

@Builder
class MyClass(@DefaultTwo("a", "b") val foo: Money)
            """.trimIndent()
        ).compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "@DefaultTwo must have exactly one parameter"
    }

    test("processor errors when the converter is a class without a no-arg constructor") {
        val result = compile(
            """
class ArgConverter(val prefix: String) : TypeConverter<String, Money> {
    override fun convert(value: String) = Money(prefix + value)
}

@MetaDefault(ArgConverter::class)
annotation class DefaultArg(val value: String)

@Builder
class MyClass(@DefaultArg("a") val foo: Money)
            """.trimIndent()
        ).compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "Converter ArgConverter of @DefaultArg must be an object or have a public constructor"
    }

    test("processor errors when the converter is abstract") {
        val result = compile(
            """
abstract class AbstractConverter : TypeConverter<String, Money>

@MetaDefault(AbstractConverter::class)
annotation class DefaultAbstract(val value: String)

@Builder
class MyClass(@DefaultAbstract("a") val foo: Money)
            """.trimIndent()
        ).compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "must be an object or a concrete class"
    }

    test("processor errors when the converter has type parameters") {
        val result = compile(
            """
class GenericConverter<A> : TypeConverter<String, Money> {
    override fun convert(value: String) = Money(value)
}

@MetaDefault(GenericConverter::class)
annotation class DefaultGeneric(val value: String)

@Builder
class MyClass(@DefaultGeneric("a") val foo: Money)
            """.trimIndent()
        ).compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "Converter GenericConverter of @DefaultGeneric must not have type parameters."
    }

    test("processor errors when a custom default is combined with another default annotation") {
        val result = compile("@Builder\nclass MyClass(@DefaultMoney(\"5\") @DefaultString(\"a\") val foo: Money)").compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "Property foo has more than one default value annotation."
    }

    test("processor errors when a custom default is combined with BuilderRequired") {
        val result = compile("@Builder\nclass MyClass(@BuilderRequired @DefaultMoney(\"5\") val foo: Money)").compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain
                "Property foo cannot have both @BuilderRequired and the default value annotation @DefaultMoney."
    }

    test("processor errors when a custom default is used on a collection") {
        val result = compile("@Builder\nclass MyClass(@DefaultMoney(\"5\") val foo: List<Money>)").compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "does not support default value annotations."
    }

    test("processor errors when a custom default is used on a vararg") {
        val result = compile("@Builder\nclass MyClass(@DefaultMoney(\"5\") vararg val foo: Money)").compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "does not support default value annotations."
    }
}
