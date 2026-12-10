package dev.sebvil.builderDslGen

import com.google.devtools.ksp.ApiFeatures
import com.google.devtools.ksp.KspExperimental
import com.google.devtools.ksp.buildApiFeatures
import com.google.devtools.ksp.isAnnotationPresent
import com.google.devtools.ksp.isPrivate
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSNode
import com.google.devtools.ksp.symbol.KSValueParameter
import com.google.devtools.ksp.validate
import com.google.devtools.ksp.visitor.KSDefaultVisitor
import com.squareup.kotlinpoet.NOTHING
import com.squareup.kotlinpoet.ksp.toClassName
import com.squareup.kotlinpoet.ksp.writeTo
import dev.sebvil.builderDslGen.model.ProcessedClassData
import dev.sebvil.builderDslGen.model.ProcessedProperty
import dev.sebvil.builderDslGen.model.PropertyType
import dev.sebvil.builderDslGen.model.fromKSValueParameter

class BuilderDslProcessor(val codeGenerator: CodeGenerator, val logger: KSPLogger) : SymbolProcessor {
    override val apiFeatures: ApiFeatures = buildApiFeatures {
        enableBackingFields = true
        enableContextParameters = true
    }

    override fun process(resolver: Resolver): List<KSAnnotated> {
        resolver
            .getSymbolsWithAnnotation(Builder::class.java.canonicalName!!)
            .filter {
                it.validate(apiFeatures = apiFeatures)
            }
            .filterIsInstance<KSClassDeclaration>()
            .forEach {
                it.accept(DataClassVisitor(), ProcessedClassData()).let { res ->
                    if (res.className == NOTHING) return@let
                    BuilderDslGenerator(res).generate().writeTo(
                        codeGenerator = codeGenerator,
                        aggregating = false,
                    )
                }
            }

        return emptyList()
    }

    inner class DataClassVisitor : KSDefaultVisitor<ProcessedClassData, ProcessedClassData>(apiFeatures = apiFeatures) {
        override fun visitClassDeclaration(
            classDeclaration: KSClassDeclaration,
            data: ProcessedClassData
        ): ProcessedClassData {
            if (classDeclaration.isPrivate()) {
                logger.error(
                    "Class ${classDeclaration.qualifiedName?.asString()} cannot be private.",
                    symbol = classDeclaration
                )
                return data
            }
            val primaryConstructor = classDeclaration.primaryConstructor
            if (primaryConstructor == null || primaryConstructor.parameters.isEmpty()) {
                logger.error(
                    "Class ${classDeclaration.qualifiedName?.asString()} must have a primary constructor.",
                    symbol = classDeclaration
                )
                return data
            }
            if (primaryConstructor.isPrivate()) {
                logger.error(
                    "Class ${classDeclaration.qualifiedName?.asString()}'s primary constructor cannot be private.",
                    symbol = classDeclaration
                )
                return data
            }
            val processData = primaryConstructor.parameters
                .fold(initial = data) { acc, property ->
                    property.accept(this, acc)
                }
            return processData.copy(
                className = classDeclaration.toClassName(),
                containingFile = classDeclaration.containingFile
            )
        }

        override fun defaultHandler(
            node: KSNode,
            data: ProcessedClassData
        ): ProcessedClassData {
            return data
        }

        @OptIn(KspExperimental::class)
        override fun visitValueParameter(
            valueParameter: KSValueParameter,
            data: ProcessedClassData
        ): ProcessedClassData {
            // Reports invalid default annotations; null for unsupported types, which are ignored for now.
            val propertyType = context(logger) { PropertyType.fromKSValueParameter(valueParameter) } ?: run {
                logger.error(
                    message = "Property ${valueParameter.name?.getShortName()} has unsupported type.",
                    symbol = valueParameter
                )
                return data
            }

            return data.copy(
                properties = data.properties + ProcessedProperty(
                    name = valueParameter.name!!.asString(),
                    isRequired = valueParameter.isAnnotationPresent(Required::class) ||
                            (propertyType is PropertyType.BuilderType && propertyType.isMandatory) ||
                            (propertyType is PropertyType.EnumType && propertyType.isMandatory),
                    propertyType = propertyType
                )
            )
        }
    }
}

