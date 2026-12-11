package com.tisseria.securitycatalog.infra.secondary.yaml

import com.tisseria.securitycatalog.domain.model.ProductCatalog
import com.tisseria.securitycatalog.domain.model.acl.AclModuleModel
import com.tisseria.securitycatalog.domain.model.acl.AclSubModuleModel
import com.tisseria.securitycatalog.domain.model.acl.ProductAclFileModel
import com.tisseria.securitycatalog.domain.spi.ProductCatalogRepositorySpi
import com.tisseria.securitycatalog.infra.converter.AclFileToProductCatalogConverter
import org.springframework.core.io.ResourceLoader
import org.springframework.stereotype.Component
import org.yaml.snakeyaml.Yaml

@Component
class YamlProductCatalogRepository(
    private val resourceLoader: ResourceLoader,
    private val aclFileToProductCatalogConverter: AclFileToProductCatalogConverter,
) : ProductCatalogRepositorySpi {

    private val yaml = Yaml()
    private val cache = mutableMapOf<String, ProductCatalog>()

    override fun listProductCodes(): List<String> =
        KNOWN_PRODUCTS.filter { findByProductCode(it) != null }

    override fun findByProductCode(productCode: String): ProductCatalog? {
        val code = productCode.lowercase()
        cache[code]?.let { return it }
        val path = "classpath:datas/products/$code.yml"
        val resource = resourceLoader.getResource(path)
        if (!resource.exists()) return null
        val fileModel = resource.inputStream.use { parseProductFile(it, code) }
        val catalog = aclFileToProductCatalogConverter.convertFile(fileModel)
        cache[code] = catalog
        return catalog
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseProductFile(input: java.io.InputStream, fallbackCode: String): ProductAclFileModel {
        val root = yaml.load<Map<String, Any?>>(input) ?: emptyMap()
        val commercial = (root["commercialBindings"] as? Map<*, *>)?.mapNotNull { (k, v) ->
            k?.toString()?.let { key -> v?.toString()?.let { key to it } }
        }?.toMap() ?: emptyMap()
        val modulesRaw = root["modules"] as? List<Map<String, Any?>> ?: emptyList()
        return ProductAclFileModel(
            productCode = root["productCode"]?.toString()?.lowercase() ?: fallbackCode,
            displayName = root["displayName"]?.toString(),
            catalogVersion = root["catalogVersion"]?.toString(),
            schemaVersion = root["schemaVersion"]?.toString(),
            commercialBindings = commercial,
            modules = modulesRaw.map(::parseModule),
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseModule(row: Map<String, Any?>): AclModuleModel {
        val subs = row["subModules"] as? List<Map<String, Any?>> ?: emptyList()
        return AclModuleModel(
            module = row["module"]?.toString() ?: "",
            subModules = subs.map { sub ->
                AclSubModuleModel(
                    id = sub["id"]?.toString() ?: "",
                    name = sub["name"]?.toString() ?: "",
                    permissions = (sub["permissions"] as? List<*>)?.map { it.toString() } ?: emptyList(),
                )
            },
        )
    }

    companion object {
        const val PRODUCTS_BASE = "datas/products"
        private val KNOWN_PRODUCTS = listOf("tisseria", "escalia", "docflow")
    }
}