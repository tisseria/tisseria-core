kind: KSL
IsNew: true
related_specs:
  - services/tisseria-security-catalog/modules/catalog/catalog-format.spec.ksl

ksl_levels: [spec]

output_paths:
  spec: services/tisseria-security-catalog/modules/catalog/catalog-publication.spec.ksl

## description

Pipeline publication vers IAM. Sorties T2 : scripts CI, client HTTP pipeline, configuration exemple (sans secrets). **Strategies** : `Hexagonal`, tests contrat avec stub IAM.

**Depends (livraison) :** IAM spec `catalog-import` pour alignement payload — pas de `related_specs` cross-repo KSL.