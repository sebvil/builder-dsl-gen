package dev.sebvil.builderDslGen

import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.LambdaTypeName
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.UNIT
import com.squareup.kotlinpoet.buildCodeBlock
import com.squareup.kotlinpoet.ksp.addOriginatingKSFile
import dev.sebvil.builderDslGen.model.ProcessedClassData
import dev.sebvil.builderDslGen.model.PropertyType
import dev.sebvil.builderDslGen.model.getDefault

class BuilderDslGenerator(private val processedClassData: ProcessedClassData) {

    private val className = processedClassData.className.simpleName
    private val builderClassName =
        ClassName(processedClassData.className.packageName, "${className}Builder")

    private val properties = processedClassData.properties

    fun generate(): FileSpec {
        return FileSpec.builder(builderClassName).addKotlinDefaultImports().apply {
            addBuilderClass()
        }.build()
    }

    private fun FileSpec.Builder.addBuilderClass() {
        val classSpec =
            TypeSpec.classBuilder(className = builderClassName)
                .addOriginatingKSFile(processedClassData.containingFile!!)
                .apply {
                    primaryConstructor()
                    addProperties()
                    addBuildMethod()
                    addDslFunction()
                }.build()
        addType(classSpec)
    }

    private fun TypeSpec.Builder.addProperties() {
        properties.forEach { (name, propertyType, isRequired) ->
            addProperty(
                PropertySpec.builder(name, propertyType.typeName)
                    .mutable(mutable = !isRequired).apply {
                        if (isRequired) {
                            initializer("%L", name)
                            return@apply
                        }
                        initializer(codeBlock = propertyType.getDefaultValue())
                    }
                    .build()
            )
        }
    }

    private fun TypeSpec.Builder.primaryConstructor() {
        val constructor = FunSpec.constructorBuilder().addRequiredParams().build()
        primaryConstructor(constructor)
    }

    private fun TypeSpec.Builder.addBuildMethod() {
        addFunction(
            FunSpec.builder("build")
                .returns(processedClassData.className)
                .addStatement("return %T(", processedClassData.className)
                .apply {
                    val codeBlock: CodeBlock = buildCodeBlock {
                        indent()
                        properties.forEach {
                            addStatement("%L = %L,", it.name, it.name)
                        }
                        unindent()
                        addStatement(")")
                    }
                    addCode(codeBlock)
                }
                .build()
        )
    }

    private fun FileSpec.Builder.addDslFunction() {
        val body = buildCodeBlock {
            add("return %T(", builderClassName)
            if (properties.any { it.isRequired }) {
                add("\n")
                indent()
                properties.filter { it.isRequired }.forEach {
                    addStatement("%L = %L,", it.name, it.name)
                }
                unindent()
            }
            add(").apply(buildAction).build()")
        }
        val function = FunSpec.builder("build$className").addRequiredParams()
            .returns(processedClassData.className).apply {
                addParameter(
                    ParameterSpec.builder(
                        "buildAction", LambdaTypeName.get(
                            receiver = builderClassName,
                            returnType = UNIT
                        )
                    ).build()
                )
            }
            .addCode(body).build()
        addFunction(function)
    }

    private fun FunSpec.Builder.addRequiredParams(): FunSpec.Builder {
        return apply {
            properties.filter { it.isRequired }.forEach { (name, propertyType, _) ->
                addParameter(
                    ParameterSpec.builder(name = name, type = propertyType.typeName)
                        .defaultValue(propertyType.getDefaultValue()).build()
                )
            }
        }
    }
}

fun PropertyType.getDefaultValue(): CodeBlock {
    return when (this) {
        is PropertyType.StringType -> {
            val default = getDefault()
            if (default == null) CodeBlock.of("null") else CodeBlock.of("%S", default)
        }

        is PropertyType.CharType -> {
            val default = getDefault()
            if (default == null) CodeBlock.of("null") else CodeBlock.of("Char(%L)", default.code)
        }

        is PropertyType.FloatType -> {
            val default = getDefault()
            if (default == null) CodeBlock.of("null") else CodeBlock.of("%Lf", default)
        }

        is PropertyType.UByteType -> {
            val default = getDefault()
            if (default == null) CodeBlock.of("null") else CodeBlock.of("%Lu", default)
        }

        is PropertyType.UShortType -> {
            val default = getDefault()
            if (default == null) CodeBlock.of("null") else CodeBlock.of("%Lu", default)
        }

        is PropertyType.UIntType -> {
            val default = getDefault()
            if (default == null) CodeBlock.of("null") else CodeBlock.of("%Lu", default)
        }

        is PropertyType.ULongType -> {
            val default = getDefault()
            if (default == null) CodeBlock.of("null") else CodeBlock.of("%Lu", default)
        }

        is PropertyType.Primitive<*> -> {
            CodeBlock.of("%L", getDefault())
        }
    }

}