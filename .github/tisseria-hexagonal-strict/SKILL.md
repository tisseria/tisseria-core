---
name: tisseria-hexagonal-strict
description: Construire et maintenir des backends Kotlin hexagonaux stricts à partir d’intentions, avec OpenAPI contract-first, ports Api/Spi, Mongo explicite et FluentCaseTest sans mocks.
---
# Standard backend autonome
Lire obligatoirement `references/architecture.md`, `references/materialization.md`, `references/testing.md` et `references/mapping-validation.md` avant toute implémentation. Hexagonal est la stratégie mère de toute capacité métier, HTTP ou interne. Ses enfants obligatoires sont les ports et workflows, Validator (si règles), Converter/Populator (si frontière de représentation — skill `converter-populator`), FluentCaseTest et les principes SOLID/DIY/DRY/KISS/YAGNI. Ne pas créer de composants vides. Hexagonal-Service est une variante interne, pas une architecture concurrente.

Stack : Kotlin, Maven, Spring Boot 4.2 (vérifier disponibilité et compatibilité, signaler tout blocage), Spring MVC, OpenAPI 3, MongoTemplate/driver explicite ; JDBC explicite si SQL prescrit. Aucun JPA, WebFlux, mock ou dépendance framework dans le domaine et l’application. Coroutines seulement si justifiées et compatibles avec les transactions. Ne jamais remplacer une version prescrite silencieusement.

Lire `references/contracts-persistence.md` pour les contrats HTTP et la persistance. Consulter `references/selection.md` pour choisir les stratégies conditionnelles. Les fiches dans `references/strategies/` sont des compléments ; les règles du présent Skill et des références obligatoires prévalent. Les exemples Kotlin sont illustratifs, non des règles métier. Aucun chemin absolu, moteur de génération ou projet externe nécessaire.

Pour chaque spec : lire intentions et parents, résoudre dépendances, concevoir OpenAPI si exposition HTTP, construire domaine/ports/workflows/adapters, assembler, compiler et tester. Ne pas inventer de règles ni masquer un blocage. Rapporter les fichiers modifiés, commandes réellement exécutées, résultats, écarts et décisions. Ne jamais déclarer une spec validée sans preuve.

## Exemple autonome
Consulter `examples/order-service/README.md` et son intention pour un parcours contract-first complet. Réutiliser les frontières et la stratégie de tests, jamais les règles métier de cet exemple. Vérifier les limites dans `examples/order-service/VALIDATION.md`.
