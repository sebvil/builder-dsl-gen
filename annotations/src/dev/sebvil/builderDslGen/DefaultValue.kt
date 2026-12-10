package dev.sebvil.builderDslGen

@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class DefaultBoolean(val value: Boolean)

@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class DefaultByte(val value: Byte)

@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class DefaultShort(val value: Short)

@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class DefaultInt(val value: Int)

@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class DefaultLong(val value: Long)

@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class DefaultChar(val value: Char)

@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class DefaultFloat(val value: Float)

@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class DefaultDouble(val value: Double)

@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class DefaultString(val value: String)

@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class DefaultUByte(val value: UByte)

@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class DefaultUShort(val value: UShort)

@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class DefaultUInt(val value: UInt)

@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class DefaultULong(val value: ULong)

/**
 * Default for an enum property. Annotations can't take a value of an arbitrary enum type, so [value] is the name
 * of the entry, such as `@DefaultEnum("RED")`. The processor reports an error if the enum has no such entry.
 */
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class DefaultEnum(val value: String)
