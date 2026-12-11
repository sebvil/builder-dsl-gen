package dev.sebvil.builderDslGen.model

import com.google.devtools.ksp.symbol.KSFile
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.NOTHING

data class ProcessedClassData(
    val className: ClassName = NOTHING,
    val properties: List<ProcessedProperty> = emptyList(),
    val containingFile: KSFile? = null,
    val isInternal: Boolean = false,
)