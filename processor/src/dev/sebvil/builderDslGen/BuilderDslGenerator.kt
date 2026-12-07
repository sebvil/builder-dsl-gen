package dev.sebvil.builderDslGen

import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.ksp.addOriginatingKSFile

class BuilderDslGenerator(private val processedClassData: ProcessedClassData) {

    private val className =
        ClassName(processedClassData.className.packageName, "${processedClassData.className.simpleName}Builder")

    fun generate(): FileSpec {
        return FileSpec.builder(className).addKotlinDefaultImports()
            .add.build()
    }

    private fun FileSpec.Builder.addBuilderClass() {
        addType(
            TypeSpec.classBuilder(className = className).addOriginatingKSFile(processedClassData.containingFile!!)
                .apply {
                    processedClassData.properties.forEach { (propertyName, type) ->
                        addProperty(
                            PropertySpec.builder(propertyName, type).mutable().build()
                        )
                    }
                }.build()
        ).
    }
}