package dev.sebvil.builderDslGen.model

import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.symbol.KSAnnotation
import com.google.devtools.ksp.symbol.KSValueParameter
import com.squareup.kotlinpoet.BOOLEAN
import com.squareup.kotlinpoet.BYTE
import com.squareup.kotlinpoet.CHAR
import com.squareup.kotlinpoet.COLLECTION as KP_COLLECTION
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.ITERABLE as KP_ITERABLE
import com.squareup.kotlinpoet.LIST as KP_LIST
import com.squareup.kotlinpoet.MAP as KP_MAP
import com.squareup.kotlinpoet.MUTABLE_COLLECTION
import com.squareup.kotlinpoet.MUTABLE_ITERABLE
import com.squareup.kotlinpoet.MUTABLE_LIST
import com.squareup.kotlinpoet.MUTABLE_MAP
import com.squareup.kotlinpoet.MUTABLE_SET
import com.squareup.kotlinpoet.ParameterizedTypeName
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.SET as KP_SET
import com.squareup.kotlinpoet.DOUBLE
import com.squareup.kotlinpoet.FLOAT
import com.squareup.kotlinpoet.INT
import com.squareup.kotlinpoet.LONG
import com.squareup.kotlinpoet.SHORT
import com.squareup.kotlinpoet.STRING
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.U_BYTE
import com.squareup.kotlinpoet.U_INT
import com.squareup.kotlinpoet.U_LONG
import com.squareup.kotlinpoet.U_SHORT
import com.squareup.kotlinpoet.ksp.toTypeName
import dev.sebvil.builderDslGen.DefaultBoolean
import dev.sebvil.builderDslGen.DefaultByte
import dev.sebvil.builderDslGen.DefaultChar
import dev.sebvil.builderDslGen.DefaultDouble
import dev.sebvil.builderDslGen.DefaultFloat
import dev.sebvil.builderDslGen.DefaultInt
import dev.sebvil.builderDslGen.DefaultLong
import dev.sebvil.builderDslGen.DefaultShort
import dev.sebvil.builderDslGen.DefaultString
import dev.sebvil.builderDslGen.DefaultUByte
import dev.sebvil.builderDslGen.DefaultUInt
import dev.sebvil.builderDslGen.DefaultULong
import dev.sebvil.builderDslGen.DefaultUShort
import javax.lang.model.type.PrimitiveType
import kotlin.reflect.KClass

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
     * A Kotlin standard library collection ([kind]). [typeName] is the type as declared on the constructor
     * parameter; [isMutable] is true when it was declared as one of the `Mutable*` types.
     */
    data class CollectionType(
        override val isNullable: Boolean,
        override val typeName: TypeName,
        val kind: CollectionKind,
        val isMutable: Boolean,
    ) : PropertyType {
        private val typeArguments: List<TypeName>
            get() = (typeName as ParameterizedTypeName).typeArguments

        /** Type of the builder property: always a mutable collection. */
        val builderTypeName: TypeName
            get() = if (isMutable) typeName else
                kind.builderClass.parameterizedBy(typeArguments).copy(nullable = isNullable)
    }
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

/** Returns the collection type for [typeName] if it is a parameterized Kotlin stdlib collection, else null. */
private fun collectionTypeOrNull(typeName: TypeName): PropertyType.CollectionType? {
    if (typeName !is ParameterizedTypeName) return null
    val (kind, isMutable) = COLLECTION_KINDS[typeName.rawType] ?: return null
    return PropertyType.CollectionType(
        isNullable = typeName.isNullable,
        typeName = typeName,
        kind = kind,
        isMutable = isMutable,
    )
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
    PRIMITIVE_SPECS.values.mapNotNull { it.annotation.qualifiedName }.toSet()

context(logger: KSPLogger)
companion fun PropertyType.fromKSValueParameter(valueParameter: KSValueParameter): PropertyType? {
    val propertyName = valueParameter.name?.asString()
    val typeName = valueParameter.type.resolve().toTypeName()

    val defaultAnnotations = valueParameter.annotations
        .filter { it.qualifiedName() in DEFAULT_VALUE_ANNOTATION_NAMES }
        .toList()
    if (defaultAnnotations.size > 1) {
        logger.error("Property $propertyName has more than one default value annotation.", symbol = valueParameter)
        return null
    }
    val defaultAnnotation = defaultAnnotations.firstOrNull()

    val spec = PRIMITIVE_SPECS[typeName.copy(nullable = false)]
    if (spec == null) {
        if (defaultAnnotation != null) {
            logger.error(
                "Property $propertyName of type $typeName does not support default value annotations.",
                symbol = valueParameter
            )
            return null
        }
        return collectionTypeOrNull(typeName)
    }

    if (defaultAnnotation == null) return spec.create(typeName.isNullable, null, typeName)

    if (defaultAnnotation.qualifiedName() != spec.annotation.qualifiedName) {
        logger.error(
            "Property $propertyName only supports the ${spec.annotation.simpleName} annotation.",
            symbol = valueParameter
        )
        return null
    }
    val rawDefault = defaultAnnotation.arguments.firstOrNull { it.name?.asString() == "value" }?.value
        ?: defaultAnnotation.arguments.firstOrNull()?.value
    return spec.create(typeName.isNullable, rawDefault, typeName)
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
