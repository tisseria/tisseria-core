'use client';

import { type Exchange, Sequence } from '@/components/iam-playground';
import { useI18n } from 'fumadocs-ui/contexts/i18n';
import { useState } from 'react';

type Scene = 'copy' | 'unknown' | 'later' | 'replace';

const scenes: Scene[] = ['copy', 'unknown', 'later', 'replace'];
const host = 'http://escalia.api.tisseria.com:8888';

function story(scene: Scene, fr: boolean): Exchange[] {
  if (scene === 'unknown') {
    return [
      {
        n: 1,
        from: 'Marie',
        to: 'Gateway',
        label: fr ? 'Créer un rôle' : 'Create a role',
        method: 'POST',
        url: `${host}/tenants/tenant-north/roles`,
        request: { code: 'BROKEN', name: 'Broken', permissions: ['not-a-permission'] },
        response: { status: 200, body: { forwarded: true } },
        note: fr
          ? 'Marie est active et a roles-create. Le tenant est son autorité. Le rôle, s’il était créé, appartiendrait à escalia.'
          : 'Marie is active and has roles-create. The tenant is her authority. The role, if created, would belong to escalia.',
      },
      {
        n: 2,
        from: 'Gateway',
        to: 'IAM',
        label: fr ? 'Réécrire vers IAM' : 'Rewrite to IAM',
        method: 'POST',
        url: '/api/v1/tenants/tenant-north/roles',
        request: { code: 'BROKEN', name: 'Broken', permissions: ['not-a-permission'] },
        response: { status: 200, body: { productId: 'escalia' } },
        note: fr
          ? 'Le produit vient de l’hôte. Rien sur cette page n’appelle la passerelle.'
          : 'The product comes from the host. Nothing on this page calls the gateway.',
      },
      {
        n: 3,
        from: 'IAM',
        to: 'Catalog',
        label: fr ? 'Lire le catalogue courant' : 'Read the current catalog',
        method: 'GET',
        url: '/api/v1/products/escalia/permissions',
        request: { catalogVersion: '1.0.2' },
        response: { status: 200, body: { permissions: ['leases-read', 'reports-export'] } },
        note: fr
          ? 'not-a-permission n’y est pas. IAM n’écrit pas le rôle.'
          : 'not-a-permission is not there. IAM does not write the role.',
      },
      {
        n: 4,
        from: 'IAM',
        to: 'Marie',
        label: fr ? 'Refuser la permission' : 'Reject the permission',
        method: 'POST',
        url: `${host}/tenants/tenant-north/roles`,
        request: { code: 'BROKEN' },
        response: { status: 409, body: { code: 'UNKNOWN_PERMISSION' } },
        note: fr
          ? 'Même refus pour un code ou un nom déjà pris : 409 ROLE_CONFLICT.'
          : 'The same refusal for a code or a name already taken: 409 ROLE_CONFLICT.',
      },
    ];
  }

  if (scene === 'later') {
    return [
      {
        n: 1,
        from: 'Catalog',
        to: 'Catalog',
        label: fr ? 'Publier une version' : 'Publish a version',
        method: 'GET',
        url: '/api/v1/products/escalia/permissions',
        request: { catalogVersion: '1.0.3' },
        response: {
          status: 200,
          body: { added: ['payments-read'], 'reports-export': null },
        },
        note: fr
          ? 'Le catalogue gagne payments-read. reports-export n’est plus commercial dans cette version.'
          : 'The catalog gains payments-read. reports-export is no longer commercial in this version.',
      },
      {
        n: 2,
        from: 'Marie',
        to: 'IAM',
        label: fr ? 'Relire le rôle' : 'Read the role again',
        method: 'GET',
        url: `${host}/tenants/tenant-north/roles/MANAGER`,
        request: {},
        response: {
          status: 200,
          body: {
            code: 'MANAGER',
            catalogVersion: '1.0.2',
            permissions: [{ code: 'reports-export', commercialFeature: 'REPORTING' }],
          },
        },
        note: fr
          ? 'Le rôle garde la copie de 1.0.2. payments-read n’est pas ajouté. Personne n’est invalidé.'
          : 'The role keeps the 1.0.2 copy. payments-read is not added. Nobody is invalidated.',
      },
    ];
  }

  if (scene === 'replace') {
    return [
      {
        n: 1,
        from: 'Marie',
        to: 'IAM',
        label: fr ? 'Remplacer MANAGER' : 'Replace MANAGER',
        method: 'PUT',
        url: `${host}/tenants/tenant-north/roles/MANAGER`,
        request: { name: 'Manager', permissions: ['reports-export'] },
        response: { status: 200, body: { commercialFeature: 'REPORTING' } },
        note: fr
          ? 'Marie a roles-edit. La permission est recopiée depuis le catalogue courant.'
          : 'Marie has roles-edit. The permission is copied again from the current catalog.',
      },
      {
        n: 2,
        from: 'IAM',
        to: 'Mongo',
        label: fr ? 'Écrire le rôle et les avis' : 'Write the role and the notices',
        method: 'WRITE',
        url: 'tisseria-iam.roles + tisseria-iam.outbox',
        request: {
          role: 'MANAGER',
          holders: [{ tenantId: 'tenant-north', userId: 'user-paul', state: 'ACTIVE' }],
          skipped: [
            { tenantId: 'tenant-south', userId: 'user-paul', state: 'SUSPENDED' },
            { tenantId: 'tenant-west', userId: 'user-ida', roles: ['OWNER'] },
          ],
        },
        response: {
          status: 200,
          body: {
            outbox: [
              {
                eventType: 'AccessContextInvalidated',
                tenantId: 'tenant-north',
                userId: 'user-paul',
                reason: 'ROLE_DEFINITION_CHANGED',
              },
            ],
          },
        },
        note: fr
          ? 'Une ligne par membre actif qui porte encore MANAGER. Le membership de Paul garde le code MANAGER. Le payload ne contient pas les nouvelles permissions.'
          : 'One row per active member who still holds MANAGER. Paul’s membership keeps the code MANAGER. The payload does not carry the new permissions.',
      },
    ];
  }

  return [
    {
      n: 1,
      from: 'Marie',
      to: 'Gateway',
      label: fr ? 'Créer MANAGER' : 'Create MANAGER',
      method: 'POST',
      url: `${host}/tenants/tenant-north/roles`,
      request: { code: 'MANAGER', name: 'Manager', permissions: ['leases-read', 'reports-export'] },
      response: { status: 200, body: { forwarded: true } },
      note: fr
        ? 'OWNER reste le rôle principal. MANAGER n’est pas livré avec le catalogue : Marie le crée.'
        : 'OWNER stays the principal role. MANAGER is not shipped with the catalog: Marie creates it.',
    },
    {
      n: 2,
      from: 'IAM',
      to: 'Catalog',
      label: fr ? 'Lire le catalogue 1.0.2' : 'Read catalog 1.0.2',
      method: 'GET',
      url: '/api/v1/products/escalia/permissions',
      request: { catalogVersion: '1.0.2' },
      response: {
        status: 200,
        body: {
          'leases-read': null,
          'reports-export': 'REPORTING',
        },
      },
      note: fr
        ? 'IAM copie le code commercial tel qu’il est maintenant. Un booléen ne suffit pas.'
        : 'IAM copies the commercial code as it is now. A boolean is not enough.',
    },
    {
      n: 3,
      from: 'IAM',
      to: 'Mongo',
      label: fr ? 'Enregistrer la copie' : 'Store the copy',
      method: 'WRITE',
      url: 'tisseria-iam.roles',
      request: {
        productId: 'escalia',
        code: 'MANAGER',
        catalogVersion: '1.0.2',
        permissions: [
          { code: 'leases-read', commercialFeature: null },
          { code: 'reports-export', commercialFeature: 'REPORTING' },
        ],
      },
      response: { status: 200, body: { stored: true } },
      note: fr
        ? 'Le rôle est celui d’escalia, pas de tenant-north. Rien sur cette page n’appelle IAM.'
        : 'The role belongs to escalia, not to tenant-north. Nothing on this page calls IAM.',
    },
  ];
}

export function RolesPlayground() {
  const { locale } = useI18n();
  const fr = locale === 'fr';
  const [scene, setScene] = useState<Scene>('copy');
  const labels: Record<Scene, string> = fr
    ? { copy: 'Copier', unknown: 'Permission inconnue', later: 'Catalogue plus tard', replace: 'Remplacer' }
    : { copy: 'Copy', unknown: 'Unknown permission', later: 'Later catalog', replace: 'Replace' };

  return (
    <div className="lane-set">
      <div className="backend-tabs" role="tablist" aria-label={fr ? 'Cas des rôles' : 'Role cases'}>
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
            ? 'Marie crée un rôle du produit. IAM copie le catalogue courant. Un remplacement prévient les membres actifs qui portent encore ce rôle.'
            : 'Marie creates a product role. IAM copies the current catalog. A replacement notifies the active members who still hold that role.'
        }
        actors={['Marie', 'Gateway', 'IAM', 'Catalog', 'Mongo']}
        steps={story(scene, fr)}
        badge="Simulation"
        requestLabel={fr ? 'Requête' : 'Request'}
        responseLabel={fr ? 'Réponse' : 'Response'}
      />
    </div>
  );
}
