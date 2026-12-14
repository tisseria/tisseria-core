# language: fr
Fonctionnalité: Administrer les accès aux produits
  Le Backoffice présente les produits enregistrés et les clients de chaque produit
  à un administrateur habilité, sans confondre leur existence avec un droit d’accès.
  Une identité authentifiée conserve son profil et peut recevoir plusieurs périmètres.

  Scénario: Accorder un accès à des clients précis sans accorder de permissions
    Soit une identité Tisseria et un administrateur habilité sur les clients A et C d’Escalia
    Quand l’administrateur enregistre un accès limité aux clients A et C
    Alors l’arbre « Accès aux produits » présente Escalia en état partiel
    Et le sélecteur de contexte propose A et C mais pas B
    Et aucune permission effective supplémentaire ne découle de cet accès seul

  Scénario: Distinguer une sélection complète d’un accès global
    Soit un produit dont tous les clients existants sont explicitement autorisés
    Quand un nouveau client est créé dans ce produit
    Alors ce client n’est pas autorisé pour le périmètre explicite
    Et il est inclus dans un périmètre global attribué séparément

  Scénario: Présenter chaque client connu et le rôle déjà porté sans grant
    Soit un collaborateur qui a ouvert un client d’un produit et y porte le rôle principal
    Et aucun grant inter-produits n’autorise ce client
    Quand un administrateur global consulte l’accès aux produits de ce collaborateur
    Alors la réponse liste les clients connus de ce produit
    Et ce client est activé avec le rôle principal
    Et un siège créé par cet accès porte l’origine PLATFORM_GRANT
    Et l’annuaire du produit ne le présente pas
    Et un client sans membership ni grant reste désactivé
    Et un administrateur limité à un client ne voit que ce client

  Scénario: Refuser une attribution hors périmètre
    Soit un administrateur habilité uniquement sur le client A
    Quand il demande un accès global ou un accès au client B
    Alors IAM refuse l’opération avec le statut 403
    Et aucun accès n’est modifié

  Scénario: Révoquer un accès pendant une session active
    Soit un utilisateur actif dans un contexte produit et client autorisé
    Quand un administrateur habilité révoque cet accès
    Alors IAM refuse les opérations suivantes dans ce contexte sans attendre l’expiration du jeton
    Et le Backoffice signale que le contexte n’est plus disponible
