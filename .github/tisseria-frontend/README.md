# Tisseria Frontend V1.0

Monorepo de deux applications Next.js App Router, React, TypeScript, Tailwind CSS 4 et composants locaux suivant les conventions shadcn/ui (Radix, CVA, clsx, tailwind-merge). Mantine retiré. Tisseria est l’entreprise et la plateforme, Escalia un produit distinct.

## Démarrage
Node 22 LTS recommandé. Depuis la racine :

```sh
corepack enable
corepack prepare pnpm@10.11.0 --activate
pnpm install
pnpm dev:console       # http://localhost:3000
# dans un autre terminal
pnpm dev:developers    # http://localhost:3001
pnpm typecheck
pnpm build
```

Si Corepack est absent : installer pnpm 10.11.0 avec npm. Le premier install nécessite Internet. Conserver le lockfile généré dans Git. Aucun secret requis pour la démo.

## Organisation
- `apps/console` : dashboard, produits, clients, utilisateurs, abonnements, statistiques, audit, préférences.
- `apps/developers` : accueil, guides, API Reference, Playground, SDK, changelog.
- `packages/ui` : composants, thèmes, préférences persistées localement, header et motifs.
- `packages/brand` : ressources du brand kit existant.
- `.cursor/skills` : instructions réutilisables pour les agents.
- `docs` : design system, intégration et recette.

Les données sont fictives, la création produit est en mémoire et le playground ne fait aucun appel réseau. Les écrans sont des vues client, pas encore des routes métier indépendantes. Les préférences sont persistées par origine. Aucun backend IAM, BFF opérationnel, authentification ou SDK réel n’est fourni. Les libellés métier de démonstration ne sont pas tous traduits.

## Vérification
Le registre npm était inaccessible dans l’environnement de génération : installation, typecheck complet, build Next et recette navigateur non exécutés. Les sources TS/TSX ont été vérifiées syntaxiquement. Voir `docs/recette.md` avant mise en production. Les composants sont des implémentations locales de style shadcn, pas un export officiel du CLI Studio Admin.
