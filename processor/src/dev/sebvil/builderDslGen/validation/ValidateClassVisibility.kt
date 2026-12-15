package dev.sebvil.builderDslGen.validation

import arrow.core.raise.ExperimentalRaiseAccumulateApi
import arrow.core.raise.RaiseAccumulate
import arrow.core.raise.context.ensureOrAccumulate
import com.google.devtools.ksp.isPrivate
import com.google.devtools.ksp.isProtected
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclaration

@OptIn(ExperimentalRaiseAccumulateApi::class)
context(classDeclaration: KSClassDeclaration, _: RaiseAccumulate<ProcessorError>)
fun validateClassVisibility() {
    val restricted = classDeclaration.restrictedVisibility()
    ensureOrAccumulate(restricted == null) {
        val [owner, modifier] = restricted!!
        val name = classDeclaration.qualifiedName?.asString()
        val message = if (owner == classDeclaration) {
            "Class $name cannot be $modifier."
        } else {
            "Class $name cannot be $modifier because its parent ${owner.qualifiedName?.asString()} is $modifier."
        }
        ProcessorError(
            message = message,
            symbol = classDeclaration
        )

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