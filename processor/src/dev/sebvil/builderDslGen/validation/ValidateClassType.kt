package dev.sebvil.builderDslGen.validation

import arrow.core.raise.ExperimentalRaiseAccumulateApi
import arrow.core.raise.RaiseAccumulate
import arrow.core.raise.context.ensureOrAccumulate
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.Modifier


@OptIn(ExperimentalRaiseAccumulateApi::class)
context(classDeclaration: KSClassDeclaration, _: RaiseAccumulate<ProcessorError>)
fun validateClassType() {
    ensureOrAccumulate(
        classDeclaration.classKind == ClassKind.CLASS
                && Modifier.ABSTRACT !in classDeclaration.modifiers
                && Modifier.SEALED !in classDeclaration.modifiers
    ) {
        val reason = when {
            Modifier.SEALED in classDeclaration.modifiers -> "sealed"
            classDeclaration.classKind == ClassKind.INTERFACE -> "an interface"
            classDeclaration.classKind == ClassKind.ENUM_CLASS -> "an enum"
            classDeclaration.classKind == ClassKind.OBJECT -> "an object"
            classDeclaration.classKind == ClassKind.ANNOTATION_CLASS -> "an annotation"
            else -> "abstract"
        }
        ProcessorError(
            message = "Class ${classDeclaration.qualifiedName?.asString()} must be a concrete class, but it is $reason.",
            symbol = classDeclaration
        )
    }
}