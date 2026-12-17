package dev.sebvil.builderDslGen.model

import com.google.devtools.ksp.symbol.KSFile
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.NOTHING
import com.squareup.kotlinpoet.TypeVariableName

data class ProcessedClassData(
    val className: ClassName = NOTHING,
    val typeArguments: List<TypeVariableName> = emptyList(),
    val properties: List<ProcessedProperty> = emptyList(),
    val containingFile: KSFile? = null,
    val isInternal: Boolean = false,
    val builderInterface: TypeName? = null,
)