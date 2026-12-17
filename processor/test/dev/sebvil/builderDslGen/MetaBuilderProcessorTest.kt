package dev.sebvil.builderDslGen

import com.tschuchort.compiletesting.KotlinCompilation.ExitCode
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.kspProcessorOptions
import com.tschuchort.compiletesting.kspSourcesDir
import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi

@OptIn(ExperimentalCompilerApi::class)
val MetaBuilderProcessorTest by testSuite {

    fun source(contents: String) = SourceFile.kotlin(
        name = "MyClass.kt",
        contents = "import dev.sebvil.builderDslGen.Builder\nimport dev.sebvil.builderDslGen.MetaBuilder\n\n$contents"
    )

    fun generated(compilation: com.tschuchort.compiletesting.KotlinCompilation) = compilation.kspSourcesDir
        .walkTopDown().filter { it.isFile && it.name.endsWith("Builder.kt") }.toList()

    test("class with a meta-annotation gets a builder") {
        val compilation = kotlinCompilation().apply {
            sources = listOf(source("@MetaBuilder\nannotation class MyDsl\n\n@MyDsl\nclass MyClass(val foo: Int)"))
        }
        compilation.compile().exitCode shouldBe ExitCode.OK
        generated(compilation).single().readText() shouldContain "class MyClassBuilder"
    }

    test("meta-annotation implements is applied") {
        val compilation = kotlinCompilation().apply {
            sources = listOf(
                source(
                    "interface Marker\n\n@MetaBuilder(implements = Marker::class)\nannotation class MyDsl\n\n" +
                            "@MyDsl\nclass MyClass(val foo: Int)"
                )
            )
        }
        compilation.compile().exitCode shouldBe ExitCode.OK
        generated(compilation).single().readText() shouldContain "class MyClassBuilder() : Marker"
    }

    test("explicit builder implements wins over the meta-annotation") {
        val compilation = kotlinCompilation().apply {
            sources = listOf(
                source(
                    "interface Marker\ninterface Other\n\n@MetaBuilder(implements = Marker::class)\nannotation class MyDsl\n\n" +
                            "@MyDsl\n@Builder(implements = Other::class)\nclass MyClass(val foo: Int)"
                )
            )
        }
        compilation.compile().exitCode shouldBe ExitCode.OK
        generated(compilation).single().readText() shouldContain "class MyClassBuilder() : Other"
    }

    test("builder without implements falls back to the meta-annotation") {
        val compilation = kotlinCompilation().apply {
            sources = listOf(
                source(
                    "interface Marker\n\n@MetaBuilder(implements = Marker::class)\nannotation class MyDsl\n\n" +
                            "@MyDsl\n@Builder\nclass MyClass(val foo: Int)"
                )
            )
        }
        compilation.compile().exitCode shouldBe ExitCode.OK
        generated(compilation).single().readText() shouldContain "class MyClassBuilder() : Marker"
    }

    test("class with builder and meta-annotation generates a single builder") {
        val compilation = kotlinCompilation().apply {
            sources = listOf(source("@MetaBuilder\nannotation class MyDsl\n\n@MyDsl\n@Builder\nclass MyClass(val foo: Int)"))
        }
        compilation.compile().exitCode shouldBe ExitCode.OK
        generated(compilation).size shouldBe 1
    }

    test("class with two meta-annotations generates a single builder") {
        val compilation = kotlinCompilation().apply {
            sources = listOf(
                source("@MetaBuilder\nannotation class A\n@MetaBuilder\nannotation class B\n\n@A\n@B\nclass MyClass(val foo: Int)")
            )
        }
        compilation.compile().exitCode shouldBe ExitCode.OK
        generated(compilation).size shouldBe 1
    }

    test("global default interface applies to meta-annotated classes") {
        val compilation = kotlinCompilation().apply {
            sources = listOf(source("interface Marker\n\n@MetaBuilder\nannotation class MyDsl\n\n@MyDsl\nclass MyClass(val foo: Int)"))
            kspProcessorOptions["builderDslGen.defaultInterface"] = "Marker"
        }
        compilation.compile().exitCode shouldBe ExitCode.OK
        generated(compilation).single().readText() shouldContain "class MyClassBuilder() : Marker"
    }

    test("conflicting meta-annotation interfaces fail") {
        val result = kotlinCompilation().apply {
            sources = listOf(
                source(
                    "interface A1\ninterface B1\n@MetaBuilder(implements = A1::class)\nannotation class A\n" +
                            "@MetaBuilder(implements = B1::class)\nannotation class B\n\n@A\n@B\nclass MyClass(val foo: Int)"
                )
            )
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "several meta-annotations"
    }

    test("invalid meta-annotation interface fails") {
        val result = kotlinCompilation().apply {
            sources = listOf(
                source("open class NotInterface\n\n@MetaBuilder(implements = NotInterface::class)\nannotation class MyDsl\n\n@MyDsl\nclass MyClass(val foo: Int)")
            )
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "NotInterface is not an interface"
    }

    test("meta-annotation on a function fails") {
        val result = kotlinCompilation().apply {
            sources = listOf(
                source("@MetaBuilder\n@Target(AnnotationTarget.FUNCTION, AnnotationTarget.CLASS)\nannotation class MyDsl\n\n@MyDsl\nfun foo() {}")
            )
        }.compile()
        result.exitCode shouldBe ExitCode.COMPILATION_ERROR
        result.messages shouldContain "can only be applied to classes"
    }

    test("meta-annotation from a previously compiled module is honored") {
        val library = kotlinCompilation().apply {
            sources = listOf(source("@MetaBuilder\nannotation class LibDsl"))
        }
        library.compile().exitCode shouldBe ExitCode.OK
        val consumer = kotlinCompilation().apply {
            sources = listOf(SourceFile.kotlin("Use.kt", "@LibDsl\nclass MyClass(val foo: Int)"))
            classpaths = classpaths + library.classesDir
        }
        consumer.compile().exitCode shouldBe ExitCode.OK
        generated(consumer).single().readText() shouldContain "class MyClassBuilder"
    }
}
