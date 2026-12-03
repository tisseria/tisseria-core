kind: KSL
IsNew: true
related_specs: []

ksl_levels: [spec]

output_paths:
  spec: services/tisseria-security-catalog/modules/catalog/catalog-format.spec.ksl

## description

Format JSON catalogue, validateurs CI, fixtures fictives. **Strategies** attendues : `Hexagonal` (ports validateur), tests `FluentCaseTest` sur règles de validation.

Pas de serveur HTTP — sorties = outillage + docs du format.