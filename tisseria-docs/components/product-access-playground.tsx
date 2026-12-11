'use client';

import { type Exchange, Sequence } from '@/components/iam-playground';
import { useI18n } from 'fumadocs-ui/contexts/i18n';
import { useState } from 'react';

type Scene = 'matrix' | 'assign' | 'revoke' | 'unknown';

const scenes: Scene[] = ['matrix', 'assign', 'revoke', 'unknown'];
const host = 'http://api.tisseria.com:8888';

function story(scene: Scene, fr: boolean): Exchange[] {
  if (scene === 'assign') {
    return [
      {
        n: 1,
        from: 'Admin',
        to: 'Gateway',
        label: fr ? 'Attribuer des rôles sur Escalia' : 'Assign roles on Escalia',
        method: 'PUT',
        url: `${host}/tenants/local/collaborators/thomas-sub/product-access/escalia/tenants/gestion-horizon`,
        request: { enabled: true, roles: ['MANAGER', 'ACCOUNTANT'] },
        response: { status: 200, body: { forwarded: true } },
        note: fr
          ? 'L’administrateur porte cross-product-global-grants-manage sur tisseria / local. Les rôles sont contextualisés sur escalia / gestion-horizon.'
          : 'The admin holds cross-product-global-grants-manage on tisseria / local. Roles are scoped to escalia / gestion-horizon.',
      },
      {
        n: 2,
        from: 'Gateway',
        to: 'IAM',
        label: fr ? 'Réécrire vers IAM' : 'Rewrite to IAM',
        method: 'PUT',
        url: '/api/v1/tenants/local/collaborators/thomas-sub/product-access/escalia/tenants/gestion-horizon',
        request: { enabled: true, roles: ['MANAGER', 'ACCOUNTANT'] },
        response: { status: 200, body: { sourceProductId: 'tisseria', targetProductId: 'escalia' } },
        note: fr
          ? 'EffectivePermissionsAspect vérifie @RequireAnyEffectivePermissions avant l’exécution du cas d’usage.'
          : 'EffectivePermissionsAspect enforces @RequireAnyEffectivePermissions before the use case runs.',
      },
      {
        n: 3,
        from: 'IAM',
        to: 'Mongo',
        label: fr ? 'Synchroniser grant + membership + outbox' : 'Sync grant + membership + outbox',
        method: 'PUT',
        url: 'mongodb://tisseria-iam/{product_grants,membership,access_invalidation_outbox}',
        request: {
          grant: { sourceProductId: 'tisseria', subject: 'thomas-sub', targetProductId: 'escalia', tenantIds: ['gestion-horizon', 'immobilier-boreal'] },
          membership: { productId: 'escalia', tenantId: 'gestion-horizon', roles: ['MANAGER', 'ACCOUNTANT'], state: 'ACTIVE' },
          outbox: { reason: 'MEMBERSHIP_ROLES_CHANGED', productId: 'escalia', tenantId: 'gestion-horizon' },
        },
        response: { status: 200, body: { stored: true } },
        note: fr
          ? 'L’éligibilité cross-product et le membership cible sont mis à jour de façon cohérente, avec invalidation outbox.'
          : 'Cross-product eligibility and target membership are updated together, with an outbox invalidation row.',
      },
      {
        n: 4,
        from: 'IAM',
        to: 'Admin',
        label: fr ? 'Retourner la matrice à jour' : 'Return updated matrix',
        method: 'PUT',
        url: `${host}/tenants/local/collaborators/thomas-sub/product-access/escalia/tenants/gestion-horizon`,
        request: {},
        response: {
          status: 200,
          body: {
            sourceProductId: 'tisseria',
            subject: 'thomas-sub',
            summary: { accessibleProducts: 2, authorizedTenants: 3, assignedRoles: 4 },
          },
        },
        note: fr
          ? 'Cache-Control: no-store. Les compteurs (produits, clients, rôles) reflètent l’état persisté.'
          : 'Cache-Control: no-store. Summary counters (products, customers, roles) reflect persisted state.',
      },
    ];
  }

  if (scene === 'revoke') {
    return [
      {
        n: 1,
        from: 'Admin',
        to: 'Gateway',
        label: fr ? 'Révoquer l’accès sur un client' : 'Revoke access on one customer',
        method: 'PUT',
        url: `${host}/tenants/local/collaborators/thomas-sub/product-access/escalia/tenants/immobilier-boreal`,
        request: { enabled: false, roles: [] },
        response: { status: 200, body: { forwarded: true } },
        note: fr
          ? 'Désactiver le toggle Accès retire l’accès uniquement sur immobilier-boreal ; gestion-horizon reste intact.'
          : 'Toggling Access off revokes only immobilier-boreal; gestion-horizon stays untouched.',
      },
      {
        n: 2,
        from: 'IAM',
        to: 'Mongo',
        label: fr ? 'Retirer du grant et suspendre le membership' : 'Remove from grant and suspend membership',
        method: 'PUT',
        url: 'mongodb://tisseria-iam/{product_grants,membership,access_invalidation_outbox}',
        request: {
          grant: { productGlobal: false, tenantIds: ['gestion-horizon'] },
          membership: { productId: 'escalia', tenantId: 'immobilier-boreal', state: 'SUSPENDED', roles: [] },
          outbox: { reason: 'MEMBERSHIP_SUSPENDED', productId: 'escalia', tenantId: 'immobilier-boreal' },
        },
        response: { status: 200, body: { stored: true } },
        note: fr
          ? 'Le produit cible reçoit l’événement d’invalidation et vide son cache local.'
          : 'The target product receives the invalidation event and drops its local cache.',
      },
      {
        n: 3,
        from: 'IAM',
        to: 'Admin',
        label: fr ? 'Retourner la matrice mise à jour' : 'Return updated matrix',
        method: 'PUT',
        url: `${host}/tenants/local/collaborators/thomas-sub/product-access/escalia/tenants/immobilier-boreal`,
        request: {},
        response: {
          status: 200,
          body: {
            summary: { accessibleProducts: 2, authorizedTenants: 2, assignedRoles: 3 },
          },
        },
        note: fr
          ? 'Sur le dernier principal actif du produit natif (tisseria), la révocation est refusée en 409.'
          : 'On the last active principal of the native product (tisseria), revocation is refused with 409.',
      },
    ];
  }

  if (scene === 'unknown') {
    return [
      {
        n: 1,
        from: 'Admin',
        to: 'Gateway',
        label: fr ? 'Envoyer un rôle inconnu sur Escalia' : 'Send an unknown role on Escalia',
        method: 'PUT',
        url: `${host}/tenants/local/collaborators/thomas-sub/product-access/escalia/tenants/gestion-horizon`,
        request: { enabled: true, roles: ['UNKNOWN_ROLE'] },
        response: { status: 200, body: { forwarded: true } },
        note: fr
          ? 'IAM valide chaque code de rôle contre le référentiel de rôles du produit cible.'
          : 'IAM validates every role code against the target product’s role repository.',
      },
      {
        n: 2,
        from: 'IAM',
        to: 'Admin',
        label: fr ? 'Refuser la requête' : 'Reject the request',
        method: 'PUT',
        url: `${host}/tenants/local/collaborators/thomas-sub/product-access/escalia/tenants/gestion-horizon`,
        request: { enabled: true, roles: ['UNKNOWN_ROLE'] },
        response: { status: 400, body: { code: 'INVALID_REQUEST', message: 'Unknown roles for product escalia: UNKNOWN_ROLE' } },
        note: fr
          ? 'Ni le ProductGrant ni le Membership ne sont modifiés.'
          : 'Neither the ProductGrant nor the Membership is modified.',
      },
    ];
  }

  return [
    {
      n: 1,
      from: 'Admin',
      to: 'Gateway',
      label: fr ? 'Lire la matrice d’un collaborateur' : 'Read a collaborator’s access matrix',
      method: 'GET',
      url: `${host}/tenants/local/collaborators/thomas-sub/product-access`,
      request: {},
      response: { status: 200, body: { forwarded: true } },
      note: fr
        ? 'L’écran /product-access charge la matrice dès la sélection du collaborateur.'
        : 'The /product-access screen loads the matrix as soon as a collaborator is selected.',
    },
    {
      n: 2,
      from: 'IAM',
      to: 'Catalog',
      label: fr ? 'Lister les produits enregistrés' : 'List registered products',
      method: 'GET',
      url: '/api/v1/products',
      request: {},
      response: { status: 200, body: { productCodes: ['tisseria', 'escalia', 'docflow'] } },
      note: fr
        ? 'Avec cross-product-global-grants-manage, IAM découvre tous les produits du catalogue.'
        : 'With cross-product-global-grants-manage, IAM discovers all products from the catalog.',
    },
    {
      n: 3,
      from: 'IAM',
      to: 'Mongo',
      label: fr ? 'Lire grants, memberships et rôles' : 'Read grants, memberships, and roles',
      method: 'GET',
      url: 'mongodb://tisseria-iam/{product_grants,membership,roles}',
      request: { subject: 'thomas-sub' },
      response: { status: 200, body: { products: 3, tenants: 5 } },
      note: fr
        ? 'Aucun cache côté IAM : la matrice est toujours calculée à la demande.'
        : 'No IAM-side cache: the matrix is always computed on demand.',
    },
    {
      n: 4,
      from: 'IAM',
      to: 'Admin',
      label: fr ? 'Retourner la matrice complète' : 'Return full matrix',
      method: 'GET',
      url: `${host}/tenants/local/collaborators/thomas-sub/product-access`,
      request: {},
      response: {
        status: 200,
        body: {
          sourceProductId: 'tisseria',
          subject: 'thomas-sub',
          summary: { accessibleProducts: 2, authorizedTenants: 3, assignedRoles: 4 },
          products: [
            {
              productId: 'tisseria',
              displayName: 'Tisseria',
              accessibleTenantCount: 1,
              totalTenantCount: 1,
              tenants: [{ tenantId: 'local', enabled: true, roles: ['OWNER'] }],
            },
            {
              productId: 'escalia',
              displayName: 'Escalia',
              accessibleTenantCount: 2,
              totalTenantCount: 3,
              tenants: [
                { tenantId: 'gestion-horizon', enabled: true, roles: ['MANAGER', 'ACCOUNTANT'] },
                { tenantId: 'immobilier-boreal', enabled: true, roles: ['VIEWER'] },
                { tenantId: 'gestion-atlas', enabled: false, roles: [] },
              ],
            },
            {
              productId: 'docflow',
              displayName: 'Docflow',
              accessibleTenantCount: 0,
              totalTenantCount: 1,
              tenants: [{ tenantId: 'local', enabled: false, roles: [] }],
            },
          ],
        },
      },
      note: fr
        ? 'Rien sur cette page n’appelle la passerelle, IAM ou le catalogue.'
        : 'Nothing on this page calls the gateway, IAM, or the catalog.',
    },
  ];
}

export function ProductAccessPlayground() {
  const { locale } = useI18n();
  const fr = locale === 'fr';
  const [scene, setScene] = useState<Scene>('matrix');
  const labels: Record<Scene, string> = fr
    ? { matrix: 'Matrice', assign: 'Attribuer', revoke: 'Révoquer', unknown: 'Rôle inconnu' }
    : { matrix: 'Matrix', assign: 'Assign', revoke: 'Revoke', unknown: 'Unknown role' };

  return (
    <div className="lane-set">
      <div className="backend-tabs" role="tablist" aria-label={fr ? 'Cas d’accès produits' : 'Product access cases'}>
        {scenes.map((item) => (
          <button key={item} type="button" role="tab" aria-selected={item === scene} onClick={() => setScene(item)}>
            {labels[item]}
          </button>
        ))}
      </div>
      <Sequence
        key={`${locale ?? 'en'}-${scene}`}
        summary={
          fr
            ? 'Un même collaborateur porte des rôles différents selon le produit et le client. IAM synchronise ProductGrant, Membership et invalidation outbox.'
            : 'The same collaborator holds distinct roles per product and customer. IAM synchronizes ProductGrant, Membership, and outbox invalidation.'
        }
        actors={['Admin', 'Gateway', 'IAM', 'Catalog', 'Mongo']}
        steps={story(scene, fr)}
        badge="Simulation"
        requestLabel={fr ? 'Requête' : 'Request'}
        responseLabel={fr ? 'Réponse' : 'Response'}
      />
    </div>
  );
}
