package dev.sebvil.builderDslGen

import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.LambdaTypeName
import com.squareup.kotlinpoet.MemberName
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.ParameterizedTypeName
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.UNIT
import com.squareup.kotlinpoet.WildcardTypeName
import com.squareup.kotlinpoet.buildCodeBlock
import com.squareup.kotlinpoet.joinToCode
import com.squareup.kotlinpoet.ksp.addOriginatingKSFile
import dev.sebvil.builderDslGen.model.CollectionKind
import dev.sebvil.builderDslGen.model.ProcessedClassData
import dev.sebvil.builderDslGen.model.ProcessedProperty
import dev.sebvil.builderDslGen.model.PropertyType
import dev.sebvil.builderDslGen.model.builderClassNameFor
import dev.sebvil.builderDslGen.model.getDefault

class BuilderDslGenerator(private val processedClassData: ProcessedClassData) {

    private val className = processedClassData.className.simpleName
    private val builderClassName = builderClassNameFor(processedClassData.className)

    private val properties = processedClassData.properties

    private val visibility = if (processedClassData.isInternal) KModifier.INTERNAL else KModifier.PUBLIC

    fun generate(): FileSpec {
        return FileSpec.builder(builderClassName).addKotlinDefaultImports().apply {
            addBuilderClass()
            if (properties.none { it.isRequired }) addPopulateFromFunction()
            addToBuilderFunction()
        }.build()
    }

    private fun FileSpec.Builder.addBuilderClass() {
        val classSpec =
            TypeSpec.classBuilder(className = builderClassName)
                .addModifiers(visibility)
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
                            // Only generated code assigns it: the nested DSL function and `toBuilder`.
                            mutable(mutable = true)
                            setter(FunSpec.setterBuilder().addModifiers(KModifier.INTERNAL).build())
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
                    .addParameters(mandatory.map { (parameter, type) ->
                        ParameterSpec.builder(parameter, type).build()
                    })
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

    /**
     * Adds `populateFrom()`, which fills a new builder with an instance's values. It is only generated when there
     * are no required properties, since those can only be set through the constructor. Builders of classes
     * containing this one use it, because their nested builder property can't be replaced.
     */
    private fun FileSpec.Builder.addPopulateFromFunction() {
        addFunction(
            FunSpec.builder(POPULATE_FROM)
                .addModifiers(visibility)
                .receiver(builderClassName)
                .addParameter("source", processedClassData.className)
                .addCode(populateStatements(builder = "this", source = "source"))
                .build()
        )
    }

    /** Adds `toBuilder()`, which returns a new builder populated from an instance. */
    private fun FileSpec.Builder.addToBuilderFunction() {
        val required = properties.filter { it.isRequired }
        val body = buildCodeBlock {
            add("return %T(", builderClassName)
            if (required.isNotEmpty()) {
                add("\n")
                indent()
                required.forEach { add("%N = %L,\n", it.name, it.requiredArgument()) }
                unindent()
            }
            add(")")
            if (required.size < properties.size) {
                add(".also {\n")
                indent()
                if (required.isEmpty()) add("it.%L(this)\n", POPULATE_FROM)
                else add(populateStatements(builder = "it", source = "this"))
                unindent()
                add("}")
            }
            add("\n")
        }
        addFunction(
            FunSpec.builder(TO_BUILDER)
                .addModifiers(visibility)
                .receiver(processedClassData.className)
                .returns(builderClassName)
                .addCode(body)
                .build()
        )
    }

    /** Copies every optional property of [source] into [builder]. */
    private fun populateStatements(builder: String, source: String): CodeBlock = buildCodeBlock {
        properties.filterNot { it.isRequired }.forEach {
            add("%L\n", it.populateStatement(builder, source))
        }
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
        val function = FunSpec.builder("build$className").addModifiers(visibility).addRequiredParams()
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
        is PropertyType.EnumType -> typeName
        is PropertyType.ClassType -> typeName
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
        is PropertyType.EnumType -> true
        is PropertyType.ClassType -> true
        is PropertyType.Primitive<*> -> true
    }

/** Type accepted by the builder constructor / DSL function for required properties. */
private val PropertyType.requiredParamTypeName: TypeName
    get() = typeName

/** Default for a required constructor parameter: only set if it was declared with a default value annotation. */
private fun PropertyType.getRequiredParamDefault(): CodeBlock? {
    val hasDefault = when (this) {
        is PropertyType.Primitive<*> -> default != null
        is PropertyType.EnumType -> default != null
        is PropertyType.CollectionType, is PropertyType.BuilderType, is PropertyType.ClassType -> false
    }
    return if (hasDefault) getDefaultValue() else null
}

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

private const val TO_BUILDER = "toBuilder"
private const val POPULATE_FROM = "populateFrom"

/** The constructor argument `toBuilder()` passes for a required property. */
private fun ProcessedProperty.requiredArgument(): CodeBlock {
    val type = propertyType
    // Immutable collections are copied by the builder's initializer, but mutable ones would be shared.
    if (type !is PropertyType.CollectionType || !type.isMutable) return CodeBlock.of("this.%N", name)
    return CodeBlock.of("this.%N%L.%L()", name, if (type.isNullable) "?" else "", type.kind.toMutableFunction)
}

/**
 * Copies one optional property. `var`s are assigned, while collections and nested builders held in a `val` are
 * filled in place.
 */
private fun ProcessedProperty.populateStatement(builder: String, source: String): CodeBlock {
    val target = CodeBlock.of("%L.%N", builder, name)
    val value = CodeBlock.of("%L.%N", source, name)
    return when (val type = propertyType) {
        is PropertyType.Primitive<*>, is PropertyType.EnumType, is PropertyType.ClassType ->
            CodeBlock.of("%L = %L", target, value)

        is PropertyType.CollectionType ->
            if (type.isNullable) CodeBlock.of("%L = %L?.%L()", target, value, type.kind.toMutableFunction)
            else CodeBlock.of(
                "%L.%L(%L)",
                type.writableTarget(target),
                if (type.kind == CollectionKind.MAP) "putAll" else "addAll",
                value,
            )

        is PropertyType.BuilderType -> {
            val packageName = type.builderClassName.packageName
            if (type.isNullable) CodeBlock.of(
                "%L = %L?.%M()", target, value, MemberName(packageName, TO_BUILDER, isExtension = true),
            ) else CodeBlock.of(
                "%L.%M(%L)", target, MemberName(packageName, POPULATE_FROM, isExtension = true), value,
            )
        }
    }
}

/**
 * [target], cast if its type can't be added to: a declared `MutableIterable` has no `addAll`, and neither does a
 * collection with `out` elements.
 */
private fun PropertyType.CollectionType.writableTarget(target: CodeBlock): CodeBlock {
    val typeArguments = (typeName as ParameterizedTypeName).typeArguments
    val isMutableIterable = isMutable && kind == CollectionKind.ITERABLE
    if (!isMutableIterable && typeArguments.none { it is WildcardTypeName }) return target
    val writableType = kind.builderClass.parameterizedBy(
        typeArguments.map { if (it is WildcardTypeName) it.outTypes.single() else it }
    )
    return CodeBlock.of("(%L as %T)", target, writableType)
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

        // A non-null class without a builder is always required, so this is only reached for nullable ones.
        is PropertyType.ClassType -> CodeBlock.of("null")

        // A non-null enum without a default is always required, so this is only null for nullable ones.
        is PropertyType.EnumType -> {
            if (default == null) CodeBlock.of("null") else CodeBlock.of("%T.%N", enumClassName, default)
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