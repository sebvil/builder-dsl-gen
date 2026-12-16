package dev.sebvil.builderDslGen

import arrow.core.Either
import arrow.core.mapOrAccumulate
import arrow.core.raise.ExperimentalRaiseAccumulateApi
import arrow.core.raise.context.accumulate
import arrow.core.raise.context.bind
import arrow.core.raise.context.either
import arrow.core.raise.context.withError
import com.google.devtools.ksp.ApiFeatures
import com.google.devtools.ksp.KspExperimental
import com.google.devtools.ksp.buildApiFeatures
import com.google.devtools.ksp.isAnnotationPresent
import com.google.devtools.ksp.isInternal
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSNode
import com.google.devtools.ksp.symbol.KSValueParameter
import com.google.devtools.ksp.validate
import com.google.devtools.ksp.visitor.KSDefaultVisitor
import com.squareup.kotlinpoet.TypeVariableName
import com.squareup.kotlinpoet.ksp.toClassName
import com.squareup.kotlinpoet.ksp.toTypeVariableName
import com.squareup.kotlinpoet.ksp.writeTo
import dev.sebvil.builderDslGen.model.ProcessedClassData
import dev.sebvil.builderDslGen.model.ProcessedProperty
import dev.sebvil.builderDslGen.model.PropertyType
import dev.sebvil.builderDslGen.model.fromKSValueParameter
import dev.sebvil.builderDslGen.validation.ProcessorError
import dev.sebvil.builderDslGen.validation.validateAndGetConstructor
import dev.sebvil.builderDslGen.validation.validateClassType
import dev.sebvil.builderDslGen.validation.validateClassVisibility
import kotlin.math.log

class BuilderDslProcessor(val codeGenerator: CodeGenerator, val logger: KSPLogger) : SymbolProcessor {
    override val apiFeatures: ApiFeatures = buildApiFeatures {
        enableBackingFields = true
        enableContextParameters = true
    }

    override fun process(resolver: Resolver): List<KSAnnotated> {
        val [valid, invalid] = resolver
            .getSymbolsWithAnnotation(Builder::class.java.canonicalName!!)
            .partition {
                it.validate(apiFeatures = apiFeatures)
            }
        valid
            .filterIsInstance<KSClassDeclaration>()
            .forEach {
                it.accept(DataClassVisitor(), Unit).let { res ->
                    res.fold(
                        ifLeft = { errors ->
                            errors.forEach { (val message, val symbol) ->
                                logger.error(message, symbol)
                            }
                        },
                        ifRight = { processedClassData ->
                            context(logger) {
                                BuilderDslGenerator(processedClassData).generate().writeTo(
                                    codeGenerator = codeGenerator,
                                    aggregating = false,
                                )
                            }
                        }
                    )
                }
            }

        return invalid
    }

    inner class DataClassVisitor :
        KSDefaultVisitor<Unit, Either<List<ProcessorError>, ProcessedClassData>>(apiFeatures = apiFeatures) {
        @OptIn(ExperimentalRaiseAccumulateApi::class)
        override fun visitClassDeclaration(
            classDeclaration: KSClassDeclaration,
            data: Unit
        ): Either<List<ProcessorError>, ProcessedClassData> {
            return either {
                val primaryConstructor = accumulate {
                    context(classDeclaration) {
                        validateClassVisibility()
                        validateClassType()
                        validateAndGetConstructor()
                    }
                }
                withError({ it.flatten() }) {
                    primaryConstructor.parameters
                        .mapOrAccumulate { property ->
                            property.accept(ConstructorParamVisitor(), Unit).bind()
                        }.map { properties ->
                            val typeParams = classDeclaration.typeParameters.map {
                                it.toTypeVariableName().let { v -> TypeVariableName(v.name, v.bounds) }
                            }
                            ProcessedClassData(
                                className = classDeclaration.toClassName(),
                                typeArguments = typeParams,
                                containingFile = classDeclaration.containingFile,
                                isInternal = classDeclaration.isEffectivelyInternal() || primaryConstructor.isInternal(),
                                properties = properties,
                            )
                        }.bind()
                }
            }

        }


        override fun defaultHandler(
            node: KSNode,
            data: Unit
        ): Either<List<ProcessorError>, ProcessedClassData> {
            return Either.Right(ProcessedClassData())
        }
    }

    inner class ConstructorParamVisitor :
        KSDefaultVisitor<Unit, Either<List<ProcessorError>, ProcessedProperty>>(apiFeatures = apiFeatures) {

        override fun defaultHandler(
            node: KSNode,
            data: Unit
        ): Either<List<ProcessorError>, ProcessedProperty> {
            return Either.Left(emptyList())
        }

        @OptIn(KspExperimental::class, ExperimentalRaiseAccumulateApi::class)
        override fun visitValueParameter(
            valueParameter: KSValueParameter,
            data: Unit
        ): Either<List<ProcessorError>, ProcessedProperty> {
            // Reports invalid default annotations; null for unsupported types, which are ignored for now.
            return either {
                accumulate {
                    val propertyType = PropertyType.fromKSValueParameter(valueParameter)

                    ProcessedProperty(
                        name = valueParameter.name!!.asString(),
                        isRequired = valueParameter.isAnnotationPresent(Required::class) ||
                                (propertyType is PropertyType.BuilderType && propertyType.isMandatory) ||
                                (propertyType is PropertyType.EnumType && propertyType.isMandatory) ||
                                (propertyType is PropertyType.ClassType && propertyType.isMandatory),
                        propertyType = propertyType
                    )
                }
            }
        }
    }
}

private fun KSClassDeclaration.isEffectivelyInternal(): Boolean {
    var current: KSDeclaration? = this
    while (current is KSClassDeclaration) {
        if (current.isInternal()) return true
        current = current.parentDeclaration
    }
    return false
}
