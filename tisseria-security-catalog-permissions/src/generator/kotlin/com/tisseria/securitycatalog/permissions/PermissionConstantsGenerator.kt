package com.tisseria.securitycatalog.permissions

import org.yaml.snakeyaml.Yaml
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name

object PermissionConstantsGenerator {
    private val yaml = Yaml()
    private val productCodePattern = Regex("[a-z][a-z0-9_]*")
    private val permissionCodePattern = Regex("[a-z][a-z0-9_-]*")

    @JvmStatic
    fun main(args: Array<String>) {
        require(args.size == 2) { "Usage: PermissionConstantsGenerator <products-dir> <output-dir>" }
        generate(Path.of(args[0]), Path.of(args[1]))
    }

    fun generate(productsDir: Path, outputDir: Path) {
        val files = Files.list(productsDir).use { stream ->
            stream.filter { it.name.endsWith(".yml") }.sorted().toList()
        }
        if (files.isEmpty()) {
            throw IllegalStateException("No product YAML in $productsDir")
        }
        val packageDir = outputDir.resolve("com/tisseria/securitycatalog/permissions")
        Files.createDirectories(packageDir)
        Files.list(packageDir).use { stream ->
            stream.filter { it.name.endsWith(".kt") }.forEach { Files.delete(it) }
        }
        files.forEach { file ->
            val product = parse(file)
            Files.writeString(packageDir.resolve("${product.objectName}.kt"), render(product))
        }
    }

    internal fun constantName(code: String): String {
        if (!permissionCodePattern.matches(code)) {
            throw IllegalStateException("Permission code '$code' cannot become a Kotlin constant")
        }
        return code.uppercase().replace('-', '_')
    }

    internal fun objectName(productCode: String): String {
        if (!productCodePattern.matches(productCode)) {
            throw IllegalStateException("Product code '$productCode' cannot become a Kotlin object")
        }
        val pascal = productCode.split('_').filter { it.isNotEmpty() }.joinToString("") { part ->
            part.replaceFirstChar { it.uppercaseChar() }
        }
        return "${pascal}Permissions"
    }

    private fun parse(file: Path): ProductConstants {
        val root = Files.newBufferedReader(file).use { yaml.load<Any>(it) } as? Map<*, *>
            ?: throw IllegalStateException("Product YAML ${file.name} is empty")
        val productCode = root["productCode"]?.toString()?.trim()?.lowercase()
            ?: throw IllegalStateException("Missing productCode in ${file.name}")
        val constants = linkedMapOf<String, String>()
        val seenCodes = linkedSetOf<String>()
        val modules = root["modules"] as? List<*> ?: emptyList<Any>()
        modules.forEach { module ->
            val subs = (module as? Map<*, *>)?.get("subModules") as? List<*> ?: emptyList<Any>()
            subs.forEach { sub ->
                val permissions = (sub as? Map<*, *>)?.get("permissions") as? List<*> ?: emptyList<Any>()
                permissions.forEach { permission ->
                    val code = permission?.toString()?.trim().orEmpty()
                    if (code.isEmpty() || !seenCodes.add(code)) {
                        return@forEach
                    }
                    val name = constantName(code)
                    val existing = constants[name]
                    if (existing != null) {
                        throw IllegalStateException("Permission codes '$existing' and '$code' share the constant $name")
                    }
                    constants[name] = code
                }
            }
        }
        return ProductConstants(objectName(productCode), constants)
    }

    private fun render(product: ProductConstants): String = buildString {
        appendLine("package com.tisseria.securitycatalog.permissions")
        appendLine()
        appendLine("// Generated from the security catalog product YAML. Do not edit.")
        appendLine("object ${product.objectName} {")
        product.constants.forEach { (name, code) ->
            appendLine("    const val $name = \"$code\"")
        }
        appendLine("}")
    }

    private data class ProductConstants(
        val objectName: String,
        val constants: Map<String, String>,
    )
}
