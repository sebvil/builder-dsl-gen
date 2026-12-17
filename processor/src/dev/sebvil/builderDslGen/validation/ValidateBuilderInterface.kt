package dev.sebvil.builderDslGen.validation

import arrow.core.raise.ExperimentalRaiseAccumulateApi
import arrow.core.raise.RaiseAccumulate
import arrow.core.raise.context.ensureOrAccumulate
import com.google.devtools.ksp.isAbstract
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.Modifier

const val DEFAULT_INTERFACE_OPTION = "builderDslGen.defaultInterface"

private val ANY_FUNCTIONS = setOf("equals", "hashCode", "toString")

fun builderInterfaceProblem(declaration: KSClassDeclaration): String? {
    val name = declaration.qualifiedName?.asString()
    val abstractMembers = declaration.getAllFunctions()
        .filter { it.isAbstract && it.simpleName.asString() !in ANY_FUNCTIONS }
        .map { it.simpleName.asString() }
        .plus(declaration.getAllProperties().filter { it.isAbstract() }.map { it.simpleName.asString() })
        .toList()
    return when {
        declaration.classKind != ClassKind.INTERFACE -> "$name is not an interface"
        Modifier.SEALED in declaration.modifiers -> "$name is a sealed interface"
        declaration.typeParameters.isNotEmpty() -> "$name has type parameters"
        abstractMembers.isNotEmpty() ->
            "$name has abstract members the generated builder cannot implement: ${abstractMembers.joinToString(", ")}"
        else -> null
    }
}

@OptIn(ExperimentalRaiseAccumulateApi::class)
context(classDeclaration: KSClassDeclaration, _: RaiseAccumulate<ProcessorError>)
fun validateBuilderInterface(globalDefault: KSClassDeclaration?): KSClassDeclaration? {
    val ownDeclared = classDeclaration.builderAnnotation()?.implementsDeclaration()
    val metaDeclared = classDeclaration.metaBuilderUsages().mapNotNull { usage ->
        (usage.annotationType.resolve().declaration as KSClassDeclaration)
            .metaBuilderAnnotation()?.implementsDeclaration()
    }.distinctBy { it.qualifiedName?.asString() }
    ensureOrAccumulate(ownDeclared != null || metaDeclared.size <= 1) {
        ProcessorError(
            message = "${classDeclaration.qualifiedName?.asString()} is annotated with several meta-annotations " +
                    "that declare different 'implements' interfaces (${
                        metaDeclared.joinToString { it.qualifiedName?.asString().orEmpty() }
                    }). Declare 'implements' on a @Builder annotation of the class to choose one.",
            symbol = classDeclaration
        )
    }
    val declared = ownDeclared ?: metaDeclared.singleOrNull()
    if (declared == null) return if (ownDeclared == null && metaDeclared.size > 1) null else globalDefault

    val problem = builderInterfaceProblem(declared)
    ensureOrAccumulate(problem == null) {
        ProcessorError(
            message = "Builder 'implements' of ${classDeclaration.qualifiedName?.asString()} must be a non-sealed, " +
                    "non-generic interface without abstract members, but $problem.",
            symbol = classDeclaration
        )
    }
    return if (problem == null) declared else null
}
