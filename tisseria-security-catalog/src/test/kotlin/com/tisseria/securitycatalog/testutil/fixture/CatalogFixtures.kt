package com.tisseria.securitycatalog.testutil.fixture

import com.tisseria.securitycatalog.domain.api.result.ProductPermissionsResult
import com.tisseria.securitycatalog.domain.model.PermissionEntry
import com.tisseria.securitycatalog.domain.model.ProductCatalog
import org.json.JSONArray
import org.json.JSONObject

/**
 * Données catalogue alignées sur `tisseria-security-catalog-permissions/src/main/resources/datas/products/escalia.yml`
 * (ordre modules / permissions identique au flatten YAML).
 */
object CatalogFixtures {

    private val escaliaProductShell = ProductCatalog(
        productCode = "escalia",
        displayName = "Escalia",
        catalogVersion = "1.0.7",
        schemaVersion = "1.0",
        permissions = emptyList(),
    )

    private val productGrants = PermissionEntry(
        module = "administration",
        moduleKey = "administration",
        subModule = "Product grants",
        subModuleKey = "administration::product-grants",
        code = "cross-product-tenant-grants-manage",
        label = "Cross product tenant grants manage",
        action = "ADMIN",
    )

    private val immobilierBauxLeaseRead = PermissionEntry(
        module = "immobilier",
        moduleKey = "immobilier",
        subModule = "Baux",
        subModuleKey = "immobilier::baux",
        code = "leases-read",
        label = "Leases read",
        action = "READ",
    )

    private val collaboratorsCreate = PermissionEntry(
        module = "administration",
        moduleKey = "administration",
        subModule = "Collaborators",
        subModuleKey = "administration::collaborators",
        code = "collaborators-create",
        label = "Collaborators create",
        action = "WRITE",
    )

    private val membershipAdmin = PermissionEntry(
        module = "administration",
        moduleKey = "administration",
        subModule = "Memberships",
        subModuleKey = "administration::memberships",
        code = "memberships-read",
        label = "Memberships read",
        action = "READ",
    )

    private fun escaliaPermissionEntries(): List<PermissionEntry> = listOf(
        productGrants,
        collaboratorsCreate,
        membershipAdmin,
        membershipAdmin.copy(code = "memberships-create", label = "Memberships create", action = "WRITE"),
        membershipAdmin.copy(code = "memberships-suspend", label = "Memberships suspend", action = "WRITE"),
        membershipAdmin.copy(code = "memberships-activate", label = "Memberships activate", action = "WRITE"),
        membershipAdmin.copy(code = "memberships-remove", label = "Memberships remove", action = "DELETE"),
        membershipAdmin.copy(code = "memberships-edit", label = "Memberships edit", action = "WRITE"),
        membershipAdmin.copy(code = "membership-roles-edit", label = "Membership roles edit", action = "WRITE"),
        membershipAdmin.copy(
            code = "roles-read",
            subModule = "Roles",
            subModuleKey = "administration::roles",
            label = "Roles read",
            action = "READ",
        ),
        membershipAdmin.copy(
            code = "roles-create",
            subModule = "Roles",
            subModuleKey = "administration::roles",
            label = "Roles create",
            action = "WRITE",
        ),
        membershipAdmin.copy(
            code = "roles-edit",
            subModule = "Roles",
            subModuleKey = "administration::roles",
            label = "Roles edit",
            action = "WRITE",
        ),
        immobilierBauxLeaseRead,
    )

    fun escaliaCatalog(): ProductCatalog =
        escaliaProductShell.copy(permissions = escaliaPermissionEntries())

    fun escaliaPermissionsResult(): ProductPermissionsResult =
        escaliaCatalog().toPermissionsResult()

    fun escaliaPermissionsJson(): JSONObject {
        val catalog = escaliaCatalog()
        return JSONObject()
            .put("productCode", catalog.productCode)
            .put("displayName", catalog.displayName)
            .put("catalogVersion", catalog.catalogVersion)
            .put("schemaVersion", catalog.schemaVersion)
            .put("permissions", JSONArray(catalog.permissions.map { it.toJsonObject() }))
    }

    fun productNotFoundJson(productCode: String): JSONObject =
        JSONObject()
            .put("code", "PRODUCT_NOT_FOUND")
            .put("message", "Produit $productCode inconnu")

    /** Fixture HTTP attendue pour un produit connu du catalog de test IT (YAML embarqué). */
    fun permissionsJsonFor(productCode: String): JSONObject? =
        when (productCode.trim().lowercase()) {
            "escalia" -> escaliaPermissionsJson()
            else -> null
        }

    private fun ProductCatalog.toPermissionsResult(): ProductPermissionsResult =
        ProductPermissionsResult(
            productCode = productCode,
            displayName = displayName,
            catalogVersion = catalogVersion,
            schemaVersion = schemaVersion,
            permissions = permissions,
        )

    private fun PermissionEntry.toJsonObject(): JSONObject {
        val document = JSONObject()
            .put("module", module)
            .put("moduleKey", moduleKey)
            .put("subModule", subModule)
            .put("subModuleKey", subModuleKey)
            .put("code", code)
            .put("label", label)
            .put("action", action)
        return commercialFeature?.let { document.put("commercialFeature", it) } ?: document
    }
}