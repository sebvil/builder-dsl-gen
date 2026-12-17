package dev.sebvil.builderDslGen

import kotlin.reflect.KClass

@Target(AnnotationTarget.CLASS)
annotation class Builder(val implements: KClass<*> = Nothing::class)
