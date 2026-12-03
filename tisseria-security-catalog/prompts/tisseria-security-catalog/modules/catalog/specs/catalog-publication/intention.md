# Intention - catalog-publication

## Objectif

Definir la publication d'un catalogue valide vers IAM par pipeline CI/CD.
Le depot catalogue ne publie rien manuellement dans IAM.
La publication passe uniquement par l'API REST `catalog-import` de IAM.

## Acteurs

- Equipe produit: propose une evolution du catalogue via PR Git.
- Gouvernance Tisseria: approuve la publication.
- Pipeline CI/CD: valide, assemble, publie, journalise.
- IAM `catalog-import`: controle integrite, importe de facon atomique, rejette les incoherences.

## Flux nominal

1. Une PR modifie des fichiers sous `products/<productCode>/`.
2. La CI execute les validateurs `catalog-format`.
3. Apres merge autorise, la publication est declenchee.
4. Le pipeline assemble un bundle (`productCode`, `catalogVersion`, `schemaVersion`, `integrity` et fichiers).
5. Le pipeline appelle IAM via REST avec authentification technique de pipeline.
6. IAM retourne succes ou rejet explicite.
7. Le pipeline trace correlation, resultat et details d'erreur.

## Regles metier et securite

- Idempotence: republier meme `productCode` + `catalogVersion` + `integrity` ne doit pas changer l'etat.
- Atomicite: si import IAM echoue, aucun etat partiel ne doit etre applique.
- Aucun secret dans Git: secrets via Vault/secret manager CI.
- Aucune attribution automatique de nouveaux droits commerciaux aux tenants.
- Le contrat REST doit etre aligne avec l'intention IAM `catalog-import`.

## Echecs attendus

- Validation format en erreur: arret avant appel IAM.
- IAM indisponible: retries bornes puis echec observable.
- IAM rejette incoherence: echec publication, correction requise.
- Publications concurrentes: une seule publication effective, autre no-op ou echec idempotent.

## Effets IAM et cache

Un import reussi cote IAM peut declencher l'invalidation des AccessContext affectes.
Le catalogue ne publie pas d'evenement metier de contexte.

## Tests attendus

- Tests de pipeline en dry-run avec mock/stub IAM.
- Tests idempotence.
- Tests de rejet d'incoherence.
- Tests de contrat REST sur payload publication.

## Points ouverts

- Auth technique precise du pipeline vers IAM (mTLS, JWT service, autre).
- Regle de declenchement publication (merge principal ou release tag).
- OpenAPI finale de `catalog-import`.

## References

CDC CAT-04.
