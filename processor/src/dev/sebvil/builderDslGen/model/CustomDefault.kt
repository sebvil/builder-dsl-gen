@file:OptIn(ExperimentalRaiseAccumulateApi::class)

package dev.sebvil.builderDslGen.model

import arrow.core.raise.ExperimentalRaiseAccumulateApi
import arrow.core.raise.RaiseAccumulate
import arrow.core.raise.context.ensure
import arrow.core.raise.context.ensureNotNull
import arrow.core.raise.context.raise
import com.google.devtools.ksp.getAllSuperTypes
import com.google.devtools.ksp.getConstructors
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSAnnotation
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSType
import com.google.devtools.ksp.symbol.KSValueParameter
import com.google.devtools.ksp.symbol.Modifier
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.joinToCode
import com.squareup.kotlinpoet.ksp.toClassName
import com.squareup.kotlinpoet.ksp.toTypeName
import dev.sebvil.builderDslGen.BuilderRequired
import dev.sebvil.builderDslGen.TypeConverter
import dev.sebvil.builderDslGen.validation.ProcessorError
import dev.sebvil.builderDslGen.validation.metaDefaultAnnotation
import dev.sebvil.builderDslGen.validation.metaDefaultDeclaration
import dev.sebvil.builderDslGen.validation.qualifiedAnnotationName

context(_: RaiseAccumulate<ProcessorError>)
internal fun customDefaultType(
    valueParameter: KSValueParameter,
    type: KSType,
    typeName: TypeName,
    annotation: KSAnnotation,
): PropertyType.CustomDefaultType {
    val propertyName = valueParameter.name?.asString()
    val annotationDeclaration = annotation.metaDefaultDeclaration()!!
    val annotationName = annotationDeclaration.simpleName.asString()

    ensure(valueParameter.annotations.none { it.qualifiedAnnotationName() == BuilderRequired::class.qualifiedName }) {
        ProcessorError(
            "Property $propertyName cannot have both @${BuilderRequired::class.simpleName} and the default " +
                    "value annotation @$annotationName.",
            valueParameter,
        )
    }

    val converterType = annotationDeclaration.metaDefaultAnnotation()!!.arguments
        .firstOrNull { it.name?.asString() == "converter" }?.value as? KSType
    val converter = ensureNotNull(converterType?.declaration as? KSClassDeclaration) {
        ProcessorError("The converter of @$annotationName must be a class.", annotationDeclaration)
    }
    val converterName = converter.simpleName.asString()
    ensure(converter.typeParameters.isEmpty()) {
        ProcessorError(
            "Converter $converterName of @$annotationName must not have type parameters.",
            annotationDeclaration,
        )
    }
    ensure(Modifier.PRIVATE !in converter.modifiers && Modifier.PROTECTED !in converter.modifiers) {
        ProcessorError("Converter $converterName of @$annotationName must not be private or protected.", annotationDeclaration)
    }
    val isObject = converter.classKind == ClassKind.OBJECT
    if (!isObject) {
        ensure(
            converter.classKind == ClassKind.CLASS && Modifier.ABSTRACT !in converter.modifiers &&
                    Modifier.SEALED !in converter.modifiers
        ) {
            ProcessorError(
                "Converter $converterName of @$annotationName must be an object or a concrete class.",
                annotationDeclaration,
            )
        }
        ensure(
            converter.getConstructors().any { constructor ->
                Modifier.PRIVATE !in constructor.modifiers && Modifier.PROTECTED !in constructor.modifiers &&
                        constructor.parameters.all { it.hasDefault }
            }
        ) {
            ProcessorError(
                "Converter $converterName of @$annotationName must be an object or have a public constructor " +
                        "that takes no arguments.",
                annotationDeclaration,
            )
        }
    }

    val converterSuperType = ensureNotNull(
        converter.getAllSuperTypes()
            .firstOrNull { it.declaration.qualifiedName?.asString() == TypeConverter::class.qualifiedName }
    ) {
        ProcessorError(
            "Converter $converterName of @$annotationName must implement ${TypeConverter::class.simpleName}.",
            annotationDeclaration,
        )
    }
    val fromType = ensureNotNull(converterSuperType.arguments.getOrNull(0)?.type?.resolve()) {
        ProcessorError("Converter $converterName of @$annotationName has an unresolvable input type.", annotationDeclaration)
    }
    val toType = ensureNotNull(converterSuperType.arguments.getOrNull(1)?.type?.resolve()) {
        ProcessorError("Converter $converterName of @$annotationName has an unresolvable output type.", annotationDeclaration)
    }

    val parameter = ensureNotNull(annotationDeclaration.primaryConstructor?.parameters?.singleOrNull()) {
        ProcessorError("@$annotationName must have exactly one parameter, the value passed to its converter.", annotationDeclaration)
    }
    val parameterType = parameter.type.resolve()
    ensure(fromType.isAssignableFrom(parameterType)) {
        ProcessorError(
            "@$annotationName has a parameter of type ${parameterType.toTypeName()}, but converter $converterName " +
                    "converts from ${fromType.toTypeName()}.",
            valueParameter,
        )
    }
    ensure(type.isAssignableFrom(toType)) {
        ProcessorError(
            "Property $propertyName of type $typeName cannot use @$annotationName, because converter " +
                    "$converterName produces ${toType.toTypeName()}.",
            valueParameter,
        )
    }

    val value = annotation.arguments.firstOrNull()?.value
    val argument = ensureNotNull(annotationValueCode(value, parameterType)) {
        ProcessorError(
            "@$annotationName has a parameter of type ${parameterType.toTypeName()}, which is not supported.",
            annotationDeclaration,
        )
    }

    return PropertyType.CustomDefaultType(
        isNullable = typeName.isNullable,
        typeName = typeName,
        converterClassName = converter.toClassName(),
        converterIsObject = isObject,
        argument = argument,
    )
}

private val ARRAY_FUNCTIONS = mapOf(
    "kotlin.BooleanArray" to "booleanArrayOf",
    "kotlin.ByteArray" to "byteArrayOf",
    "kotlin.ShortArray" to "shortArrayOf",
    "kotlin.IntArray" to "intArrayOf",
    "kotlin.LongArray" to "longArrayOf",
    "kotlin.CharArray" to "charArrayOf",
    "kotlin.FloatArray" to "floatArrayOf",
    "kotlin.DoubleArray" to "doubleArrayOf",
    "kotlin.UByteArray" to "ubyteArrayOf",
    "kotlin.UShortArray" to "ushortArrayOf",
    "kotlin.UIntArray" to "uintArrayOf",
    "kotlin.ULongArray" to "ulongArrayOf",
)

private fun annotationValueCode(value: Any?, type: KSType): CodeBlock? = when (value) {
    is String -> CodeBlock.of("%S", value)
    is Boolean, is Int -> CodeBlock.of("%L", value)
    is Byte -> CodeBlock.of("(%L).toByte()", value)
    is Short -> CodeBlock.of("(%L).toShort()", value)
    is Long -> CodeBlock.of("%LL", value)
    is Char -> CodeBlock.of("Char(%L)", value.code)
    is Float -> when {
        value.isNaN() -> CodeBlock.of("Float.NaN")
        value == Float.POSITIVE_INFINITY -> CodeBlock.of("Float.POSITIVE_INFINITY")
        value == Float.NEGATIVE_INFINITY -> CodeBlock.of("Float.NEGATIVE_INFINITY")
        else -> CodeBlock.of("%Lf", value)
    }

    is Double -> when {
        value.isNaN() -> CodeBlock.of("Double.NaN")
        value == Double.POSITIVE_INFINITY -> CodeBlock.of("Double.POSITIVE_INFINITY")
        value == Double.NEGATIVE_INFINITY -> CodeBlock.of("Double.NEGATIVE_INFINITY")
        else -> CodeBlock.of("%L", value)
    }

    is UByte, is UShort, is UInt, is ULong -> CodeBlock.of("%Lu", value)
    is KSType -> classValueCode(value.declaration)
    is KSClassDeclaration -> classValueCode(value)
    is List<*> -> arrayCode(value, type)
    else -> null
}

private fun classValueCode(declaration: KSDeclaration): CodeBlock? {
    if (declaration !is KSClassDeclaration) return null
    if (declaration.classKind != ClassKind.ENUM_ENTRY) return CodeBlock.of("%T::class", declaration.toClassName())
    val enumClass = declaration.parentDeclaration as? KSClassDeclaration ?: return null
    return CodeBlock.of("%T.%N", enumClass.toClassName(), declaration.simpleName.asString())
}

private fun arrayCode(values: List<*>, type: KSType): CodeBlock? {
    val arrayName = type.declaration.qualifiedName?.asString()
    val elementType = type.arguments.singleOrNull()?.type?.resolve()
    val elements = values.map { annotationValueCode(it, elementType ?: type) ?: return null }.joinToCode()
    val primitiveFunction = ARRAY_FUNCTIONS[arrayName]
    return when {
        primitiveFunction != null -> CodeBlock.of("%L(%L)", primitiveFunction, elements)
        arrayName == "kotlin.Array" && elementType != null ->
            CodeBlock.of("arrayOf<%T>(%L)", elementType.toTypeName(), elements)

        else -> null
    }
}
