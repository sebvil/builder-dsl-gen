package dev.sebvil.builderDslGen.validation

import com.google.devtools.ksp.symbol.KSAnnotation
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSType
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.MetaBuilder
import dev.sebvil.builderDslGen.MetaDefault

private val NOTHING_TYPE_NAMES = setOf("kotlin.Nothing", "java.lang.Void")

fun KSAnnotation.qualifiedAnnotationName(): String? =
    annotationType.resolve().declaration.qualifiedName?.asString()

fun KSClassDeclaration.builderAnnotation(): KSAnnotation? =
    annotations.firstOrNull { it.qualifiedAnnotationName() == Builder::class.qualifiedName }

fun KSClassDeclaration.metaBuilderAnnotation(): KSAnnotation? =
    annotations.firstOrNull { it.qualifiedAnnotationName() == MetaBuilder::class.qualifiedName }

fun KSClassDeclaration.metaBuilderUsages(): List<KSAnnotation> =
    annotations.filter { usage ->
        (usage.annotationType.resolve().declaration as? KSClassDeclaration)?.metaBuilderAnnotation() != null
    }.toList()

fun KSClassDeclaration.isBuilderAnnotated(): Boolean =
    builderAnnotation() != null || metaBuilderUsages().isNotEmpty()

fun KSAnnotation.implementsDeclaration(): KSClassDeclaration? {
    val declaration = (arguments.firstOrNull { it.name?.asString() == "implements" }?.value as? KSType)
        ?.declaration as? KSClassDeclaration
    return declaration?.takeIf { it.qualifiedName?.asString() !in NOTHING_TYPE_NAMES }
}

fun KSClassDeclaration.metaDefaultAnnotation(): KSAnnotation? =
    annotations.firstOrNull { it.qualifiedAnnotationName() == MetaDefault::class.qualifiedName }

fun KSAnnotation.metaDefaultDeclaration(): KSClassDeclaration? =
    (annotationType.resolve().declaration as? KSClassDeclaration)?.takeIf { it.metaDefaultAnnotation() != null }
