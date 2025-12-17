package com.studiomk.ktca.processor.struct

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSType
import com.google.devtools.ksp.symbol.Nullability

class StructProcessor(
    private val codeGenerator: CodeGenerator,
    private val logger: KSPLogger
) : SymbolProcessor {

    override fun process(resolver: Resolver): List<KSAnnotated> {

        return emptyList()
    }

    private fun generateDeepCopyImpl(classDecl: KSClassDeclaration) {
        val pkg = classDecl.packageName.asString()
        val className = classDecl.simpleName.asString()

        val fqName = buildQualifiedName(classDecl)

        val props = classDecl.getAllProperties().map { prop ->
            val name = prop.simpleName.asString()
            val type = prop.type.resolve()
            val copyExpr = copyExpressionFor(name, type)
            "$name = $copyExpr"
        }

        val fileName = "${className}StructableImpl"

        val deps = classDecl.containingFile?.let { Dependencies(false, it) } ?: Dependencies(false)

        codeGenerator.createNewFile(deps, pkg, fileName).bufferedWriter().use { writer ->
            writer.write("package $pkg\n\n")
            writer.write("import com.studiomk.ktca.core.struct.Structable\n\n")
            writer.write("fun $fqName.deepCopy(): $fqName {\n")
            writer.write("    return $fqName(\n")
            writer.write(props.joinToString(",\n") { "        $it" })
            writer.write("\n    )\n")
            writer.write("}\n\n")
            writer.write("interface ${className}Structable : Structable<$fqName> {\n")
            writer.write("    override fun deepCopy(): $fqName\n")
            writer.write("}\n\n")
            writer.write("fun $fqName.asStructable(): Structable<$fqName> = object : Structable<$fqName> {\n")
            writer.write("    override fun deepCopy(): $fqName = this@asStructable.deepCopy()\n")
            writer.write("}\n")
        }
    }

    private fun buildQualifiedName(classDecl: KSClassDeclaration): String {
        val names = mutableListOf<String>()
        var cur: KSDeclaration? = classDecl
        while (cur is KSClassDeclaration) {
            names.add(cur.simpleName.asString())
            cur = cur.parentDeclaration
        }
        names.reverse()
        val pkg = classDecl.packageName.asString()
        return if (pkg.isEmpty()) names.joinToString(".") else "$pkg.${names.joinToString(".")}"
    }

    private fun copyExpressionFor(varName: String, type: KSType): String {
        val decl = type.declaration
        val nullableSuffix = if (type.nullability == Nullability.NULLABLE) "?" else ""


        fun isStructableType(type: KSType): Boolean {
            val declaration = type.declaration as? KSClassDeclaration ?: return false

            // 1. Structable インターフェースを実装しているか
            val implementsStructable = declaration.superTypes.any {
                val superDecl = it.resolve().declaration.qualifiedName?.asString()
                superDecl == "com.studiomk.ktca.core.struct.Structable"
            }
            if (implementsStructable) return true

            // 2. それ以外に @Struct アノテーションが付いているか
            val hasStructAnnotation = declaration.annotations.any {
                val annotationFqName = it.annotationType.resolve().declaration.qualifiedName?.asString()
                annotationFqName == "com.studiomk.ktca.core.annotation.Struct"
            }
            if (hasStructAnnotation) return true

            return false
        }

        return when {
            isStructableType(type) ->
                "$varName$nullableSuffix.deepCopy()"

            decl.qualifiedName?.asString() == "kotlin.collections.List" && type.arguments.size == 1 -> {
                val elemType = type.arguments[0].type?.resolve()
                if (elemType != null && isStructableType(elemType)) {
                    "$varName$nullableSuffix.deepCopy()"
                } else varName
            }

            decl.qualifiedName?.asString() == "kotlin.collections.Set" && type.arguments.size == 1 -> {
                val elemType = type.arguments[0].type?.resolve()
                if (elemType != null && isStructableType(elemType)) {
                    "$varName$nullableSuffix.deepCopy()"
                } else varName
            }

            decl.qualifiedName?.asString() == "kotlin.collections.Map" && type.arguments.size == 2 -> {
                val valueType = type.arguments[1].type?.resolve()
                if (valueType != null && isStructableType(valueType)) {
                    "$varName$nullableSuffix.deepCopy()"
                } else varName
            }

            else -> varName
        }
    }
}
