package dev.sebvil.builderDslGen

import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.buildCodeBlock
import com.squareup.kotlinpoet.ksp.addOriginatingKSFile

class BuilderDslGenerator(private val processedClassData: ProcessedClassData) {

    private val className =
        ClassName(processedClassData.className.packageName, "${processedClassData.className.simpleName}Builder")

    fun generate(): FileSpec {
        return FileSpec.builder(className).addKotlinDefaultImports().apply {
            addBuilderClass()
        }.build()
    }

    private fun FileSpec.Builder.addBuilderClass() {
        val classSpec =
            TypeSpec.classBuilder(className = className).addOriginatingKSFile(processedClassData.containingFile!!)
                .apply {
                    primaryConstructor()
                    addProperties()
                    addBuildMethod()
                }.build()
        addType(classSpec)
    }

    private fun TypeSpec.Builder.addProperties() {
        processedClassData.properties.forEach { (propertyName, type, isRequired) ->
            addProperty(
                PropertySpec.builder(propertyName, type.copy(nullable = type.isNullable || !isRequired))
                    .mutable(mutable = !isRequired).apply {
                        if (isRequired) {
                            initializer("%L", propertyName)
                        } else {
                            initializer("null")
                        }
                    }
                    .build()
            )
        }
    }

    private fun TypeSpec.Builder.primaryConstructor() {
        val constructor = FunSpec.constructorBuilder().apply {
            processedClassData.properties.filter { it.isRequired }.forEach { (propertyName, type, _) ->
                addParameter(
                    ParameterSpec.builder(propertyName, type).build()
                )
            }
        }.build()
        primaryConstructor(constructor)
    }

    private fun TypeSpec.Builder.addBuildMethod() {
        addFunction(
            FunSpec.builder("build")
                .returns(processedClassData.className)
                .addCode("return %T(\n", processedClassData.className)
                .apply {
                    val codeBlock: CodeBlock = buildCodeBlock {
                        indent()
                        processedClassData.properties.forEach {
                            if (it.typeName.isNullable || it.isRequired) {
                                addStatement("%L = %L,", it.name, it.name)
                            } else {
                                addStatement("%L = %L!!,", it.name, it.name)
                            }
                        }
                        unindent()
                        addStatement(")")
                    }
                    addCode(codeBlock)
                }
                .build()
        )
    }
}