package dev.sebvil.builderDslGen.model


data class ProcessedProperty(
    val name: String,
    val propertyType: PropertyType,
    val isRequired: Boolean,
) {
    val isDeferred: Boolean
        get() = isRequired && propertyType is PropertyType.BuilderType && !propertyType.isNullable
}
