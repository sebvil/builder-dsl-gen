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
import com.google.devtools.ksp.symbol.KSFile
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
import dev.sebvil.builderDslGen.validation.builderAnnotation
import dev.sebvil.builderDslGen.validation.metaBuilderUsages
import dev.sebvil.builderDslGen.validation.validateAndGetConstructor
import dev.sebvil.builderDslGen.validation.DEFAULT_INTERFACE_OPTION
import dev.sebvil.builderDslGen.validation.builderInterfaceProblem
import dev.sebvil.builderDslGen.validation.validateBuilderInterface
import dev.sebvil.builderDslGen.validation.validateClassType
import dev.sebvil.builderDslGen.validation.validateClassVisibility

class BuilderDslProcessor(
    val codeGenerator: CodeGenerator,
    val logger: KSPLogger,
    val options: Map<String, String> = emptyMap(),
) : SymbolProcessor {
    private var globalDefaultInterface: KSClassDeclaration? = null
    private var deferredMetaCandidates: List<KSClassDeclaration> = emptyList()

    private fun findMetaAnnotationMisuse(resolver: Resolver): List<KSAnnotated> =
        resolver.getSymbolsWithAnnotation(MetaBuilder::class.java.canonicalName!!)
            .filterIsInstance<KSClassDeclaration>()
            .flatMap { meta -> resolver.getSymbolsWithAnnotation(meta.qualifiedName!!.asString()) }
            .filter { it !is KSClassDeclaration }
            .toList()

    override val apiFeatures: ApiFeatures = buildApiFeatures {
        enableBackingFields = true
        enableContextParameters = true
    }

    private fun resolveGlobalDefaultInterface(resolver: Resolver): KSClassDeclaration? {
        val name = options[DEFAULT_INTERFACE_OPTION]?.takeIf { it.isNotBlank() } ?: return null
        val declaration = resolver.getClassDeclarationByName(resolver.getKSNameFromString(name))
        if (declaration == null) {
            logger.error("KSP option $DEFAULT_INTERFACE_OPTION: interface $name could not be found.")
            return null
        }
        val problem = builderInterfaceProblem(declaration)
        if (problem != null) {
            logger.error("KSP option $DEFAULT_INTERFACE_OPTION must be a non-sealed, non-generic interface without abstract members, but $problem.")
            return null
        }
        return declaration
    }

    override fun process(resolver: Resolver): List<KSAnnotated> {
        globalDefaultInterface = resolveGlobalDefaultInterface(resolver)
        val metaMisuse = findMetaAnnotationMisuse(resolver)
        metaMisuse.forEach { logger.error("Annotations marked with @MetaBuilder can only be applied to classes.", it) }
        val candidates = buildList {
            addAll(resolver.getSymbolsWithAnnotation(Builder::class.java.canonicalName!!).toList())
            addAll(resolver.getNewFiles().flatMap { it.allClasses() }.filter { it.metaBuilderUsages().isNotEmpty() })
            addAll(this@BuilderDslProcessor.deferredMetaCandidates)
        }.filterIsInstance<KSClassDeclaration>()
            .distinctBy { it.qualifiedName?.asString() ?: it.toString() }
        val [valid, invalid] = candidates.partition {
            it.validate(apiFeatures = apiFeatures)
        }
        deferredMetaCandidates = invalid.filter { it.builderAnnotation() == null }
        valid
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
                var builderInterface: KSClassDeclaration? = null
                val primaryConstructor = accumulate {
                    context(classDeclaration) {
                        validateClassVisibility()
                        validateClassType()
                        builderInterface = validateBuilderInterface(globalDefaultInterface)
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
                                builderInterface = builderInterface?.toClassName(),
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
                        isRequired = valueParameter.isAnnotationPresent(BuilderRequired::class) ||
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

private fun KSFile.allClasses(): Sequence<KSClassDeclaration> {
    fun KSDeclaration.expand(): Sequence<KSClassDeclaration> = when (this) {
        is KSClassDeclaration -> sequenceOf(this) + declarations.flatMap { it.expand() }
        else -> emptySequence()
    }
    return declarations.flatMap { it.expand() }
}

private fun KSClassDeclaration.isEffectivelyInternal(): Boolean {
    var current: KSDeclaration? = this
    while (current is KSClassDeclaration) {
        if (current.isInternal()) return true
        current = current.parentDeclaration
    }
    return false
}
