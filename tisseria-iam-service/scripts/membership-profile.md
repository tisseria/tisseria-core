# Enrichir un profil Membership existant

Sélectionner la base IAM dans la connexion mongosh. Les valeurs ci-dessous sont des exemples à remplacer par des données vérifiées.

Équivalent manuel pour le membership `6d032989-133e-4f03-852f-28cdc45e4145` (ne complète que les champs manquants) : éditer `scripts/patch-membership-profile-missing.js`, puis :

```sh
mongosh <ta-base-iam> --file scripts/patch-membership-profile-missing.js
MEMBERSHIP_PROFILE_APPLY=1 mongosh <ta-base-iam> --file scripts/patch-membership-profile-missing.js
```

Upsert direct si vous écrasez volontairement toutes les valeurs :

```javascript
db.membership.updateOne(
  { productId: 'tisseria', tenantId: 'local', membershipId: '6d032989-133e-4f03-852f-28cdc45e4145' },
  {
    $set: {
      username: 'andre',
      firstName: 'André',
      lastName: 'Dupont',
      phoneNumber: '+33600000000',
    },
  },
  { upsert: false },
);
```

`/auth/me` renvoie le `membershipId` de l'adhésion active et son profil (`username`, `firstName`, `lastName`). Le subject Cognito n'est pas dans cette réponse. Les champs profil côté IAM sont `username`, `firstName`, `lastName`, `phoneNumber`.

Script générique (écrase uniquement les différences) :

```sh
export MEMBERSHIP_PROFILE_JSON='{"productId":"tisseria","tenantId":"local","membershipId":"EXEMPLE","username":"Andre","firstName":"André","lastName":"Exemple"}'
mongosh iam --file scripts/enrich-user-membership.js
MEMBERSHIP_PROFILE_APPLY=1 mongosh iam --file scripts/enrich-user-membership.js
unset MEMBERSHIP_PROFILE_JSON
```

Le premier appel ne modifie rien. Le second met à jour uniquement les champs du profil qui diffèrent ; relancer avec les mêmes valeurs ne provoque aucune écriture. Omettre `phoneNumber` le laisse inchangé. Le script journalise les noms des champs, pas leurs valeurs.

Cette opération directe ne publie ni événement Outbox ni entrée d’audit applicative. Consigner l’intervention dans le journal d’exploitation. Aucun rôle, état ou identifiant de sécurité n’est modifié ; le Backoffice relit le profil au prochain chargement de session. Éviter les mises à jour concurrentes du même membership depuis l’application.

Ne pas utiliser ce script pour attribuer des accès. Le dépôt ne contient pas encore de modèle persistant d’éligibilité interproduit distinct des memberships et des rôles : écrire directement des memberships ne serait pas une migration équivalente.

## Nouveaux comptes

Le backend du produit transmet au provisioning `membershipUsername`, `firstName`, `lastName` et éventuellement `phoneNumber`. Dès qu’un champ de profil est transmis, les trois premiers sont obligatoires et ne peuvent pas être blancs. Les anciens clients peuvent omettre le bloc de profil. Le champ historique `username` reste le nom technique envoyé à Cognito ; ne pas le remplir avec le nom métier. Le client Kotlin `OpenAccount` expose les nouveaux champs ; ne pas appeler le provisioning machine directement depuis le navigateur.
