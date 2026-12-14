package com.tisseria.iam.infra.secondary.catalog

import com.tisseria.iam.domain.model.CatalogPermission
import com.tisseria.iam.domain.model.CatalogSnapshot
import com.tisseria.iam.domain.model.EntitlementKind
import com.tisseria.iam.domain.model.EntitlementRequirement
import com.tisseria.iam.domain.model.PermissionCommercialRule
import com.tisseria.iam.domain.model.ProductPermissionCatalog
import com.tisseria.iam.domain.spi.CatalogSnapshotSpi
import com.tisseria.iam.domain.spi.PermissionCatalogSpi
import org.slf4j.LoggerFactory
import org.springframework.web.client.RestClient
import tools.jackson.databind.ObjectMapper

class HttpCatalogSnapshot(
  private val catalog: RestClient,
  private val objectMapper: ObjectMapper,
) : CatalogSnapshotSpi, PermissionCatalogSpi {
  override fun findCatalog(productId: String): ProductPermissionCatalog? {
    val snapshot = find(productId) ?: return null
    val rules =
      snapshot.permissions.mapNotNull { permission ->
        val feature = permission.commercialFeature ?: return@mapNotNull null
        permission.code to
          PermissionCommercialRule(
            permission = permission.code,
            requiredEntitlements = setOf(EntitlementRequirement(feature, EntitlementKind.OPTION)),
          )
      }.toMap()
    return ProductPermissionCatalog(productId = snapshot.productId, rulesByPermission = rules)
  }

  override fun listProductCodes(): List<String> {
    val body = getJson("/api/v1/products") ?: return emptyList()
    return (body["productCodes"] as? List<*>)
      .orEmpty()
      .mapNotNull { it?.toString()?.trim()?.lowercase()?.ifEmpty { null } }
      .distinct()
  }

  fun snapshots(): List<CatalogSnapshot> = listProductCodes().mapNotNull { find(it) }

  override fun find(productId: String): CatalogSnapshot? {
    val product = productId.trim().lowercase()
    val body = getJson("/api/v1/products/$product/permissions") ?: return null
    val version = body["catalogVersion"]?.toString().orEmpty()
    val permissions =
      (body["permissions"] as? List<*>).orEmpty().mapNotNull { entry ->
        val fields = entry as? Map<*, *> ?: return@mapNotNull null
        val code = fields["code"]?.toString()?.trim().orEmpty()
        if (code.isEmpty()) {
          null
        } else {
          CatalogPermission(code = code, commercialFeature = fields["commercialFeature"]?.toString()?.trim()?.ifEmpty { null })
        }
      }
    return CatalogSnapshot(productId = product, version = version, permissions = permissions)
  }

  private fun getJson(path: String): Map<*, *>? {
    return try {
      catalog.get().uri(path).exchange { _, response ->
        val status = response.statusCode.value()
        when (status) {
          404 -> null
          200 -> objectMapper.readValue(response.bodyTo(String::class.java), Map::class.java)
          else -> {
            log.warn("iam.catalog.fetch_failed uri={} status={}", path, status)
            null
          }
        }
      }
    } catch (ex: Exception) {
      log.warn("iam.catalog.fetch_failed uri={}", path, ex)
      null
    }
  }

  companion object {
    private val log = LoggerFactory.getLogger(HttpCatalogSnapshot::class.java)
  }
}
