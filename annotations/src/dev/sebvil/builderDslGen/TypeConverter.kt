package dev.sebvil.builderDslGen

interface TypeConverter<T, U> {
    fun convert(value: T): U
}
