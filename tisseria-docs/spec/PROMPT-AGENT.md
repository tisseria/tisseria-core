# Prompt agent

Tu réalises le portail privé Tisseria Developers dans ce dépôt. Lis `README.md` et les fichiers de `spec/`. Les manifestes dans `modules/` font partie du contrat d'extension. Inspecte le monorepo avant de modifier quoi que ce soit, en particulier :

- `tisseria-iam-service/src/main/resources/openapi.yaml`
- `tisseria-security-catalog/src/main/resources/openapi.yaml`
- `tisseria-api-gateway/src/main/resources/application.yml`
- `tisseria-api-gateway/README.md` et `tisseria-api-gateway/docs/LOCAL-SETUP.md`
- `tisseria-security-catalog/docs/PRODUCT-JWT-SECURITY.md`

Crée l'application ici. Ne copie pas le portail documentaire Multiflex. Ne modifie pas les contrats sources des services.

1. Vérifie la compatibilité des versions Next.js, Fumadocs, Scalar et shadcn/ui. Verrouille un jeu compatible. Signale un écart avant de remplacer une technologie du brief.
2. Implémente le shell : navigation générée depuis les manifestes `stable`, recherche, thèmes, pages plateforme et pages de module. Contenu publié en anglais. Pas de base ni de CMS.
3. Implémente la copie vendor, la projection consommateur et la validation décrites dans `spec/CONTRACTS.md`. Pose les checksums réels. N'invente pas de ref git ni de credential. Documente le prérequis s'il manque.
4. Intègre Scalar sur `contracts/consumer/` uniquement, sans appel réseau. Les exemples utilisent les hosts gateway.
5. Implémente le playground Auth comme rejeu de fixtures validées. N'écris pas de moteur de règles pour l'accès effectif. Laisse `playground: false` sur `access` et `catalog` tant que les fixtures n'existent pas.
6. Génère `llms.txt` et `llms-full.txt` depuis les guides autorisés et les manifestes. Protège toutes les routes et ces fichiers. Ne déploie pas publiquement.
7. Exécute lint, typecheck, tests, build. Fournis dans le README applicatif les commandes, les décisions, les limites, les résultats réellement obtenus et les dépendances manquantes. Ne prétends pas avoir appelé Cognito, IAM ou la gateway si ce n'est pas le cas.

Critères : un développeur appelle les bons hosts et chemins sans ouvrir le code IAM ; un module nouveau s'ajoute par un manifeste, deux guides et un contrat ; les simulations ne divergent pas des schémas ; les routes `/internal/` sont absentes du site ; aucun secret n'est présent dans le client.
