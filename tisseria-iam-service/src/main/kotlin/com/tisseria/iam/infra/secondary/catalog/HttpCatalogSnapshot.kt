package com.tisseria.iam.infra.secondary.catalog

import com.tisseria.iam.domain.model.CatalogPermission
import com.tisseria.iam.domain.model.CatalogSnapshot
import com.tisseria.iam.domain.model.EntitlementKind
import com.tisseria.iam.domain.model.EntitlementRequirement
import com.tisseria.iam.domain.model.PermissionCommercialRule
import com.tisseria.iam.domain.model.ProductPermissionCatalog
import com.tisseria.iam.domain.spi.CatalogSnapshotSpi
import com.tisseria.iam.domain.spi.PermissionCatalogSpi
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import tools.jackson.databind.ObjectMapper

class HttpCatalogSnapshot(
  private val baseUrl: String,
  private val objectMapper: ObjectMapper,
  private val http: HttpClient = HttpClient.newHttpClient(),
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

  override fun find(productId: String): CatalogSnapshot? {
    val product = productId.trim().lowercase()
    val request =
      HttpRequest.newBuilder(URI.create("${baseUrl.trimEnd('/')}/api/v1/products/$product/permissions"))
        .GET()
        .build()
    val response = http.send(request, HttpResponse.BodyHandlers.ofString())
    if (response.statusCode() == 404) {
      return null
    }
    if (response.statusCode() != 200) {
      throw IllegalStateException("Catalog responded ${response.statusCode()}")
    }
    val body = objectMapper.readValue(response.body(), Map::class.java)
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
}
