package dev.sebvil.builderDslGen

import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.LambdaTypeName
import com.squareup.kotlinpoet.MemberName
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.UNIT
import com.squareup.kotlinpoet.buildCodeBlock
import com.squareup.kotlinpoet.joinToCode
import com.squareup.kotlinpoet.ksp.addOriginatingKSFile
import dev.sebvil.builderDslGen.model.ProcessedClassData
import dev.sebvil.builderDslGen.model.ProcessedProperty
import dev.sebvil.builderDslGen.model.PropertyType
import dev.sebvil.builderDslGen.model.builderClassNameFor
import dev.sebvil.builderDslGen.model.getDefault

class BuilderDslGenerator(private val processedClassData: ProcessedClassData) {

    private val className = processedClassData.className.simpleName
    private val builderClassName = builderClassNameFor(processedClassData.className)

    private val properties = processedClassData.properties

    fun generate(): FileSpec {
        return FileSpec.builder(builderClassName).addKotlinDefaultImports().apply {
            addBuilderClass()
        }.build()
    }

    private fun FileSpec.Builder.addBuilderClass() {
        val classSpec =
            TypeSpec.classBuilder(className = builderClassName)
                .addOriginatingKSFile(processedClassData.containingFile!!)
                .apply {
                    primaryConstructor()
                    addProperties()
                    addNestedBuilderFunctions()
                    addBuildMethod()
                    addDslFunction()
                }.build()
        addType(classSpec)
    }

    private fun TypeSpec.Builder.addProperties() {
        properties.forEach { (name, propertyType, isRequired) ->
            // Required nested classes are held as the class itself, not as its builder.
            val type = if (isRequired && propertyType is PropertyType.BuilderType) propertyType.typeName
            else propertyType.builderTypeName
            addProperty(
                PropertySpec.builder(name, type)
                    .mutable(mutable = !isRequired && propertyType.isReassignable).apply {
                        if (!isRequired && propertyType is PropertyType.BuilderType && propertyType.isNullable) {
                            // Only the nested DSL function assigns it, to create the builder when it is null.
                            mutable(mutable = true)
                            setter(FunSpec.setterBuilder().addModifiers(KModifier.PRIVATE).build())
                        }
                        if (isRequired) {
                            initializer(propertyType.requiredInitializer(name))
                            return@apply
                        }
                        initializer(codeBlock = propertyType.getDefaultValue())
                    }
                    .build()
            )
        }
    }

    /**
     * For each optional nested builder property, adds a function of the same name that configures it. If the
     * nested builder has mandatory constructor parameters, the function takes them and creates a new builder.
     */
    private fun TypeSpec.Builder.addNestedBuilderFunctions() {
        properties.forEach { (name, propertyType, isRequired) ->
            if (isRequired || propertyType !is PropertyType.BuilderType) return@forEach
            val mandatory = propertyType.mandatoryParameters
            val body = if (mandatory.isNotEmpty()) {
                CodeBlock.of(
                    "this.%N = %T(%L).apply(buildAction)\n",
                    name,
                    propertyType.builderClassName,
                    mandatory.map { (parameter, _) -> CodeBlock.of("%N = %N", parameter, parameter) }.joinToCode(),
                )
            } else if (propertyType.isNullable) {
                CodeBlock.of(
                    "this.%N = (this.%N ?: %T()).apply(buildAction)\n",
                    name, name, propertyType.builderClassName,
                )
            } else {
                CodeBlock.of("this.%N.apply(buildAction)\n", name)
            }
            addFunction(
                FunSpec.builder(name)
                    .addParameters(mandatory.map { (parameter, type) -> ParameterSpec.builder(parameter, type).build() })
                    .addParameter(buildActionParameter(propertyType.builderClassName))
                    .addCode(body)
                    .build()
            )
        }
    }

    private fun buildActionParameter(receiver: TypeName): ParameterSpec =
        ParameterSpec.builder("buildAction", LambdaTypeName.get(receiver = receiver, returnType = UNIT))
            .build()

    private fun TypeSpec.Builder.primaryConstructor() {
        val constructor = FunSpec.constructorBuilder().addRequiredParams().build()
        primaryConstructor(constructor)
    }

    private fun TypeSpec.Builder.addBuildMethod() {
        addFunction(
            FunSpec.builder("build")
                .returns(processedClassData.className)
                .addStatement("return %T(", processedClassData.className)
                .apply {
                    val codeBlock: CodeBlock = buildCodeBlock {
                        indent()
                        properties.forEach {
                            addStatement("%L = %L,", it.name, it.buildExpression())
                        }
                        unindent()
                        addStatement(")")
                    }
                    addCode(codeBlock)
                }
                .build()
        )
    }

    private fun FileSpec.Builder.addDslFunction() {
        val body = buildCodeBlock {
            add("return %T(", builderClassName)
            if (properties.any { it.isRequired }) {
                add("\n")
                indent()
                properties.filter { it.isRequired }.forEach {
                    addStatement("%L = %L,", it.name, it.name)
                }
                unindent()
            }
            add(").apply(buildAction).build()")
        }
        val function = FunSpec.builder("build$className").addRequiredParams()
            .returns(processedClassData.className).apply {
                addParameter(buildActionParameter(builderClassName))
            }
            .addCode(body).build()
        addFunction(function)
    }

    private fun FunSpec.Builder.addRequiredParams(): FunSpec.Builder {
        return apply {
            properties.filter { it.isRequired }.forEach { (name, propertyType, _) ->
                addParameter(
                    ParameterSpec.builder(name = name, type = propertyType.requiredParamTypeName).apply {
                        propertyType.getRequiredParamDefault()?.let { defaultValue(it) }
                    }.build()
                )
            }
        }
    }
}

/**
 * Type the builder stores: collections are always held in their mutable form, and classes annotated with
 * [Builder] are held as their builder.
 */
private val PropertyType.builderTypeName: TypeName
    get() = when (this) {
        is PropertyType.CollectionType -> builderTypeName
        is PropertyType.BuilderType -> builderTypeName
        is PropertyType.Primitive<*> -> typeName
    }

/**
 * Whether an optional property of this type is a `var`. Collections and nested builders are modified in place,
 * except nullable collections, which could otherwise never be set to anything but null.
 */
private val PropertyType.isReassignable: Boolean
    get() = when (this) {
        is PropertyType.CollectionType -> isNullable
        is PropertyType.BuilderType -> false
        is PropertyType.Primitive<*> -> true
    }

/** Type accepted by the builder constructor / DSL function for required properties. */
private val PropertyType.requiredParamTypeName: TypeName
    get() = typeName

/** Default for a required constructor parameter: only set if it was declared with a default value annotation. */
private fun PropertyType.getRequiredParamDefault(): CodeBlock? =
    if (this is PropertyType.Primitive<*> && default != null) getDefaultValue() else null

private fun PropertyType.requiredInitializer(name: String): CodeBlock {
    if (this !is PropertyType.CollectionType || isMutable) return CodeBlock.of("%L", name)
    return CodeBlock.of("%L%L.%L()", name, if (isNullable) "?" else "", kind.toMutableFunction)
}

private fun ProcessedProperty.buildExpression(): CodeBlock {
    val type = propertyType
    if (type is PropertyType.BuilderType && !isRequired) {
        return CodeBlock.of("%L%L.build()", name, if (type.isNullable) "?" else "")
    }
    if (type !is PropertyType.CollectionType || type.isMutable) return CodeBlock.of("%L", name)
    return CodeBlock.of("%L%L.%L()", name, if (type.isNullable) "?" else "", type.kind.toImmutableFunction)
}

fun PropertyType.getDefaultValue(): CodeBlock {
    return when (this) {
        is PropertyType.BuilderType -> {
            if (isNullable) CodeBlock.of("null") else CodeBlock.of("%T()", builderClassName)
        }

        is PropertyType.CollectionType -> {
            if (isNullable) CodeBlock.of("null")
            else CodeBlock.of("%M()", MemberName("kotlin.collections", kind.newMutableFunction))
        }

        is PropertyType.StringType -> {
            val default = getDefault()
            if (default == null) CodeBlock.of("null") else CodeBlock.of("%S", default)
        }

        is PropertyType.CharType -> {
            val default = getDefault()
            if (default == null) CodeBlock.of("null") else CodeBlock.of("Char(%L)", default.code)
        }

        is PropertyType.FloatType -> {
            val default = getDefault()
            if (default == null) CodeBlock.of("null") else CodeBlock.of("%Lf", default)
        }

        is PropertyType.UByteType -> {
            val default = getDefault()
            if (default == null) CodeBlock.of("null") else CodeBlock.of("%Lu", default)
        }

        is PropertyType.UShortType -> {
            val default = getDefault()
            if (default == null) CodeBlock.of("null") else CodeBlock.of("%Lu", default)
        }

        is PropertyType.UIntType -> {
            val default = getDefault()
            if (default == null) CodeBlock.of("null") else CodeBlock.of("%Lu", default)
        }

        is PropertyType.ULongType -> {
            val default = getDefault()
            if (default == null) CodeBlock.of("null") else CodeBlock.of("%Lu", default)
        }

        is PropertyType.Primitive<*> -> {
            CodeBlock.of("%L", getDefault())
        }
    }

}