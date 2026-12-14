# tisseria-security-catalog (service unique)

**Un** module Spring Boot : lecture des permissions par produit, comme l’écran *Permissions* du simulateur IAM.

- **GET** `/api/v1/products/{productCode}/permissions`
- Données ACL : `tisseria-security-catalog-permissions/src/main/resources/datas/products/*.yml`, lues au démarrage sur le classpath (`datas/products/{produit}.yml`)
- Conversion : **converters** simples en `infra.converter`, sans MapStruct — chaîne fichier → domaine → API OpenAPI
- Contrat : `openapi.yaml` + **delegatePattern** (`ProductCatalogApiDelegateAdapter` uniquement)
- Sécurité : `spring-boot-starter-security` + `tisseria-iam-lib` — JWT interne Tisseria obligatoire sur `/api/v1/**`

```bash
mvn verify
mvn spring-boot:run
curl -s http://localhost:8080/api/v1/products/escalia/permissions \
  -H "Authorization: Bearer $TISSERIA_INTERNAL_ACCESS_TOKEN" | jq .
```

Écart assumé vs KSL « pas de serveur HTTP » : service read-only demandé explicitement.
