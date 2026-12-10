package dev.sebvil.builderDslGen

import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.symbolProcessorProviders
import com.tschuchort.compiletesting.useKsp2
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi

@OptIn(ExperimentalCompilerApi::class)
fun kotlinCompilation() = KotlinCompilation().apply {
    useKsp2()
    symbolProcessorProviders = mutableListOf(BuilderDslProcessorProvider())
    inheritClassPath = true
    messageOutputStream = System.out // see diagnostics in real time
}