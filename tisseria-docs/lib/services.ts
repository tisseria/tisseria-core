export type ServiceId = 'iam' | 'job' | 'catalog' | 'playground' | 'platform' | 'products';

export type ServiceShortcut = {
  href: string;
  en: string;
  fr: string;
};

export type ServiceEntry = {
  id: ServiceId;
  href: string;
  nameEn: string;
  nameFr: string;
  summaryEn: string;
  summaryFr: string;
  matchPrefixes: string[];
  shortcuts: ServiceShortcut[];
};

export const SERVICES: ServiceEntry[] = [
  {
    id: 'iam',
    href: '/docs/iam',
    nameEn: 'IAM',
    nameFr: 'IAM',
    summaryEn: 'Sign-in, effective access, roles, provisioning, and gateway JWT verification.',
    summaryFr: 'Connexion, accès effectif, rôles, provisioning et vérification du JWT passerelle.',
    matchPrefixes: ['/docs/iam'],
    shortcuts: [
      { href: '/docs/iam', en: 'Public endpoints', fr: 'Points d’accès publics' },
      { href: '/docs/iam/backend/tokens', en: 'Tokens', fr: 'Jetons' },
      { href: '/docs/iam/backend/invalidation', en: 'Invalidation', fr: 'Invalidation' },
    ],
  },
  {
    id: 'job',
    href: '/docs/job',
    nameEn: 'Job',
    nameFr: 'Job',
    summaryEn: 'Outbox scheduler lines forwarding payloads to configured Kafka topics.',
    summaryFr: 'Planificateurs outbox qui publient les payloads vers les topics Kafka.',
    matchPrefixes: ['/docs/job'],
    shortcuts: [
      { href: '/docs/job', en: 'Configuration', fr: 'Configuration' },
      { href: '/docs/playground/job', en: 'Job playground', fr: 'Playground Job' },
    ],
  },
  {
    id: 'catalog',
    href: '/docs/catalog',
    nameEn: 'Catalog',
    nameFr: 'Catalogue',
    summaryEn: 'Published product ACL and permissions contract resolved by gateway host.',
    summaryFr: 'ACL publiée et contrat de permissions résolu par l’hôte passerelle.',
    matchPrefixes: ['/docs/catalog'],
    shortcuts: [
      { href: '/docs/catalog', en: 'Catalog contract', fr: 'Contrat catalogue' },
      { href: '/docs/playground/catalog', en: 'Catalog playground', fr: 'Playground catalogue' },
    ],
  },
  {
    id: 'playground',
    href: '/docs/playground/sign-in',
    nameEn: 'Playground',
    nameFr: 'Playground',
    summaryEn: 'Simulated end-to-end flows without calling live IAM or Cognito.',
    summaryFr: 'Parcours simulés de bout en bout sans appeler IAM ni Cognito.',
    matchPrefixes: ['/docs/playground'],
    shortcuts: [
      { href: '/docs/playground/registration', en: 'Registration', fr: 'Enregistrement' },
      { href: '/docs/playground/sign-in', en: 'Sign in', fr: 'Connexion' },
      { href: '/docs/playground/call-escalia', en: 'Call Escalia', fr: 'Appeler Escalia' },
      { href: '/docs/playground/catalog', en: 'Catalog', fr: 'Catalogue' },
      { href: '/docs/playground/product-access', en: 'Product access', fr: 'Accès aux produits' },
      { href: '/docs/playground/roles', en: 'Roles', fr: 'Rôles' },
    ],
  },
  {
    id: 'platform',
    href: '/docs/localhost',
    nameEn: 'Platform & Setup',
    nameFr: 'Plateforme & Setup',
    summaryEn: 'Local hosts, gateway ports, and module authoring.',
    summaryFr: 'Hôtes locaux, ports passerelle et ajout de modules.',
    matchPrefixes: ['/docs/localhost', '/docs/add-a-module'],
    shortcuts: [
      { href: '/docs/localhost', en: 'LocalHost Config', fr: 'LocalHost Config' },
      { href: '/docs/add-a-module', en: 'Add a module', fr: 'Ajouter un module' },
    ],
  },
  {
    id: 'products',
    href: '/docs/products/register-a-product',
    nameEn: 'Products',
    nameFr: 'Produits',
    summaryEn: 'Register a product, integrate a Spring Boot backend, and provision app clients.',
    summaryFr: 'Enregistrer un produit, intégrer un backend Spring Boot et provisionner les app clients.',
    matchPrefixes: ['/docs/products'],
    shortcuts: [
      { href: '/docs/products/register-a-product', en: 'Register a product', fr: 'Enregistrer un produit' },
      { href: '/docs/products/spring', en: 'Spring integration', fr: 'Intégration Spring' },
      { href: '/docs/products/terraform', en: 'Terraform', fr: 'Terraform' },
    ],
  },
];

export function normalizePathname(pathname: string): string {
  const stripped = pathname.replace(/^\/en(?=\/|$)/, '');
  return stripped || '/';
}

export function stripLocale(pathname: string): string {
  const normalized = normalizePathname(pathname);
  const withoutFr = normalized.replace(/^\/fr(?=\/|$)/, '');
  return withoutFr || '/';
}

export function activeServiceId(pathname: string): ServiceId | null {
  const clean = stripLocale(pathname);
  for (const service of SERVICES) {
    if (service.matchPrefixes.some((prefix) => clean === prefix || clean.startsWith(`${prefix}/`))) {
      return service.id;
    }
  }
  return null;
}
