package dev.sebvil.builderDslGen

import kotlin.reflect.KClass

@Target(AnnotationTarget.ANNOTATION_CLASS)
annotation class MetaDefault(val converter: KClass<out TypeConverter<*, *>>)
