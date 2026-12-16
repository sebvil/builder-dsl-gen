package dev.sebvil.builderDslGen

import com.google.devtools.ksp.processing.KSPLogger
import com.squareup.kotlinpoet.ClassName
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
import com.squareup.kotlinpoet.TypeVariableName
import com.squareup.kotlinpoet.UNIT
import com.squareup.kotlinpoet.buildCodeBlock
import com.squareup.kotlinpoet.joinToCode
import com.squareup.kotlinpoet.ksp.addOriginatingKSFile
import dev.sebvil.builderDslGen.model.CollectionKind
import dev.sebvil.builderDslGen.model.ProcessedClassData
import dev.sebvil.builderDslGen.model.ProcessedProperty
import dev.sebvil.builderDslGen.model.PropertyType
import dev.sebvil.builderDslGen.model.getBuilderClassName
import dev.sebvil.builderDslGen.model.getDefault

class BuilderDslGenerator(private val processedClassData: ProcessedClassData) {

    private val className = processedClassData.className.simpleName
    private val builderClassName = getBuilderClassName(processedClassData.className)
    val typeArguments = processedClassData.typeArguments

    private val builderType = builderClassName.maybeParameterizedBy(typeArguments)

    private val properties = processedClassData.properties

    private val visibility = if (processedClassData.isInternal) KModifier.INTERNAL else KModifier.PUBLIC

    context(logger: KSPLogger)
    fun generate(): FileSpec {
        return FileSpec.builder(builderClassName).addKotlinDefaultImports().apply {
            addBuilderClass()
            if (properties.none { it.isRequired }) addPopulateFromFunction()
            addToBuilderFunction()
            addDslFunction()
        }.build()
    }

    context(logger: KSPLogger)

    private fun FileSpec.Builder.addBuilderClass() {
        val classSpec =
            TypeSpec.classBuilder(className = builderClassName)
                .addTypeVariables(typeArguments)
                .addModifiers(visibility)
                .addOriginatingKSFile(processedClassData.containingFile!!)
                .apply {
                    primaryConstructor()
                    addProperties()
                    addNestedBuilderFunctions()
                    addBuildMethod()
                }.build()
        addType(classSpec)
    }


    context(logger: KSPLogger)
    private fun TypeSpec.Builder.addProperties() {
        properties.forEach { (name, propertyType, isRequired) ->
            val type = if (isRequired && (propertyType is PropertyType.BuilderType ||
                        propertyType is PropertyType.CollectionType && propertyType.isMutable)
            ) propertyType.typeName
            else propertyType.builderTypeName
            addProperty(
                PropertySpec.builder(name, type)
                    .mutable(mutable = !isRequired && propertyType.isReassignable).apply {
                        if (!isRequired && propertyType is PropertyType.BuilderType && propertyType.isNullable) {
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

    private fun TypeSpec.Builder.addNestedBuilderFunctions() {
        val usedNames = properties.filter { it.propertyType is PropertyType.BuilderType && !it.isRequired }
            .map { it.name }.toMutableSet()
        properties.forEach { (name, propertyType, isRequired) ->
            if (propertyType is PropertyType.CollectionType && propertyType.elementBuilder != null &&
                !(isRequired && propertyType.isNullable)
            ) {
                val functionName = singularName(name)
                if (usedNames.add(functionName)) addElementFunction(name, functionName, propertyType)
            }
            if (isRequired || propertyType !is PropertyType.BuilderType) return@forEach
            val mandatory = propertyType.mandatoryParameters
            val body = if (mandatory.isNotEmpty()) {
                CodeBlock.of(
                    "this.%N = %T(%L).apply(buildAction)\n",
                    name,
                    propertyType.parameterizedBuilderName,
                    mandatory.map { [parameter, _] -> CodeBlock.of("%N = %N", parameter, parameter) }.joinToCode(),
                )
            } else if (propertyType.isNullable) {
                CodeBlock.of(
                    "this.%N = (this.%N ?: %T()).apply(buildAction)\n",
                    name, name, propertyType.parameterizedBuilderName,
                )
            } else {
                CodeBlock.of("this.%N.apply(buildAction)\n", name)
            }
            addFunction(
                FunSpec.builder(name)
                    .addParameters(mandatory.map { [parameter, type] ->
                        ParameterSpec.builder(parameter, type).build()
                    })
                    .addParameter(buildActionParameter(propertyType.parameterizedBuilderName))
                    .addCode(body)
                    .build()
            )
        }
    }

    /** Adds `member { ... }` for a `members` collection: builds an element and appends it. */
    private fun TypeSpec.Builder.addElementFunction(
        property: String,
        functionName: String,
        type: PropertyType.CollectionType,
    ) {
        val element = type.elementBuilder!!
        val mandatory = element.mandatoryParameters
        val newElement = CodeBlock.of(
            "%T(%L).apply(buildAction).build()",
            element.parameterizedBuilderName,
            mandatory.map { [parameter, _] -> CodeBlock.of("%N = %N", parameter, parameter) }.joinToCode(),
        )
        val body = if (type.isNullable) CodeBlock.of(
            "val element = %L\n(this.%N ?: %M<%T>().also { this.%N = it }).add(element)\n",
            newElement, property, MemberName("kotlin.collections", type.kind.newMutableFunction),
            element.typeName.copy(nullable = false), property,
        ) else CodeBlock.of("this.%N.add(%L)\n", property, newElement)
        addFunction(
            FunSpec.builder(functionName)
                .addParameters(mandatory.map { [parameter, parameterType] ->
                    ParameterSpec.builder(parameter, parameterType).build()
                })
                .addParameter(buildActionParameter(element.parameterizedBuilderName))
                .addCode(body)
                .build()
        )
    }

    private fun singularName(name: String): String = when {
        name.length > 3 && name.endsWith("ies") -> name.dropLast(3) + "y"
        name.length > 4 && (name.endsWith("sses") || name.endsWith("xes") || name.endsWith("ches") ||
                name.endsWith("shes")) -> name.dropLast(2)
        name.length > 1 && name.endsWith("s") && !name.endsWith("ss") -> name.dropLast(1)
        else -> name
    }

    private fun buildActionParameter(receiver: TypeName): ParameterSpec =
        ParameterSpec.builder("buildAction", LambdaTypeName.get(receiver = receiver, returnType = UNIT))
            .build()

    context(logger: KSPLogger)
    private fun TypeSpec.Builder.primaryConstructor() {
        val constructor = FunSpec.constructorBuilder().addRequiredParams().build()
        primaryConstructor(constructor)
    }

    private fun FileSpec.Builder.addPopulateFromFunction() {
        addFunction(
            FunSpec.builder(POPULATE_FROM)
                .addModifiers(visibility)
                .addTypeVariables(typeArguments)
                .receiver(builderType)
                .addParameter("source", processedClassData.className.maybeParameterizedBy(typeArguments))
                .addCode(populateStatements(builder = "this", source = "source"))
                .build()
        )
    }

    private fun FileSpec.Builder.addToBuilderFunction() {
        val required = properties.filter { it.isRequired }
        val body = buildCodeBlock {
            add("return %T(", builderType)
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
                .addTypeVariables(typeArguments)
                .receiver(processedClassData.className.maybeParameterizedBy(typeArguments))
                .returns(builderType)
                .addCode(body)
                .build()
        )
    }

    private fun populateStatements(builder: String, source: String): CodeBlock = buildCodeBlock {
        properties.filterNot { it.isRequired }.forEach {
            add("%L\n", it.populateStatement(builder, source))
        }
    }

    private fun TypeSpec.Builder.addBuildMethod() {
        addFunction(
            FunSpec.builder("build")
                .returns(processedClassData.className.maybeParameterizedBy(typeArguments))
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

    context(logger: KSPLogger)
    private fun FileSpec.Builder.addDslFunction() {
        val body = buildCodeBlock {
            add("return %T(", builderType)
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
            .addTypeVariables(typeArguments)
            .returns(processedClassData.className.maybeParameterizedBy(typeArguments)).apply {
                addParameter(buildActionParameter(receiver = builderType))
            }
            .addCode(body).build()
        addFunction(function)
    }

    context(logger: KSPLogger)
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

private val PropertyType.builderTypeName: TypeName
    get() = when (this) {
        is PropertyType.CollectionType -> builderTypeName
        is PropertyType.BuilderType -> builderTypeName
        is PropertyType.EnumType -> typeName
        is PropertyType.ClassType -> typeName
        is PropertyType.Primitive<*> -> typeName
    }

private val PropertyType.isReassignable: Boolean
    get() = when (this) {
        is PropertyType.CollectionType -> isNullable
        is PropertyType.BuilderType -> false
        is PropertyType.EnumType -> true
        is PropertyType.ClassType -> true
        is PropertyType.Primitive<*> -> true
    }

private val PropertyType.requiredParamTypeName: TypeName
    get() = typeName

context(logger: KSPLogger)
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
    if (type.varargToArrayFunction != null) return CodeBlock.of("%L.%L()", name, type.varargToArrayFunction)
    return CodeBlock.of("%L%L.%L()", name, if (type.isNullable) "?" else "", type.kind.toImmutableFunction)
}

private const val TO_BUILDER = "toBuilder"
private const val POPULATE_FROM = "populateFrom"

private fun ProcessedProperty.requiredArgument(): CodeBlock {
    val type = propertyType
    if (type is PropertyType.CollectionType && type.varargToArrayFunction != null) {
        return CodeBlock.of("this.%N.toList()", name)
    }
    if (type !is PropertyType.CollectionType || !type.isMutable) return CodeBlock.of("this.%N", name)
    return CodeBlock.of("this.%N%L.%L()", name, if (type.isNullable) "?" else "", type.kind.toMutableFunction)
}

private fun ProcessedProperty.populateStatement(builder: String, source: String): CodeBlock {
    val target = CodeBlock.of("%L.%N", builder, name)
    val value = CodeBlock.of("%L.%N", source, name)
    return when (val type = propertyType) {
        is PropertyType.Primitive<*>, is PropertyType.EnumType, is PropertyType.ClassType ->
            CodeBlock.of("%L = %L", target, value)

        is PropertyType.CollectionType -> {
            val source = if (type.varargToArrayFunction != null) CodeBlock.of("%L.toList()", value)
            else type.readableSource(value)
            if (type.isNullable) CodeBlock.of("%L = %L?.%L()", target, source, type.kind.toMutableFunction)
            else CodeBlock.of(
                "%L.%L(%L)",
                type.writableTarget(target),
                if (type.kind == CollectionKind.MAP) "putAll" else "addAll",
                source,
            )
        }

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

private fun PropertyType.CollectionType.writableTarget(target: CodeBlock): CodeBlock {
    if (!(isMutable && kind == CollectionKind.ITERABLE)) return target
    val writable = kind.builderClass.parameterizedBy((builderTypeName as ParameterizedTypeName).typeArguments)
    return CodeBlock.of("(%L as %T)", target, writable)
}

private fun PropertyType.CollectionType.readableSource(value: CodeBlock): CodeBlock {
    if (!hasConsumerProjection) return value
    val readable = kind.immutableClass.parameterizedBy(
        (builderTypeName as ParameterizedTypeName).typeArguments
    ).copy(nullable = isNullable)
    return CodeBlock.of("(%L as %T)", value, readable)
}

context(logger: KSPLogger)
fun PropertyType.getDefaultValue(): CodeBlock {
    return when (this) {
        is PropertyType.BuilderType -> {
            if (isNullable) CodeBlock.of("null") else CodeBlock.of("%T()", parameterizedBuilderName)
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
            when {
                default == null -> CodeBlock.of("null")
                default.isNaN() -> CodeBlock.of("Float.NaN")
                default == Float.POSITIVE_INFINITY -> CodeBlock.of("Float.POSITIVE_INFINITY")
                default == Float.NEGATIVE_INFINITY -> CodeBlock.of("Float.NEGATIVE_INFINITY")
                else -> CodeBlock.of("%Lf", default)
            }
        }

        is PropertyType.DoubleType -> {
            val default = getDefault()
            when {
                default == null -> CodeBlock.of("null")
                default.isNaN() -> CodeBlock.of("Double.NaN")
                default == Double.POSITIVE_INFINITY -> CodeBlock.of("Double.POSITIVE_INFINITY")
                default == Double.NEGATIVE_INFINITY -> CodeBlock.of("Double.NEGATIVE_INFINITY")
                else -> CodeBlock.of("%L", default)
            }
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

fun ClassName.maybeParameterizedBy(typeArguments: List<TypeVariableName>): TypeName {
    return if (typeArguments.isEmpty()) this else parameterizedBy(typeArguments = typeArguments)
}