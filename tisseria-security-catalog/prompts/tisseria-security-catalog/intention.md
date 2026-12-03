# Intention — projet tisseria-security-catalog

## Description

**tisseria-security-catalog** est le dépôt Git qui porte les **définitions de sécurité versionnées** par produit Tisseria (permissions hiérarchiques module / sous-module / code, features commerciales, modèles de rôles optionnels). Il fournit la **source normative** que IAM importe ; il ne remplace ni la configuration opérationnelle des forfaits, ni l’évaluation des accès effectifs.

L’équipe produit propose des évolutions ; Tisseria revoit et approuve ; la CI valide le bundle ; un pipeline sécurisé pousse vers l’API **catalog-import** d’IAM. En cas d’échec de publication ou de validation, la dernière version **déjà acceptée par IAM** reste en vigueur côté runtime (détail de rollback IAM : voir spec `catalog-import`).

**Ne pas inventer** de permissions « définitives » à partir du simulateur IAM (`app.js`) : les exemples Escalia/DocFlow/Tisseria dans ce repo restent **explicitement fictifs** jusqu’à validation produit.

## Stack scellée

**Java 25** + **Spring Boot 4.2** + **Maven** (outils validateurs / pipeline sous `catalog/`). Interdit : Kotlin, Gradle.

## Objectifs

- Garantir un format stable, validable et versionné.
- Empêcher suppression silencieuse ou changement de sens d’une permission sans migration explicite.
- Permettre rejeu CI et tests de contrat avec IAM avant promotion.

## Hors périmètre

- Serveur HTTP catalogue, stockage runtime partagé, UI admin catalogue.
- Attribution automatique de nouveaux droits aux tenants existants.
- SDK consommateur ou bibliothèque IAM.

## Références

CDC CAT-01–04 ; Vision §8 Security Catalog ; DCT IAM (import REST, pas d’événement catalogue).