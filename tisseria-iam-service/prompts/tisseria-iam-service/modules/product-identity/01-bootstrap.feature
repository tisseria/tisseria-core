## Description

Bootstrap plateforme Tisseria. Strategies : Hexagonal, FluentCaseTest.


Initialiser l’instance IAM pour le produit plateforme **Tisseria** : enregistrer le produit interne, préparer l’espace administratif minimal et l’ancrage du **premier** catalogue (souvent import manuel ou bundle interne approuvé avant pipeline Security Catalog complet).

Ce n’est pas un import générique multi-produit : c’est le **socle one-shot** (ou rejouable en environnement vierge) qui rend l’administration IAM utilisable.

## Objectif

- Créer / garantir l’existence du produit `tisseria` (code stable, minuscules — conventions de codes).
- Amorcer le client tenant interne administratif si prévu (CDC ADM-01/02 — texte partiel dans PDF, recette AC-02).
- Ne pas ouvrir de failles : pas de super-admin implicite sur tous les produits consommateurs.

## Entrées

- Configuration environnement (secrets Vault).
- Bundle catalogue interne minimal (permissions admin plateforme) ou chemin d’import ultérieur explicite.

## Sorties attendues

- Produit plateforme enregistré avec identifiant stable.
- Journal d’audit technique de bootstrap (si service audit non prêt : log structuré local **acceptable en dev** — **à clarifier**).

## Règles

- Idempotent sur réexécution en environnement déjà initialisé (no-op ou rapport).
- Fail-closed : échec partiel ne laisse pas un produit « à moitié » sans signal explicite.

## Critères

- AC-02 (référence CDC) ; ADM-01/02 (codes cités — détail diagramme non extrait du PDF).

## Points à clarifier

- Contenu exact du catalogue bootstrap vs import depuis security-catalog.
- Stratégie multi-environnement (dev/prod) pour re-bootstrap.

## Références

`product-registration`, `catalog-import`

## Stack

Java **25** (LTS) · Spring Boot **4.2** · Maven · monolithe hexagonal.
Interdit : Kotlin, Gradle. Même stack que `tisseria-security-catalog` et `tisseria-iam-lib`.
