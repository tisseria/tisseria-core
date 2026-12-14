package com.tisseria.securitycatalog.permissions

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.yaml.snakeyaml.Yaml
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name

class GeneratedPermissionsMatchCatalogTest {
    private val yaml = Yaml()

    @Test
    fun publishedConstantsMatchProductYaml() {
        val productsDir = Path.of("src", "main", "resources", "datas", "products")
        val files = Files.list(productsDir).use { stream ->
            stream.filter { it.name.endsWith(".yml") }.sorted().toList()
        }
        assertEquals(listOf("docflow.yml", "escalia.yml", "tisseria.yml"), files.map { it.name })
        files.forEach { file ->
            val expected = codes(file)
            val typeName = "com.tisseria.securitycatalog.permissions.${PermissionConstantsGenerator.objectName(productCode(file))}"
            val type = Class.forName(typeName)
            val actual = type.declaredFields
                .filter { it.type == String::class.java }
                .associate { it.name to it.get(null) as String }
            assertEquals(expected, actual.values.toList())
            expected.forEach { code ->
                assertEquals(code, actual[PermissionConstantsGenerator.constantName(code)])
            }
        }
    }

    @Test
    fun collidingConstantNamesFail() {
        val productsDir = Files.createTempDirectory("products")
        val outputDir = Files.createTempDirectory("permissions")
        Files.writeString(
            productsDir.resolve("sample.yml"),
            """
            productCode: sample
            modules:
              - module: a
                subModules:
                  - id: a::b
                    name: B
                    permissions:
                      - foo-bar
                      - foo_bar
            """.trimIndent(),
        )
        val failure = assertThrows(IllegalStateException::class.java) {
            PermissionConstantsGenerator.generate(productsDir, outputDir)
        }
        assertEquals(true, failure.message.orEmpty().contains("FOO_BAR"))
    }

    private fun productCode(file: Path): String {
        val root = Files.newBufferedReader(file).use { yaml.load<Any>(it) } as Map<*, *>
        return root["productCode"].toString().trim().lowercase()
    }

    private fun codes(file: Path): List<String> {
        val root = Files.newBufferedReader(file).use { yaml.load<Any>(it) } as Map<*, *>
        val codes = linkedSetOf<String>()
        val modules = root["modules"] as? List<*> ?: emptyList<Any>()
        modules.forEach { module ->
            val subs = (module as? Map<*, *>)?.get("subModules") as? List<*> ?: emptyList<Any>()
            subs.forEach { sub ->
                val permissions = (sub as? Map<*, *>)?.get("permissions") as? List<*> ?: emptyList<Any>()
                permissions.forEach { permission ->
                    val code = permission?.toString()?.trim().orEmpty()
                    if (code.isNotEmpty()) {
                        codes.add(code)
                    }
                }
            }
        }
        return codes.toList()
    }
}
