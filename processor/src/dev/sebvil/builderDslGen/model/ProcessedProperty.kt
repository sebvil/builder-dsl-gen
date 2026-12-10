package dev.sebvil.builderDslGen.model


data class ProcessedProperty(
    val name: String,
    val propertyType: PropertyType,
    val isRequired: Boolean,
)