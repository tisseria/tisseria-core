package com.tisseria.securitycatalog.testutil.fixture

import com.tisseria.securitycatalog.domain.api.result.ProductPermissionsResult
import com.tisseria.securitycatalog.domain.model.PermissionEntry
import com.tisseria.securitycatalog.domain.model.ProductCatalog
import org.json.JSONArray
import org.json.JSONObject

/**
 * Données catalogue alignées sur `src/main/resources/datas/products/escalia.yml`
 * (ordre modules / permissions identique au flatten YAML).
 */
object CatalogFixtures {

    private val escaliaProductShell = ProductCatalog(
        productCode = "escalia",
        displayName = "Escalia",
        catalogVersion = "1.0.2",
        schemaVersion = "1.0",
        permissions = emptyList(),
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

    private val financePaiementsRead = PermissionEntry(
        module = "finance",
        moduleKey = "finance",
        subModule = "Paiements",
        subModuleKey = "finance::paiements",
        code = "payments-read",
        label = "Payments read",
        action = "READ",
    )

    private val automatisationOcrRead = PermissionEntry(
        module = "automatisation",
        moduleKey = "automatisation",
        subModule = "OCR",
        subModuleKey = "automatisation::ocr",
        code = "ocr-read",
        label = "Ocr read",
        action = "READ",
    )

    private val financeRapportsExport = PermissionEntry(
        module = "finance",
        moduleKey = "finance",
        subModule = "Rapports",
        subModuleKey = "finance::rapports",
        code = "reports-export",
        label = "Reports export",
        action = "EXPORT",
        commercialFeature = "REPORTING",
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
        membershipAdmin,
        membershipAdmin.copy(code = "memberships-create", label = "Memberships create", action = "WRITE"),
        membershipAdmin.copy(code = "memberships-suspend", label = "Memberships suspend", action = "WRITE"),
        membershipAdmin.copy(code = "memberships-activate", label = "Memberships activate", action = "WRITE"),
        membershipAdmin.copy(code = "memberships-remove", label = "Memberships remove", action = "DELETE"),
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
        immobilierBauxLeaseRead.copy(
            code = "leases-create",
            label = "Leases create",
            action = "WRITE",
        ),
        immobilierBauxLeaseRead.copy(
            code = "leases-delete",
            label = "Leases delete",
            action = "DELETE",
        ),
        financePaiementsRead,
        automatisationOcrRead,
        automatisationOcrRead.copy(
            code = "ocr-execute",
            label = "Ocr execute",
            action = "EXECUTE",
            commercialFeature = "OCR",
        ),
        financeRapportsExport,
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