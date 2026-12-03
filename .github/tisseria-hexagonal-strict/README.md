# Skill Tisseria autonome — v1.0 candidate
Installer le dossier entier dans le répertoire de Skills de l’agent. Le fichier SKILL.md est le point d’entrée. Les références normatives sont autonomes ; les 39 fiches héritées sont conservées comme documentation secondaire, pas comme instructions exécutables. Aucun projet externe nécessaire.

Exemple de mission : « Applique tisseria-hexagonal-strict aux intentions du module demandé, matérialise les specs dans l’ordre des dépendances, définis OpenAPI lorsque nécessaire et exécute les tests FluentCaseTest sans mocks. »

Corrections : ports et DTO séparés, workflows hors domaine, mapping HTTP hors cœur, SPI distincts conservés, variante interne sous la mère, tests sans mocks étendus aux capacités internes, outbox Mongo compatible, validation contextuelle avant mutation. Les fiches historiques ne sont pas toutes réécrites intégralement ; elles contiennent encore des termes KSL et conventions historiques subordonnés aux règles normatives. Aucun exemple compilable complet ni validation Maven n’a été exécuté. Vérifier Spring Boot 4.2 dans l’environnement cible.

## V1.1
Ajout de `examples/order-service/`, exemple autonome de matérialisation et FluentCaseTest. Voir son README et VALIDATION.md.
