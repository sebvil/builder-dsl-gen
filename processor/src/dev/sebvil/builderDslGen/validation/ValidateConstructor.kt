package dev.sebvil.builderDslGen.validation

import arrow.core.raise.ExperimentalRaiseAccumulateApi
import arrow.core.raise.RaiseAccumulate
import arrow.core.raise.context.ensureNotNull
import arrow.core.raise.context.ensureOrAccumulate
import com.google.devtools.ksp.isPrivate
import com.google.devtools.ksp.isProtected
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSFunctionDeclaration


@OptIn(ExperimentalRaiseAccumulateApi::class)
context(classDeclaration: KSClassDeclaration, _: RaiseAccumulate<ProcessorError>)
fun validateAndGetConstructor(): KSFunctionDeclaration {
    val primaryConstructor = classDeclaration.primaryConstructor
    ensureNotNull(primaryConstructor) {
        ProcessorError(
            message = "Class ${classDeclaration.qualifiedName?.asString()} must have a primary constructor.",
            symbol = classDeclaration
        )
    }

    ensureOrAccumulate(primaryConstructor.parameters.isNotEmpty()) {
        ProcessorError(
            message = "Class ${classDeclaration.qualifiedName?.asString()} must have a non-empty primary constructor.",
            symbol = classDeclaration
        )
    }


    val constructorModifier = when {
        primaryConstructor.isPrivate() -> "private"
        primaryConstructor.isProtected() -> "protected"
        else -> null
    }
    ensureOrAccumulate(constructorModifier == null) {
        ProcessorError(
            "Class ${classDeclaration.qualifiedName?.asString()}'s primary constructor cannot be $constructorModifier.",
            symbol = classDeclaration
        )
    }
    primaryConstructor.parameters.forEach {
        ensureOrAccumulate(it.isVal || it.isVar) {
            ProcessorError(
                "Constructor parameter ${it.name?.asString()} must be a val or var.",
                symbol = it
            )
        }
    }
    return primaryConstructor
}
