package dev.sebvil.builderDslGen

import kotlin.reflect.KClass

@Target(AnnotationTarget.ANNOTATION_CLASS)
annotation class MetaBuilder(val implements: KClass<*> = Nothing::class)
