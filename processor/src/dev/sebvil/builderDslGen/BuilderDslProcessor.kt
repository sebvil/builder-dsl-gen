package dev.sebvil.builderDslGen

import com.google.devtools.ksp.KspExperimental
import com.google.devtools.ksp.buildApiFeatures
import com.google.devtools.ksp.isAnnotationPresent
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSFile
import com.google.devtools.ksp.symbol.KSNode
import com.google.devtools.ksp.symbol.KSValueParameter
import com.google.devtools.ksp.symbol.Modifier
import com.google.devtools.ksp.validate
import com.google.devtools.ksp.visitor.KSDefaultVisitor
import com.squareup.kotlinpoet.BOOLEAN
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.INT
import com.squareup.kotlinpoet.LIST
import com.squareup.kotlinpoet.LONG
import com.squareup.kotlinpoet.MAP
import com.squareup.kotlinpoet.NOTHING
import com.squareup.kotlinpoet.SET
import com.squareup.kotlinpoet.STRING
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.ksp.toClassName
import com.squareup.kotlinpoet.ksp.toTypeName
import com.squareup.kotlinpoet.ksp.writeTo

class BuilderDslProcessor(val codeGenerator: CodeGenerator, val logger: KSPLogger) : SymbolProcessor {
    override fun process(resolver: Resolver): List<KSAnnotated> {
        resolver
            .getSymbolsWithAnnotation(Builder::class.java.canonicalName!!)
            .filter {
                it.validate(
                    apiFeatures = buildApiFeatures {
                        enableBackingFields = true
                        enableContextParameters = true
                    })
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

    inner class DataClassVisitor : KSDefaultVisitor<ProcessedClassData, ProcessedClassData>(buildApiFeatures {
        enableBackingFields = true
        enableContextParameters = true
    }) {
        override fun visitClassDeclaration(
            classDeclaration: KSClassDeclaration,
            data: ProcessedClassData
        ): ProcessedClassData {
            if (Modifier.DATA !in classDeclaration.modifiers) {
                logger.error("Class $classDeclaration must be a data class", symbol = classDeclaration)
                return data
            }
            val processData = classDeclaration.primaryConstructor!!.parameters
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
            val propertyType = valueParameter.type.toTypeName()
            val supportedSymbols = listOf(
                STRING, BOOLEAN, INT, LONG, LIST, SET, MAP
            )
            val type = when (propertyType) {
                in supportedSymbols,
                in supportedSymbols.map { it.copy(nullable = true) } -> propertyType

                is ClassName -> {
                    if (!valueParameter.type.resolve().declaration.isAnnotationPresent(Builder::class)) {
                        logger.error(
                            "Type $propertyType must be a primitive, collection, or @Builder annotated class",
                            symbol = valueParameter
                        )
                    }
                    propertyType
                }

                else -> {
                    logger.error("Type $propertyType not supported", symbol = valueParameter)
                    return data
                }
            }
            return data.copy(
                properties = data.properties + ProcessedProperty(
                    name = valueParameter.name!!.asString(),
                    typeName = type,
                    isRequired = valueParameter.isAnnotationPresent(Required::class)
                )
            )
        }
    }
}

data class ProcessedClassData(
    val className: ClassName = NOTHING,
    val properties: List<ProcessedProperty> = emptyList(),
    val containingFile: KSFile? = null
)

data class ProcessedProperty(
    val name: String,
    val typeName: TypeName,
    val isRequired: Boolean
)
