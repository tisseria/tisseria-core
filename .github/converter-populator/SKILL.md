---
name: converter-populator
description: >-
  Boundary converters Kotlin pour Tisseria : mapping pur entre domaine et
  représentations externes (OpenAPI, fichier, persistence). À utiliser dès
  qu'un mapping DTO ou converter infra est créé ou modifié.
---
# Boundary converter (Kotlin)

Enfant de l'architecture hexagonal. **Un converter = une classe `@Component` dans `infra.converter`** avec une ou plusieurs méthodes `convert` (ou le nom public déjà en place). Mapping pur : pas de réseau, pas de base, pas de règle métier.

Références : `tisseria-security-catalog` (`ProductPermissionsOpenApiConverter`), `tisseria-iam-service` (`HumanLoginOpenApiConverter`).

## Quand l'appliquer

Toute conversion entre deux représentations à la frontière infra : requête/réponse OpenAPI, fichier ACL, document de persistance.

Ne pas l'appliquer à :

- un `org.springframework.core.convert.converter.Converter` de framework (JWT Spring Security, enum généré OpenAPI)
- un mapper domaine ↔ modèle SPI dans `domain.mapper`
- une classe vide « au cas où »

## Emplacement

| Frontière | Package |
| --- | --- |
| HTTP / OpenAPI / fichier lu par l'adapter | `infra.converter` |
| Document ou DTO de persistance | `infra.secondary` (ou converter dédié nearby) |
| Domaine ↔ SPI | `domain.mapper` |

## Forme

```kotlin
@Component
class ProductPermissionsOpenApiConverter {
    fun convert(result: ProductPermissionsResult): ProductPermissionsResponse =
        ProductPermissionsResponse(
            productCode = result.productCode,
            // ...
        )
}
```

Plusieurs mappings pour le même délégué REST : **une façade** avec plusieurs méthodes (`convert`, `convertAuthenticated`, `toChallengeResponse`, etc.), éventuellement des `private fun` pour garder la lecture.

## Règles

1. Le contrôleur ou le delegate **n'appelle que** le converter, jamais de mapping inline.
2. Aucun DTO OpenAPI dans le domaine. Aucune lecture, aucun secret fournisseur dans la conversion.
3. Règles métier et rejets spec → `domain.validator` ; le converter ne fait que construire les types.
4. Façade volumineuse acceptable ; **pas** de couche générique type Populator/Converter chaîné sauf besoin documenté d'enrichissement multi-étapes (voir `mapping-validation.md`).
5. Suivre le style du module (`@Component` ou `@Bean` en config). Pas de Spring dans `domain` ni `application`.

## Contrôle

- Recompiler le module touché ; tests HTTP / FluentCase sur le chemin concerné.
- Pas de valeur métier inventée pour un champ absent.