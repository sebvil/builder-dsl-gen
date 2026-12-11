package dev.sebvil.builderDslGen

import com.google.devtools.ksp.ApiFeatures
import com.google.devtools.ksp.KspExperimental
import com.google.devtools.ksp.buildApiFeatures
import com.google.devtools.ksp.isAnnotationPresent
import com.google.devtools.ksp.isInternal
import com.google.devtools.ksp.isPrivate
import com.google.devtools.ksp.isProtected
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.Modifier
import com.google.devtools.ksp.symbol.KSDeclaration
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
            val restricted = classDeclaration.restrictedVisibility()
            if (restricted != null) {
                val [owner, modifier] = restricted
                val name = classDeclaration.qualifiedName?.asString()
                logger.error(
                    if (owner == classDeclaration) "Class $name cannot be $modifier."
                    else "Class $name cannot be $modifier because its parent ${owner.qualifiedName?.asString()} is $modifier.",
                    symbol = classDeclaration
                )
                return data
            }
            if (classDeclaration.classKind != ClassKind.CLASS || Modifier.ABSTRACT in classDeclaration.modifiers ||
                Modifier.SEALED in classDeclaration.modifiers
            ) {
                val reason = when {
                    Modifier.SEALED in classDeclaration.modifiers -> "sealed"
                    classDeclaration.classKind == ClassKind.INTERFACE -> "an interface"
                    classDeclaration.classKind == ClassKind.ENUM_CLASS -> "an enum"
                    classDeclaration.classKind == ClassKind.OBJECT -> "an object"
                    classDeclaration.classKind == ClassKind.ANNOTATION_CLASS -> "an annotation"
                    else -> "abstract"
                }
                logger.error(
                    "Class ${classDeclaration.qualifiedName?.asString()} must be a concrete class, but it is $reason.",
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
            val constructorModifier = when {
                primaryConstructor.isPrivate() -> "private"
                primaryConstructor.isProtected() -> "protected"
                else -> null
            }
            if (constructorModifier != null) {
                logger.error(
                    "Class ${classDeclaration.qualifiedName?.asString()}'s primary constructor cannot be $constructorModifier.",
                    symbol = classDeclaration
                )
                return data
            }
            val plainParameters = primaryConstructor.parameters.filter { !it.isVal && !it.isVar }
            if (plainParameters.isNotEmpty()) {
                plainParameters.forEach {
                    logger.error(
                        "Constructor parameter ${it.name?.asString()} must be a val or var.",
                        symbol = it
                    )
                }
                return data
            }
            val processData = primaryConstructor.parameters
                .fold(initial = data) { acc, property ->
                    property.accept(this, acc)
                }
            return processData.copy(
                className = classDeclaration.toClassName(),
                containingFile = classDeclaration.containingFile,
                isInternal = classDeclaration.isEffectivelyInternal() || primaryConstructor.isInternal(),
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
                            (propertyType is PropertyType.EnumType && propertyType.isMandatory) ||
                            (propertyType is PropertyType.ClassType && propertyType.isMandatory),
                    propertyType = propertyType
                )
            )
        }
    }
}


/** First class, from this one outwards, that is private or protected, with the modifier name; null if none is. */
private fun KSClassDeclaration.restrictedVisibility(): Pair<KSClassDeclaration, String>? {
    var current: KSDeclaration? = this
    while (current is KSClassDeclaration) {
        if (current.isPrivate()) return current to "private"
        if (current.isProtected()) return current to "protected"
        current = current.parentDeclaration
    }
    return null
}

/** Whether this class, or any class containing it, is internal. */
private fun KSClassDeclaration.isEffectivelyInternal(): Boolean {
    var current: KSDeclaration? = this
    while (current is KSClassDeclaration) {
        if (current.isInternal()) return true
        current = current.parentDeclaration
    }
    return false
}
