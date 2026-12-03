# Tisseria Developers

Site privé pour appeler les API Tisseria via la gateway. Le contenu publié est en anglais.

## Lancer

Node 20 ou plus.

```bash
cd tisseria-docs
npm install
npm run dev
```

Ouvre http://localhost:3000.

```bash
npm run build
npm start
```

## Déployer

Le dépôt git est le monorepo. Sur Vercel :

1. Importer le repo.
2. **Root Directory** : `tisseria-docs`.
3. Framework : Next.js. Les commandes par défaut (`npm install`, `npm run build`) suffisent.
4. Avant de partager l’URL, activer **Deployment Protection** (Vercel Authentication ou un mot de passe). Le site porte `noindex`, ce n’est pas un contrôle d’accès.

Aucun secret n’est requis pour builder le site. Les références OpenAPI sont statiques et n’appellent pas IAM.

## Ajouter un module

Voir la page [Add a module](http://localhost:3000/docs/add-a-module) une fois le site lancé, ou `content/docs/add-a-module.mdx`. Déposer un OpenAPI dans `public/openapi/`, deux pages MDX, une ligne dans `content/docs/modules/meta.json`.

Les notes de conception dans `spec/` ne sont pas l’application.
