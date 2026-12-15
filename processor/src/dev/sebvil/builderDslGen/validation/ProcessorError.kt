package dev.sebvil.builderDslGen.validation

import com.google.devtools.ksp.symbol.KSNode

data class ProcessorError(val message: String, val symbol: KSNode?)