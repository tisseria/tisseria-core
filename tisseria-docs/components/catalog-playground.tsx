'use client';

import { type Exchange, Sequence } from '@/components/iam-playground';
import { useI18n } from 'fumadocs-ui/contexts/i18n';
import { useState } from 'react';

type Scene = 'acl' | 'owner' | 'create' | 'denied';

const scenes: Scene[] = ['acl', 'owner', 'create', 'denied'];
const host = 'http://escalia.api.tisseria.com:8888';

const aclBody = {
  productCode: 'escalia',
  displayName: 'Escalia',
  catalogVersion: '1.0.7',
  schemaVersion: '1.0',
  permissions: [
    { code: 'cross-product-tenant-grants-manage', subModuleKey: 'administration::product-grants' },
    { code: 'collaborators-create', subModuleKey: 'administration::collaborators' },
    { code: 'leases-read', subModuleKey: 'immobilier::baux' },
  ],
};

const membershipBody = {
  username: 'jean.martin',
  firstName: 'Jean',
  lastName: 'Martin',
  email: 'jean.martin@example.com',
  phoneNumber: '+15145551212',
  roles: ['AGENT'],
};

const membershipResponse = {
  membershipId: 'M7K2-9H3P-4WQ',
  productId: 'escalia',
  tenantId: 'tenant-north',
  roles: ['AGENT'],
  state: 'INVITED',
  origin: 'GRANTED',
  securityIdentifiers: ['sub-jean'],
  externalId: 'sub-jean',
  username: 'jean.martin',
  firstName: 'Jean',
  lastName: 'Martin',
  phoneNumber: '+15145551212',
  email: 'jean.martin@example.com',
  phoneVerified: false,
  createdAt: '2026-12-13T08:00:00Z',
  lastLoginAt: null,
};

function story(scene: Scene, fr: boolean): Exchange[] {
  if (scene === 'acl') {
    return [
      {
        n: 1,
        from: 'BFF',
        to: 'Gateway',
        label: fr ? 'Lire l’ACL Escalía' : 'Read the Escalía ACL',
        method: 'GET',
        url: `${host}/v1/products/permissions`,
        request: { host: 'escalia.api.tisseria.com' },
        response: { status: 200, body: aclBody },
        note: fr
          ? 'L’hôte choisit le produit. Le chemin publié n’emballe pas productCode. Rien sur cette page n’appelle le catalogue.'
          : 'The host selects the product. The published path does not carry productCode. Nothing on this page calls the catalog.',
      },
      {
        n: 2,
        from: 'Gateway',
        to: 'Catalog',
        label: fr ? 'Réécrire vers le catalogue' : 'Rewrite to the catalog',
        method: 'GET',
        url: '/api/v1/products/escalia/permissions',
        request: { catalogVersion: '1.0.7' },
        response: { status: 200, body: { code: 'collaborators-create' } },
        note: fr
          ? '1.0.7 publie collaborators-create. OWNER ne la porte pas encore : le rôle se réconcilie à l’étape suivante.'
          : '1.0.7 publishes collaborators-create. OWNER does not hold it yet: the role is reconciled in the next case.',
      },
    ];
  }

  if (scene === 'owner') {
    return [
      {
        n: 1,
        from: 'Catalog',
        to: 'Mongo',
        label: fr ? 'Signaler au démarrage' : 'Signal on startup',
        method: 'WRITE',
        url: 'security-catalog.outbox',
        request: { eventType: 'CatalogPermissionUpdated', payload: '', publishedAt: null },
        response: { status: 200, body: { written: true } },
        note: fr
          ? 'Le catalogue n’envoie pas Kafka. Il pose une ligne. Le payload est vide.'
          : 'The catalog does not send Kafka. It writes a row. The payload is empty.',
      },
      {
        n: 2,
        from: 'Job',
        to: 'Kafka',
        label: fr ? 'Relayer une fois par heure' : 'Relay once an hour',
        method: 'SEND',
        url: 'tisseria.local.catalog.events',
        request: { cron: '0 0 * * * *', eventType: 'CatalogPermissionUpdated' },
        response: { status: 200, body: { topic: 'tisseria.local.catalog.events' } },
        note: fr
          ? 'tisseria-job republie le signal. Pas au démarrage du job : au cron horaire.'
          : 'tisseria-job republishes the signal. Not at job startup: on the hourly cron.',
      },
      {
        n: 3,
        from: 'IAM',
        to: 'Catalog',
        label: fr ? 'Relire tous les produits' : 'Reread every product',
        method: 'GET',
        url: '/api/v1/products/escalia/permissions',
        request: { catalogVersion: '1.0.7' },
        response: { status: 200, body: { added: ['collaborators-create'] } },
        note: fr
          ? 'IAM ignore le payload Kafka. Il relit le catalogue en HTTP.'
          : 'IAM ignores the Kafka payload. It rereads the catalog over HTTP.',
      },
      {
        n: 4,
        from: 'IAM',
        to: 'Mongo',
        label: fr ? 'Réconcilier OWNER' : 'Reconcile OWNER',
        method: 'WRITE',
        url: 'tisseria-iam.roles',
        request: { productId: 'escalia', code: 'OWNER', add: ['collaborators-create'] },
        response: { status: 200, body: { principal: true } },
        note: fr
          ? 'Ajout des codes absents, retrait des codes disparus, aucune réécriture d’une permission déjà là. Les rôles personnalisés ne bougent pas.'
          : 'Add missing codes, drop codes that are gone, do not rewrite a permission already there. Custom roles do not change.',
      },
    ];
  }

  if (scene === 'denied') {
    return [
      {
        n: 1,
        from: 'BFF',
        to: 'Escalia',
        label: fr ? 'Créer sans la permission' : 'Create without the permission',
        method: 'POST',
        url: `${host}/api/v1/collaborators`,
        request: { ...membershipBody, 'X-Tisseria-Tenant-Id': 'tenant-north' },
        response: {
          status: 403,
          body: { code: 'ACCESS_DENIED', message: 'Missing effective permission: collaborators-create' },
        },
        note: fr
          ? 'Le contexte joint n’a pas collaborators-create. La bibliothèque répond 403 JSON. La méthode ne s’exécute pas.'
          : 'The attached context does not have collaborators-create. The library answers 403 JSON. The method does not run.',
      },
    ];
  }

  return [
    {
      n: 1,
      from: 'BFF',
      to: 'Gateway',
      label: fr ? 'Ajouter un collaborateur' : 'Add a collaborator',
      method: 'POST',
      url: `${host}/api/v1/collaborators`,
      request: { ...membershipBody, 'X-Tisseria-Tenant-Id': 'tenant-north' },
      response: { status: 201, body: { forwarded: true } },
      note: fr
        ? 'Corps : username, firstName, lastName, email, phoneNumber, roles. Pas de sendInvitation ni productAccess.'
        : 'Body: username, firstName, lastName, email, phoneNumber, roles. No sendInvitation or productAccess.',
    },
    {
      n: 2,
      from: 'Gateway',
      to: 'Escalia',
      label: fr ? 'Joindre le contexte' : 'Attach the context',
      method: 'POST',
      url: 'http://localhost:8092/api/v1/collaborators',
      request: {
        authorization: 'Bearer example-internal-token',
        'X-Tisseria-Access-Context': {
          roles: ['OWNER'],
          effectivePermissions: ['leases-read', 'collaborators-create'],
        },
      },
      response: { status: 201, body: membershipResponse },
      note: fr
        ? 'OWNER réconcilié porte collaborators-create. La réponse reprend les champs membership.'
        : 'Reconciled OWNER holds collaborators-create. The response uses membership fields.',
    },
  ];
}

const actors: Record<Scene, string[]> = {
  acl: ['BFF', 'Gateway', 'Catalog'],
  owner: ['Catalog', 'Mongo', 'Job', 'Kafka', 'IAM'],
  create: ['BFF', 'Gateway', 'Escalia'],
  denied: ['BFF', 'Escalia'],
};

export function CatalogPlayground() {
  const { locale } = useI18n();
  const fr = locale === 'fr';
  const [scene, setScene] = useState<Scene>('acl');
  const labels: Record<Scene, string> = fr
    ? { acl: 'ACL', owner: 'OWNER', create: 'Créer', denied: 'Refus' }
    : { acl: 'ACL', owner: 'OWNER', create: 'Create', denied: 'Denied' };

  return (
    <div className="lane-set">
      <div className="backend-tabs" role="tablist" aria-label={fr ? 'Cas du catalogue' : 'Catalog cases'}>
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
            ? 'Le catalogue publie collaborators-create. Un signal d’outbox réconcilie OWNER. Escalia exige ensuite ce code.'
            : 'The catalog publishes collaborators-create. An outbox signal reconciles OWNER. Escalia then requires that code.'
        }
        actors={actors[scene]}
        steps={story(scene, fr)}
        badge="Simulation"
        requestLabel={fr ? 'Requête' : 'Request'}
        responseLabel={fr ? 'Réponse' : 'Response'}
      />
    </div>
  );
}
