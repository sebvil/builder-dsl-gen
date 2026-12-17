@file:OptIn(ExperimentalRaiseAccumulateApi::class)

package dev.sebvil.builderDslGen.model

import arrow.core.raise.ExperimentalRaiseAccumulateApi
import arrow.core.raise.RaiseAccumulate
import arrow.core.raise.context.accumulating
import arrow.core.raise.context.ensure
import arrow.core.raise.context.ensureNotNull
import arrow.core.raise.context.ensureOrAccumulate
import arrow.core.raise.context.raise
import com.google.devtools.ksp.KspExperimental
import com.google.devtools.ksp.isAnnotationPresent
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSAnnotation
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSType
import com.google.devtools.ksp.symbol.KSTypeParameter
import com.google.devtools.ksp.symbol.KSValueParameter
import com.google.devtools.ksp.symbol.Variance
import dev.sebvil.builderDslGen.validation.isBuilderAnnotated
import dev.sebvil.builderDslGen.validation.metaDefaultAnnotation
import dev.sebvil.builderDslGen.validation.metaDefaultDeclaration
import com.squareup.kotlinpoet.ANY
import com.squareup.kotlinpoet.BOOLEAN
import com.squareup.kotlinpoet.BYTE
import com.squareup.kotlinpoet.CHAR
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.DOUBLE
import com.squareup.kotlinpoet.FLOAT
import com.squareup.kotlinpoet.INT
import com.squareup.kotlinpoet.LONG
import com.squareup.kotlinpoet.MUTABLE_COLLECTION
import com.squareup.kotlinpoet.MUTABLE_ITERABLE
import com.squareup.kotlinpoet.MUTABLE_LIST
import com.squareup.kotlinpoet.MUTABLE_MAP
import com.squareup.kotlinpoet.MUTABLE_SET
import com.squareup.kotlinpoet.ParameterizedTypeName
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.SHORT
import com.squareup.kotlinpoet.STAR
import com.squareup.kotlinpoet.STRING
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.TypeVariableName
import com.squareup.kotlinpoet.U_BYTE
import com.squareup.kotlinpoet.U_INT
import com.squareup.kotlinpoet.U_LONG
import com.squareup.kotlinpoet.U_SHORT
import com.squareup.kotlinpoet.WildcardTypeName
import com.squareup.kotlinpoet.ksp.toClassName
import com.squareup.kotlinpoet.ksp.toTypeName
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.DefaultBoolean
import dev.sebvil.builderDslGen.DefaultByte
import dev.sebvil.builderDslGen.DefaultChar
import dev.sebvil.builderDslGen.DefaultDouble
import dev.sebvil.builderDslGen.DefaultEnum
import dev.sebvil.builderDslGen.DefaultFloat
import dev.sebvil.builderDslGen.DefaultInt
import dev.sebvil.builderDslGen.DefaultLong
import dev.sebvil.builderDslGen.DefaultShort
import dev.sebvil.builderDslGen.DefaultString
import dev.sebvil.builderDslGen.DefaultUByte
import dev.sebvil.builderDslGen.DefaultUInt
import dev.sebvil.builderDslGen.DefaultULong
import dev.sebvil.builderDslGen.DefaultUShort
import dev.sebvil.builderDslGen.BuilderRequired
import dev.sebvil.builderDslGen.validation.ProcessorError
import kotlin.reflect.KClass
import com.squareup.kotlinpoet.COLLECTION as KP_COLLECTION
import com.squareup.kotlinpoet.ITERABLE as KP_ITERABLE
import com.squareup.kotlinpoet.LIST as KP_LIST
import com.squareup.kotlinpoet.MAP as KP_MAP
import com.squareup.kotlinpoet.SET as KP_SET

sealed interface PropertyType {

    val isNullable: Boolean
    val typeName: TypeName

    sealed interface Primitive<T : Any> : PropertyType {
        val default: T?
        val nonNullableDefault: T
    }

    data class BooleanType(
        override val isNullable: Boolean,
        override val default: Boolean?,
        override val typeName: TypeName
    ) : Primitive<Boolean> {
        override val nonNullableDefault: Boolean = false
    }

    data class ByteType(
        override val isNullable: Boolean,
        override val default: Byte?,
        override val typeName: TypeName
    ) : Primitive<Byte> {
        override val nonNullableDefault: Byte = 0
    }

    data class ShortType(
        override val isNullable: Boolean,
        override val default: Short?,
        override val typeName: TypeName
    ) : Primitive<Short> {
        override val nonNullableDefault: Short = 0
    }

    data class IntType(override val isNullable: Boolean, override val default: Int?, override val typeName: TypeName) :
        Primitive<Int> {
        override val nonNullableDefault: Int = 0
    }

    data class LongType(
        override val isNullable: Boolean,
        override val default: Long?,
        override val typeName: TypeName
    ) : Primitive<Long> {
        override val nonNullableDefault: Long = 0
    }

    data class CharType(
        override val isNullable: Boolean,
        override val default: Char?,
        override val typeName: TypeName
    ) : Primitive<Char> {
        override val nonNullableDefault: Char = Char(0)
    }

    data class FloatType(
        override val isNullable: Boolean,
        override val default: Float?,
        override val typeName: TypeName
    ) : Primitive<Float> {
        override val nonNullableDefault: Float = 0.0f
    }

    data class DoubleType(
        override val isNullable: Boolean,
        override val default: Double?,
        override val typeName: TypeName
    ) : Primitive<Double> {
        override val nonNullableDefault: Double = 0.0
    }

    data class StringType(
        override val isNullable: Boolean,
        override val default: String?,
        override val typeName: TypeName
    ) : Primitive<String> {
        override val nonNullableDefault: String = ""
    }

    data class UByteType(
        override val isNullable: Boolean,
        override val default: UByte?,
        override val typeName: TypeName
    ) : Primitive<UByte> {
        override val nonNullableDefault: UByte = 0u
    }

    data class UShortType(
        override val isNullable: Boolean,
        override val default: UShort?,
        override val typeName: TypeName
    ) : Primitive<UShort> {
        override val nonNullableDefault: UShort = 0u
    }

    data class UIntType(
        override val isNullable: Boolean,
        override val default: UInt?,
        override val typeName: TypeName
    ) : Primitive<UInt> {
        override val nonNullableDefault: UInt = 0u
    }

    data class ULongType(
        override val isNullable: Boolean,
        override val default: ULong?,
        override val typeName: TypeName
    ) : Primitive<ULong> {
        override val nonNullableDefault: ULong = 0u
    }

    /**
     * An enum class. [typeName] is the type as declared on the constructor parameter; [enumClassName] is the
     * non-null enum class, and [default] is the name of the entry given by [DefaultEnum].
     */
    data class EnumType(
        override val isNullable: Boolean,
        override val typeName: TypeName,
        val enumClassName: ClassName,
        val default: String?,
    ) : PropertyType {
        /** A non-null enum has no natural default, so without [DefaultEnum] the builder must be given one. */
        val isMandatory: Boolean
            get() = !isNullable && default == null
    }

    /**
     * Any other class, such as one from a third-party library, that has no builder of its own. It is held as the
     * class itself: a non-null one has no natural default so the builder must be given one, and a nullable one
     * defaults to null.
     */
    data class ClassType(
        override val isNullable: Boolean,
        override val typeName: TypeName,
    ) : PropertyType {
        val isMandatory: Boolean
            get() = !isNullable
    }

    /**
     * A property whose default comes from a custom default annotation: the annotation's value is passed to the
     * [converterClassName] converter, which is an object if [converterIsObject] and is otherwise constructed with no
     * arguments. [argument] is the annotation's value as code.
     */
    data class CustomDefaultType(
        override val isNullable: Boolean,
        override val typeName: TypeName,
        val converterClassName: ClassName,
        val converterIsObject: Boolean,
        val argument: CodeBlock,
    ) : PropertyType

    /**
     * A Kotlin standard library collection ([kind]). [typeName] is the type as declared on the constructor
     * parameter; [isMutable] is true when it was declared as one of the `Mutable*` types.
     */
    data class CollectionType(
        override val isNullable: Boolean,
        override val typeName: TypeName,
        val kind: CollectionKind,
        val isMutable: Boolean,
        val varargToArrayFunction: String? = null,
        val elementBuilder: BuilderType? = null,
    ) : PropertyType {
        private val typeArguments: List<TypeName>
            get() = (typeName as ParameterizedTypeName).typeArguments

        val mapKeyType: TypeName
            get() = typeArguments[0].withoutProjection()

        val mapValueType: TypeName
            get() = typeArguments[1].withoutProjection()

        val builderTypeName: TypeName
            get() {
                val arguments = typeArguments.map { it.withoutProjection() }
                return if (isMutable) kind.mutableClass.parameterizedBy(arguments).copy(nullable = isNullable)
                else kind.builderClass.parameterizedBy(arguments).copy(nullable = isNullable)
            }

        /** Whether an `in` or star projection means elements read from the collection have a wider type. */
        val hasConsumerProjection: Boolean
            get() = typeArguments.any { it is WildcardTypeName && (it.inTypes.isNotEmpty() || it == STAR) }
    }

    /**
     * A class annotated with [Builder]. [typeName] is the type as declared on the constructor parameter;
     * [builderClassName] is the builder generated for that class.
     */
    data class BuilderType(
        override val isNullable: Boolean,
        override val typeName: TypeName,
        val builderClassName: ClassName,
        /** Whether the nested class has any required properties. */
        val hasRequiredProperties: Boolean,
        /** Parameters of the nested builder's constructor that have no default, so must always be passed. */
        val mandatoryParameters: List<Pair<String, TypeName>>,
        /** Type arguments the nested class is used with, which its builder is parameterized by. */
        val builderTypeArguments: List<TypeName> = emptyList(),
    ) : PropertyType {
        /** The non-null nested builder type, with its type arguments if the nested class is generic. */
        val parameterizedBuilderName: TypeName
            get() = if (builderTypeArguments.isEmpty()) builderClassName
            else builderClassName.parameterizedBy(builderTypeArguments)

        /** A non-null class with required properties can't be defaulted, so the parent builder must be given one. */
        val isMandatory: Boolean
            get() = !isNullable && hasRequiredProperties

        /** Type of the builder property: the nested class's builder. */
        val builderTypeName: TypeName
            get() = parameterizedBuilderName.copy(nullable = isNullable)

        val blockBuilderName: TypeName
            get() {
                val name = if (hasRequiredProperties) getNestedBuilderClassName(builderClassName) else builderClassName
                return if (builderTypeArguments.isEmpty()) name else name.parameterizedBy(builderTypeArguments)
            }
    }
}

private fun TypeName.withoutProjection(): TypeName = when {
    this !is WildcardTypeName -> this
    inTypes.isNotEmpty() -> inTypes.single()
    else -> outTypes.single()
}

/** The supported Kotlin stdlib collection types, with the stdlib functions used to convert between them. */
enum class CollectionKind(
    val immutableClass: ClassName,
    val mutableClass: ClassName,
    /** Mutable type held by the builder when the declared type is not mutable. */
    val builderClass: ClassName,
    val newMutableFunction: String,
    val toMutableFunction: String,
    val toImmutableFunction: String,
) {
    LIST(KP_LIST, MUTABLE_LIST, MUTABLE_LIST, "mutableListOf", "toMutableList", "toList"),
    SET(KP_SET, MUTABLE_SET, MUTABLE_SET, "mutableSetOf", "toMutableSet", "toSet"),
    MAP(KP_MAP, MUTABLE_MAP, MUTABLE_MAP, "mutableMapOf", "toMutableMap", "toMap"),
    COLLECTION(KP_COLLECTION, MUTABLE_COLLECTION, MUTABLE_COLLECTION, "mutableListOf", "toMutableList", "toList"),

    // MutableIterable cannot be added to, so a non-mutable Iterable is held as a MutableList.
    ITERABLE(KP_ITERABLE, MUTABLE_ITERABLE, MUTABLE_LIST, "mutableListOf", "toMutableList", "toList");
}

private val COLLECTION_KINDS: Map<ClassName, Pair<CollectionKind, Boolean>> =
    CollectionKind.entries.flatMap {
        listOf(it.immutableClass to (it to false), it.mutableClass to (it to true))
    }.toMap()

private fun collectionTypeOrNull(typeName: TypeName): PropertyType.CollectionType? {
    if (typeName !is ParameterizedTypeName) return null
    val [kind, isMutable] = COLLECTION_KINDS[typeName.rawType] ?: return null
    return PropertyType.CollectionType(
        isNullable = typeName.isNullable,
        typeName = typeName,
        kind = kind,
        isMutable = isMutable,
    )
}

private fun PropertyType.CollectionType.withElementBuilder(type: KSType): PropertyType.CollectionType {
    if (kind == CollectionKind.MAP) {
        val valueType = type.arguments.getOrNull(1)?.type?.resolve() ?: return this
        if (valueType.isMarkedNullable) return this
        val valueName = (typeName as ParameterizedTypeName).typeArguments[1].withoutProjection()
        return copy(elementBuilder = builderTypeOrNull(valueType, valueName))
    }
    if (isMutable && kind == CollectionKind.ITERABLE) return this
    val elementType = type.arguments.singleOrNull()?.type?.resolve() ?: return this
    if (elementType.isMarkedNullable) return this
    val elementName = (typeName as ParameterizedTypeName).typeArguments.single().withoutProjection()
    return copy(elementBuilder = builderTypeOrNull(elementType, elementName))
}

private val PRIMITIVE_ARRAYS: Map<ClassName, Pair<TypeName, String>> = mapOf(
    ClassName("kotlin", "BooleanArray") to (BOOLEAN to "toBooleanArray"),
    ClassName("kotlin", "ByteArray") to (BYTE to "toByteArray"),
    ClassName("kotlin", "ShortArray") to (SHORT to "toShortArray"),
    ClassName("kotlin", "IntArray") to (INT to "toIntArray"),
    ClassName("kotlin", "LongArray") to (LONG to "toLongArray"),
    ClassName("kotlin", "CharArray") to (CHAR to "toCharArray"),
    ClassName("kotlin", "FloatArray") to (FLOAT to "toFloatArray"),
    ClassName("kotlin", "DoubleArray") to (DOUBLE to "toDoubleArray"),
    ClassName("kotlin", "UByteArray") to (U_BYTE to "toUByteArray"),
    ClassName("kotlin", "UShortArray") to (U_SHORT to "toUShortArray"),
    ClassName("kotlin", "UIntArray") to (U_INT to "toUIntArray"),
    ClassName("kotlin", "ULongArray") to (U_LONG to "toULongArray"),
)

/**
 * A `vararg` parameter, which the builder holds as a (mutable) list of its elements. KSP may report the parameter's
 * type as either the element type or the array type, so both are handled.
 */
context(_: RaiseAccumulate<ProcessorError>)
private fun varargTypeOrNull(valueParameter: KSValueParameter, typeName: TypeName): PropertyType.CollectionType {
    val raw = (typeName as? ParameterizedTypeName)?.rawType ?: (typeName as? ClassName)
    val primitive = PRIMITIVE_ARRAYS[raw]
    val array = raw == ClassName("kotlin", "Array") && typeName is ParameterizedTypeName
    val element: TypeName
    val toArray: String
    when {
        primitive != null -> {
            element = primitive.first
            toArray = primitive.second
        }

        array -> {
            element = typeName.typeArguments.single().withoutProjection()
            toArray = "toTypedArray"
        }

        else -> {
            element = typeName
            toArray = PRIMITIVE_ARRAYS.values.firstOrNull { it.first == typeName }?.second ?: "toTypedArray"
        }
    }
    ensure(toArray != "toTypedArray" || element !is TypeVariableName) {
        ProcessorError(
            message = "Property ${valueParameter.name?.asString()} is a vararg of a type parameter, which is not supported.",
            symbol = valueParameter
        )
    }
    return PropertyType.CollectionType(
        isNullable = false,
        typeName = KP_LIST.parameterizedBy(element),
        kind = CollectionKind.LIST,
        isMutable = false,
        varargToArrayFunction = toArray,
        elementBuilder = varargElementBuilder(valueParameter, element),
    )
}

private fun varargElementBuilder(valueParameter: KSValueParameter, element: TypeName): PropertyType.BuilderType? {
    val type = valueParameter.type.resolve()
    val isArray = type.declaration.qualifiedName?.asString() == "kotlin.Array"
    val elementType = if (isArray) type.arguments.singleOrNull()?.type?.resolve() ?: return null else type
    if (elementType.isMarkedNullable) return null
    return builderTypeOrNull(elementType, element)
}

private fun KSType.enumClassOrNull(): KSClassDeclaration? =
    (declaration as? KSClassDeclaration)?.takeIf { it.classKind == ClassKind.ENUM_CLASS }

private fun KSClassDeclaration.enumEntryNames(): List<String> =
    declarations
        .filterIsInstance<KSClassDeclaration>()
        .filter { it.classKind == ClassKind.ENUM_ENTRY }
        .map { it.simpleName.asString() }
        .toList()

fun getNestedBuilderClassName(builderClassName: ClassName): ClassName =
    ClassName(builderClassName.packageName, builderClassName.simpleName.removeSuffix("Builder") + "NestedBuilder")

/** Name of the builder generated for [className]. */
fun getBuilderClassName(className: ClassName): ClassName =
    ClassName(className.packageName, "${className.simpleName}Builder")

private fun builderTypeOrNull(type: KSType, typeName: TypeName): PropertyType.BuilderType? {
    val declaration = type.builderClassOrNull() ?: return null
    val typeArguments = (typeName as? ParameterizedTypeName)?.typeArguments.orEmpty()
    val substitutions = declaration.typeParameters.map { it.name.asString() }.zip(typeArguments).toMap()
    return PropertyType.BuilderType(
        isNullable = typeName.isNullable,
        typeName = typeName,
        builderClassName = getBuilderClassName(declaration.toClassName()),
        hasRequiredProperties = declaration.hasRequiredProperties(),
        mandatoryParameters = declaration.constructorParameters()
            .filter { it.isMandatoryParameter(declaration) }
            .map { it.name!!.asString() to it.type.resolve().toTypeName().substitute(substitutions) },
        builderTypeArguments = typeArguments,
    )
}

private fun classTypeOrNull(type: KSType, typeName: TypeName): PropertyType.ClassType? {
    if (type.declaration !is KSClassDeclaration && typeName !is TypeVariableName) return null
    return PropertyType.ClassType(isNullable = typeName.isNullable, typeName = typeName)
}

private fun KSType.builderClassOrNull(): KSClassDeclaration? {
    if (arguments.any { it.variance != Variance.INVARIANT }) return null
    return (declaration as? KSClassDeclaration)?.takeIf { it.isBuilderAnnotated() }
}

private fun TypeName.substitute(substitutions: Map<String, TypeName>): TypeName {
    if (substitutions.isEmpty()) return this
    return when (this) {
        is TypeVariableName -> substitutions[name]?.copy(nullable = isNullable || substitutions[name]!!.isNullable)
            ?: this

        is ParameterizedTypeName ->
            rawType.parameterizedBy(typeArguments.map { it.substitute(substitutions) }).copy(nullable = isNullable)

        is WildcardTypeName -> when {
            inTypes.isNotEmpty() -> WildcardTypeName.consumerOf(inTypes.single().substitute(substitutions))
            outTypes.singleOrNull() == ANY.copy(nullable = true) -> this
            else -> WildcardTypeName.producerOf(outTypes.single().substitute(substitutions))
        }

        else -> this
    }
}

private fun KSClassDeclaration.constructorParameters(): List<KSValueParameter> =
    primaryConstructor?.parameters.orEmpty()

@OptIn(KspExperimental::class)
private fun KSClassDeclaration.hasRequiredProperties(visited: Set<KSClassDeclaration> = emptySet()): Boolean =
    constructorParameters().any {
        it.isAnnotationPresent(BuilderRequired::class) || it.isMandatoryEnum() || it.isMandatoryClass(visited + this) ||
                it.isMandatoryPlainClass()
    }

@OptIn(KspExperimental::class)
private fun KSValueParameter.isMandatoryParameter(owner: KSClassDeclaration): Boolean {
    if (isDeferredBuilder(owner)) return false
    if (isMandatoryEnum() || isMandatoryPlainClass()) return true
    if (!isAnnotationPresent(BuilderRequired::class)) return false
    if (hasDefaultValueAnnotation()) return false
    val type = type.resolve()
    val typeName = type.toTypeName()
    return typeName.copy(nullable = false) in PRIMITIVE_SPECS ||
            collectionTypeOrNull(typeName) != null ||
            type.enumClassOrNull() != null ||
            type.builderClassOrNull() != null ||
            type.declaration is KSClassDeclaration ||
            type.declaration is KSTypeParameter
}

@OptIn(KspExperimental::class)
private fun KSValueParameter.isDeferredBuilder(owner: KSClassDeclaration): Boolean {
    val type = type.resolve()
    if (type.isMarkedNullable) return false
    val declaration = type.builderClassOrNull() ?: return false
    return isAnnotationPresent(BuilderRequired::class) ||
            (declaration != owner && declaration.hasRequiredProperties(setOf(owner)))
}

private fun KSValueParameter.hasDefaultValueAnnotation(): Boolean =
    annotations.any { it.isDefaultValueAnnotation() }

private fun KSAnnotation.isDefaultValueAnnotation(): Boolean =
    qualifiedName() in DEFAULT_VALUE_ANNOTATION_NAMES || metaDefaultDeclaration() != null

private fun KSValueParameter.isMandatoryEnum(): Boolean {
    val type = type.resolve()
    return !type.isMarkedNullable && type.enumClassOrNull() != null && !hasDefaultValueAnnotation()
}

private fun KSValueParameter.isMandatoryPlainClass(): Boolean {
    val type = type.resolve()
    if (type.isMarkedNullable || hasDefaultValueAnnotation()) return false
    val typeName = type.toTypeName()
    if (type.declaration is KSTypeParameter) return true
    return type.declaration is KSClassDeclaration &&
            typeName.copy(nullable = false) !in PRIMITIVE_SPECS &&
            collectionTypeOrNull(typeName) == null &&
            type.enumClassOrNull() == null &&
            type.builderClassOrNull() == null
}

private fun KSValueParameter.isMandatoryClass(visited: Set<KSClassDeclaration>): Boolean {
    val type = type.resolve()
    if (type.isMarkedNullable) return false
    val declaration = type.builderClassOrNull() ?: return false
    return declaration !in visited && declaration.hasRequiredProperties(visited)
}

/**
 * Maps a primitive Kotlin type to the only default-value annotation allowed on it and a factory that builds the
 * matching [PropertyType] from the (nullable) raw annotation argument.
 */
private class PrimitiveSpec(
    val annotation: KClass<out Annotation>,
    val create: (isNullable: Boolean, rawDefault: Any?, typeName: TypeName) -> PropertyType,
)

private val PRIMITIVE_SPECS: Map<TypeName, PrimitiveSpec> = mapOf(
    BOOLEAN to PrimitiveSpec(DefaultBoolean::class) { n, v, typeName ->
        PropertyType.BooleanType(
            isNullable = n,
            default = v as? Boolean,
            typeName = typeName
        )
    },
    BYTE to PrimitiveSpec(DefaultByte::class) { n, v, typeName ->
        PropertyType.ByteType(
            isNullable = n,
            default = v as? Byte,
            typeName = typeName
        )
    },
    SHORT to PrimitiveSpec(DefaultShort::class) { n, v, typeName ->
        PropertyType.ShortType(
            isNullable = n,
            default = v as? Short,
            typeName = typeName
        )
    },
    INT to PrimitiveSpec(DefaultInt::class) { n, v, typeName ->
        PropertyType.IntType(
            isNullable = n,
            default = v as? Int,
            typeName = typeName
        )
    },
    LONG to PrimitiveSpec(DefaultLong::class) { n, v, typeName ->
        PropertyType.LongType(
            isNullable = n,
            default = v as? Long,
            typeName = typeName
        )
    },
    CHAR to PrimitiveSpec(DefaultChar::class) { n, v, typeName ->
        PropertyType.CharType(
            isNullable = n,
            default = v as? Char,
            typeName = typeName
        )
    },
    FLOAT to PrimitiveSpec(DefaultFloat::class) { n, v, typeName ->
        PropertyType.FloatType(
            isNullable = n,
            default = v as? Float,
            typeName = typeName
        )
    },
    DOUBLE to PrimitiveSpec(DefaultDouble::class) { n, v, typeName ->
        PropertyType.DoubleType(
            isNullable = n,
            default = v as? Double,
            typeName = typeName
        )
    },
    STRING to PrimitiveSpec(DefaultString::class) { n, v, typeName ->
        PropertyType.StringType(
            isNullable = n,
            default = v as? String,
            typeName = typeName
        )
    },
    U_BYTE to PrimitiveSpec(DefaultUByte::class) { n, v, typeName ->
        PropertyType.UByteType(
            isNullable = n,
            default = v as? UByte,
            typeName = typeName
        )
    },
    U_SHORT to PrimitiveSpec(DefaultUShort::class) { n, v, typeName ->
        PropertyType.UShortType(
            isNullable = n,
            default = v as? UShort,
            typeName = typeName
        )
    },
    U_INT to PrimitiveSpec(DefaultUInt::class) { n, v, typeName ->
        PropertyType.UIntType(
            isNullable = n,
            default = v as? UInt,
            typeName = typeName
        )
    },
    U_LONG to PrimitiveSpec(DefaultULong::class) { n, v, typeName ->
        PropertyType.ULongType(
            isNullable = n,
            default = v as? ULong,
            typeName = typeName
        )
    },
)

private val DEFAULT_VALUE_ANNOTATION_NAMES: Set<String> =
    (PRIMITIVE_SPECS.values.map { it.annotation } + DefaultEnum::class).mapNotNull { it.qualifiedName }.toSet()

context(_: RaiseAccumulate<ProcessorError>)
companion fun PropertyType.fromKSValueParameter(valueParameter: KSValueParameter): PropertyType {
    val propertyName = valueParameter.name?.asString()
    val type = valueParameter.type.resolve()
    val typeName = type.toTypeName()

    val defaultAnnotations = valueParameter.annotations
        .filter { it.isDefaultValueAnnotation() }
        .toList()

    ensure(defaultAnnotations.size <= 1) {
        ProcessorError(
            "Property $propertyName has more than one default value annotation.",
            symbol = valueParameter
        )
    }
    val defaultAnnotation = defaultAnnotations.firstOrNull()
    if (valueParameter.isVararg) {
        ensure(defaultAnnotation == null) {
            ProcessorError(
                message = "Property $propertyName of type $typeName does not support default value annotations.",
                symbol = valueParameter
            )
        }
        return varargTypeOrNull(valueParameter, typeName)
    }
    if (defaultAnnotation != null && defaultAnnotation.metaDefaultDeclaration() != null) {
        ensure(collectionTypeOrNull(typeName) == null && builderTypeOrNull(type, typeName) == null) {
            ProcessorError(
                message = "Property $propertyName of type $typeName does not support default value annotations.",
                symbol = valueParameter
            )
        }
        return customDefaultType(valueParameter, type, typeName, defaultAnnotation)
    }
    val enumClass = type.enumClassOrNull()
    if (enumClass != null) return enumType(valueParameter, enumClass, typeName, defaultAnnotation)

    val spec = PRIMITIVE_SPECS[typeName.copy(nullable = false)]
    if (spec == null) {
        ensure(defaultAnnotation == null) {
            ProcessorError(
                message = "Property $propertyName of type $typeName does not support default value annotations.",
                symbol = valueParameter
            )
        }
        return ensureNotNull(
            collectionTypeOrNull(typeName)?.withElementBuilder(type)
                ?: builderTypeOrNull(type, typeName)
                ?: classTypeOrNull(type, typeName)
        ) {
            ProcessorError(message = "Property $propertyName has unsupported type.", symbol = valueParameter)
        }
    }

    if (defaultAnnotation == null) return spec.create(typeName.isNullable, null, typeName)

    ensure(defaultAnnotation.qualifiedName() == spec.annotation.qualifiedName) {
        ProcessorError(
            message = "Property $propertyName only supports the ${spec.annotation.simpleName} annotation.",
            symbol = valueParameter
        )
    }
    return spec.create(typeName.isNullable, defaultAnnotation.value(), typeName)
}

/** Builds the type of enum property, reporting an error if [defaultAnnotation] doesn't name one of its entries. */
context(_: RaiseAccumulate<ProcessorError>)
private fun enumType(
    valueParameter: KSValueParameter,
    enumClass: KSClassDeclaration,
    typeName: TypeName,
    defaultAnnotation: KSAnnotation?,
): PropertyType.EnumType {
    val propertyName = valueParameter.name?.asString()
    val enumClassName = enumClass.toClassName()
    val default by accumulating {
        defaultAnnotation ?: return@accumulating null
        ensure(defaultAnnotation.qualifiedName() == DefaultEnum::class.qualifiedName) {
            ProcessorError(
                message = "Property $propertyName only supports the ${DefaultEnum::class.simpleName} annotation.",
                symbol = valueParameter
            )
        }
        val defaultValue = defaultAnnotation.value<String>()
        val entries = enumClass.enumEntryNames()
        ensureOrAccumulate(defaultValue in entries) {
            ProcessorError(
                "Property $propertyName has default \"$defaultValue\", which is not an entry of " +
                        "${enumClassName.canonicalName}. Entries: ${entries.joinToString()}.",
                symbol = valueParameter
            )
        }
        defaultValue
    }

    return PropertyType.EnumType(
        isNullable = typeName.isNullable,
        typeName = typeName,
        enumClassName = enumClassName,
        default = default,
    )
}

context(_: RaiseAccumulate<ProcessorError>)
inline fun <reified T : Any> KSAnnotation.value(): T {
    val value = arguments.firstOrNull { it.name?.asString() == "value" }?.value
        ?: arguments.firstOrNull()?.value
    if (value is T) {
        return value
    } else {
        raise(ProcessorError("${this.shortName.asString()} has an unsupported value $value", this))
    }

}

private fun KSAnnotation.qualifiedName(): String? =
    annotationType.resolve().declaration.qualifiedName?.asString()

fun <T : Any> PropertyType.Primitive<T>.getDefault(): T? {
    if (default != null) {
        return default
    }
    if (isNullable) return null
    return nonNullableDefault
}
