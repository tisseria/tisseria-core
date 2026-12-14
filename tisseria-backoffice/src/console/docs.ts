import { iamConfig } from '@/src/iam/client';
import type { Guide } from '@/src/ui';

// Only pages that exist in tisseria-docs/content/docs/{en,fr}. Missing guides are listed in docs/ui-refactor.md.
const pages = {
  home: { path: '', fr: 'Tisseria Developers', en: 'Tisseria Developers' },
  iam: { path: '/docs/iam', fr: 'IAM : identités et accès', en: 'IAM: identities and access' },
  tokens: { path: '/docs/iam/backend/tokens', fr: 'Jetons et contexte d’accès', en: 'Tokens and access context' },
  invalidation: { path: '/docs/iam/backend/invalidation', fr: 'Invalidation des sessions', en: 'Session invalidation' },
  catalog: { path: '/docs/catalog', fr: 'Security Catalog', en: 'Security Catalog' },
  addModule: { path: '/docs/add-a-module', fr: 'Ajouter un module au catalogue', en: 'Add a catalog module' },
  registerProduct: { path: '/docs/products/register-a-product', fr: 'Enregistrer un produit', en: 'Register a product' },
  playgroundRoles: { path: '/docs/playground/roles', fr: 'Playground : rôles', en: 'Playground: roles' },
  playgroundSignIn: { path: '/docs/playground/sign-in', fr: 'Playground : connexion et MFA', en: 'Playground: sign-in and MFA' },
} as const;

export type DocPage = keyof typeof pages;

export function docUrl(page: DocPage, en: boolean): string | null {
  const base = iamConfig().docsBaseUrl;
  if (!base) return null;
  const { path } = pages[page];
  if (!path) return en ? base : `${base}/fr`;
  return en ? `${base}${path}` : `${base}/fr${path}`;
}

export function guides(en: boolean, ...keys: DocPage[]): Guide[] {
  return keys.flatMap((key) => {
    const href = docUrl(key, en);
    return href ? [{ label: en ? pages[key].en : pages[key].fr, href }] : [];
  });
}
