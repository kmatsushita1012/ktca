package com.studiomk.ktca.processor.keypath

import com.google.devtools.ksp.processing.*
import com.google.devtools.ksp.symbol.*

class KeyPathProcessor(
    private val codeGenerator: CodeGenerator,
    private val logger: KSPLogger
) : SymbolProcessor {

    override fun process(resolver: Resolver): List<KSAnnotated> {
        val symbols = resolver.getSymbolsWithAnnotation("com.studiomk.ktca.core.annotation.KeyPathable")

        symbols.filterIsInstance<KSClassDeclaration>().forEach { classDecl ->
            generateKeyPathForClass(classDecl)
        }
        return emptyList()
    }

    private fun generateKeyPathForClass(classDecl: KSClassDeclaration) {
        val packageName = classDecl.packageName.asString()
        val className = classDecl.simpleName.asString()
        val pathObjectName = "${className}Path"
        val hasCompanion = classDecl.declarations.any { it is KSClassDeclaration && it.isCompanionObject }

        val sb = StringBuilder()

        sb.appendLine("package $packageName\n")
        sb.appendLine("import com.studiomk.ktca.core.path.KeyPath\n")

        // 1. companion object がなければ生成コードで作る
        if (!hasCompanion) {
            sb.appendLine("fun $className.Companion._dummyCompanion() {}") // dummyで存在アピール（本当は companion object を生成したいがファイル分割の都合で代替）
        }

        // 2. Path object の生成
        sb.appendLine("object $pathObjectName {")
        classDecl.getAllProperties().forEach { prop ->
            val propName = prop.simpleName.asString()
            val propType = getTypeString(prop.type.resolve())

            sb.appendLine(
                "    val $propName = KeyPath<$className, $propType>({ it.$propName }) { parent, child -> parent.copy($propName = child) }"
            )
        }
        sb.appendLine("}\n")

        // 3. companion object に path プロパティを追加（拡張プロパティ）
        sb.appendLine("val $className.Companion.path: $pathObjectName")
        sb.appendLine("    get() = $pathObjectName\n")

        classDecl.getAllProperties().forEach { prop ->
            val propTypeDecl = prop.type.resolve().declaration as? KSClassDeclaration ?: return@forEach
            val propTypeName = getTypeString(prop.type.resolve())
            val parentTypeName = getTypeString(classDecl.asStarProjectedType())

            val propName = prop.simpleName.asString()

            sb.appendLine(
                "val <T> KeyPath<T, $parentTypeName>.$propName: KeyPath<T, $propTypeName>"
            )
            sb.appendLine("    get() = KeyPath({ t -> this.get(t).$propName }) { parent, child ->")
            sb.appendLine("        val intermediate = this.get(parent)")
            sb.appendLine("        val updated = intermediate.copy($propName = child)")
            sb.appendLine("        this.set(parent, updated)")
            sb.appendLine("    }\n")
        }


        val fileName = "${className}KeyPathGenerated"
        val file = codeGenerator.createNewFile(
            Dependencies(false, classDecl.containingFile!!),
            packageName,
            fileName
        )
        file.bufferedWriter().use {
            it.write(sb.toString())
        }
    }

    private fun getTypeString(type: KSType): String {
        val decl = type.declaration
        val qualifiedName = decl.qualifiedName?.asString() ?: "Any"

        if (type.arguments.isEmpty()) {
            return qualifiedName
        }

        val args = type.arguments.joinToString(", ") { arg ->
            arg.type?.resolve()?.let { getTypeString(it) } ?: "*"
        }

        return "$qualifiedName<$args>"
    }

}
