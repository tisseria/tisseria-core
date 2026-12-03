# Exemple autonome — Order Service
Lire `prompts/intention.md`, puis `src/main/resources/openapi.yaml`, puis domain → application → infra → tests. Les scénarios partagés sont dans OrderUseCase. UT utilise un vrai workflow et un stockage concurrent en mémoire ; IT utilise HTTP réel et Mongo isolé. L'identifiant Mongo `_id` garantit l'insertion atomique sans écrasement. Aucun mock. Pas de Populator artificiel pour trois champs immuables : Converter suffit ; voir la référence mapping-validation pour les mappings composites.

## Exécution candidate
Java 21, Maven, Docker pour IT. Vérifier la disponibilité de Boot 4.2 et la compatibilité du générateur Kotlin (configuration Jakarta/Boot 3 candidate, non validée avec Boot 4.2). Ne pas modifier les sources générées : ajuster la configuration si les signatures diffèrent.

```sh
mvn clean test
mvn verify
```

Pour un démarrage local avec Mongo dédié : `SPRING_MONGODB_URI=mongodb://localhost:27017/order_example mvn spring-boot:run`.

Exemple pédagogique sans sécurité ni données réelles. Pas de transaction multi-document nécessaire. Ne pas le déployer tel quel. Les dépendances Maven et la génération OpenAPI n'ont pas été vérifiées dans cet environnement ; voir VALIDATION.md. Les versions sont des candidats, pas une matrice certifiée. Le harness est partagé pendant le processus de test et nettoyé par Testcontainers à sa fin.
