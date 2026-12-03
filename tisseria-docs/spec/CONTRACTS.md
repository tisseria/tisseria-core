# Contrats

Le portail affiche un contrat consommateur : les chemins et les hosts de la gateway. Le fichier OpenAPI du service reste intact dans son dépôt. La projection est un artefact de build, relue dans la PR. Elle n'est pas une édition silencieuse de la source.

## Projection

Pour chaque module `stable` ou `draft` :

1. Lire le fichier désigné par `contract.path`.
2. Vérifier `info.version` contre `contract.version`.
3. Retirer les opérations dont le chemin commence par un `excludePathPrefixes`, ou dont le tag est dans `excludeTags`.
4. Ne garder que les opérations qui portent un tag de `includeTags`.
5. Échouer si une opération du fichier source n'a été ni gardée ni retirée par une règle explicite. Deux modules peuvent se partager un fichier ; chaque opération doit matcher exactement un module, ou une exclusion globale.
6. Réécrire les chemins selon `facade`.
7. Remplacer `servers` par les hosts du module. Base locale connue : `http://api.tisseria.com:8888` et `http://escalia.api.tisseria.com:8888`.
8. Pour `productFrom: host`, retirer le paramètre de chemin fourni par le host (`productCode` sur le catalogue).
9. Écrire `contracts/consumer/<id>.openapi.yaml` avec `info.version`, le chemin source et le checksum de la copie vendor.

Scalar lit uniquement `contracts/consumer/`. Les références réseau non présentes dans le fichier vendor sont refusées. Les références relatives nécessaires sont embarquées dans le fichier consommé, ou le build échoue.

## Vendor

Tant que les contrats vivent dans le monorepo, la PR de mise à jour copie la source vers `contracts/vendor/<id>.openapi.yaml` et pose le sha256 dans le manifeste. Pas de synchronisation à chaque visite.

Sources actuelles :

| Module | Fichier |
| --- | --- |
| `identity`, `access` | `tisseria-iam-service/src/main/resources/openapi.yaml` (`0.1.0`) |
| `catalog` | `tisseria-security-catalog/src/main/resources/openapi.yaml` (`1.0.0`) |

Quand un emplacement versionné existe (dépôt de contrats ou ref git immutable), `contract.source` passe à `git` avec `repository`, `path` et `ref`. Le checksum reste calculé sur les octets importés. Les credentials de lecture ne sont pas embarqués dans le site. Les chemins et les refs ne sont pas inventés : s'ils manquent, le script documente le prérequis et s'arrête.

## Provenance

Chaque page de référence affiche l'identifiant du module, `info.version`, le checksum vendor et le mode de façade. Une différence entre le fichier source et le checksum commité casse le build.

## Hors projection

Opérations internes, secrets, URL de pool Cognito, clés de signature. Le guide backend renvoie au contrat JWT de `tisseria-security-catalog/docs/PRODUCT-JWT-SECURITY.md` pour les claims ; il ne duplique pas la configuration d'environnement.
