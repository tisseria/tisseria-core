'use client';

import { type Exchange, Sequence } from '@/components/iam-playground';
import { useI18n } from 'fumadocs-ui/contexts/i18n';
import { useState } from 'react';

type Action = 'suspend' | 'roles' | 'remove' | 'activate';

const host = 'http://escalia.api.tisseria.com:8888';
const tenant = 'tnt-marie';
const user = 'usr-paul';

const actions: Action[] = ['suspend', 'roles', 'remove', 'activate'];

const denied = {
  status: 403,
  body: {
    code: 'ACCESS_DENIED',
    message: 'Caller, product or membership not authorized; no resource existence disclosure',
  },
};

const context = (roles: string[], permissions: string[]) => ({
  status: 200,
  body: {
    productId: 'escalia',
    tenantId: tenant,
    membershipId: 'mbr-paul',
    roles,
    effectivePermissions: permissions,
    restrictedPermissions: [],
    validUntil: '2026-12-04T16:00:00Z',
  },
});

function story(action: Action, fr: boolean): Exchange[] {
  const gateway = fr ? 'Passerelle' : 'Gateway';
  const spec = actionSpec(action, fr);
  const event = {
    eventType: 'AccessContextInvalidated',
    invalidationId: 'inv-example',
    productId: 'escalia',
    tenantId: tenant,
    membershipId: 'mbr-paul',
    occurredAt: '2026-12-04T15:00:00Z',
    reason: spec.reason,
    contractVersion: 1,
  };

  return [
    {
      n: 1,
      from: 'Marie',
      to: gateway,
      label: spec.label,
      method: spec.method,
      url: `${host}${spec.path}`,
      request: spec.request,
      response: { status: 200, body: spec.membership },
      note: spec.note,
      cast: {
        chapter: fr ? '1 · Marie change Paul' : '1 · Marie changes Paul',
        marie: fr
          ? 'Propriétaire de tnt-marie. Elle change la place de Paul.'
          : 'Owner of tnt-marie. She changes Paul’s place.',
        paul: fr ? 'Son contexte en cache est encore l’ancien.' : 'His cached context is still the old one.',
        paulHere: true,
      },
    },
    {
      n: 2,
      from: gateway,
      to: 'IAM',
      label: fr ? 'Réécrire vers IAM' : 'Rewrite to IAM',
      method: spec.method,
      url: `http://localhost:8081/api/v1${spec.path}`,
      request: spec.request,
      response: { status: 200, body: spec.membership },
      note: fr
        ? 'Le préfixe /tenants est réécrit vers /api/v1/tenants. Le bearer Cognito est transmis. La passerelle ne fabrique pas de JWT interne pour ce préfixe.'
        : 'The /tenants prefix is rewritten to /api/v1/tenants. The Cognito bearer is forwarded. The gateway does not mint an internal JWT for this prefix.',
      cast: {
        chapter: fr ? '1 · Marie change Paul' : '1 · Marie changes Paul',
        marie: fr ? 'Elle attend la réponse de cet appel.' : 'She waits on this call.',
        paul: fr ? 'Toujours l’ancien contexte, jusqu’à l’événement.' : 'Still the old context, until the event.',
        paulHere: true,
      },
    },
    {
      n: 3,
      from: 'IAM',
      to: 'Mongo',
      label: fr ? 'Une seule transaction' : 'One transaction',
      method: 'WRITE',
      url: 'tisseria-iam.memberships + tisseria-iam.outbox',
      request: {
        membership: spec.membership,
        outbox: {
          _id: 'inv-example',
          eventType: 'AccessContextInvalidated',
          productId: 'escalia',
          payload: event,
          publishedAt: null,
        },
      },
      response: { status: 200, body: { committed: true } },
      note: fr
        ? 'Les deux lignes sont validées ensemble. Si l’écriture échoue, aucune des deux ne reste. IAM n’appelle pas Kafka dans cette transaction.'
        : 'Both rows commit together. If the write fails, neither row remains. IAM does not call Kafka inside this transaction.',
      cast: {
        chapter: fr ? '2 · IAM écrit' : '2 · IAM writes',
        marie: fr ? 'La réponse HTTP peut déjà partir.' : 'The HTTP response may already return.',
        paul: fr ? 'Le cache d’Escalia n’a pas encore bougé.' : 'Escalia’s cache has not moved yet.',
        paulHere: true,
      },
    },
    {
      n: 4,
      from: 'Job',
      to: 'Mongo',
      label: fr ? 'Lire les lignes vides' : 'Read the empty rows',
      method: 'READ',
      url: 'tisseria-iam.outbox',
      request: { eventType: 'AccessContextInvalidated', productId: 'escalia', publishedAt: null },
      response: { status: 200, body: { _id: 'inv-example', payload: event } },
      note: fr
        ? 'tisseria-job tourne seul, une fois par minute. Ce scheduler ne prend que AccessContextInvalidated pour escalia. Le tick suivant est ignoré si ce passage n’est pas fini. IAM n’envoie rien.'
        : 'tisseria-job runs alone, once a minute. This scheduler takes only AccessContextInvalidated for escalia. The next tick is skipped while this pass is still running. IAM does not send anything.',
      cast: {
        chapter: fr ? '3 · Le job envoie' : '3 · The job sends',
        marie: fr ? 'Elle n’appelle pas le job.' : 'She does not call the job.',
        paul: fr ? 'Escalia n’a pas encore reçu l’avis.' : 'Escalia has not received the notice yet.',
        paulHere: true,
      },
    },
    {
      n: 5,
      from: 'Job',
      to: 'Kafka',
      label: fr ? 'Publier le payload' : 'Publish the payload',
      method: 'SEND',
      url: 'tisseria.local.iam.escalia.events',
      request: event,
      response: { status: 200, body: { acknowledged: true } },
      variants: [
        {
          id: 'acked',
          label: fr ? 'Broker acquitte' : 'Broker acknowledges',
          response: { status: 200, body: { acknowledged: true } },
        },
        {
          id: 'down',
          label: fr ? 'Broker en panne' : 'Broker down',
          response: { status: 503, body: { acknowledged: false } },
        },
      ],
      note: fr
        ? 'Le job envoie le payload tel quel et attend l’accusé du broker. 503 ici n’est pas un statut HTTP : l’accusé n’est pas arrivé, l’étape 6 n’a pas lieu, publishedAt reste vide et le prochain passage relit la ligne. Le message ne contient pas les nouveaux rôles.'
        : 'The job sends the payload unchanged and waits for the broker acknowledgement. 503 here is not an HTTP status: the acknowledgement did not arrive, step 6 does not run, publishedAt stays empty, and the next pass reads the row again. The message does not carry the new roles.',
      cast: {
        chapter: fr ? '3 · Le job envoie' : '3 · The job sends',
        marie: fr ? 'Elle n’appelle pas Kafka.' : 'She does not call Kafka.',
        paul: fr ? 'Escalia n’a pas encore reçu l’avis.' : 'Escalia has not received the notice yet.',
        paulHere: true,
      },
    },
    {
      n: 6,
      from: 'Job',
      to: 'Mongo',
      label: fr ? 'Poser publishedAt' : 'Set publishedAt',
      method: 'WRITE',
      url: 'tisseria-iam.outbox',
      request: { _id: 'inv-example', publishedAt: '2026-12-04T15:00:01Z' },
      response: { status: 200, body: { publishedAt: '2026-12-04T15:00:01Z' } },
      note: fr
        ? 'Cette écriture suit l’accusé, hors de la transaction du membership. Le passage suivant ne relit que les lignes où publishedAt est vide, donc celle-ci ne repart pas. Escalia ne rappelle pas l’outbox : Kafka garde le message jusqu’à l’offset du consommateur. Un second envoi du même invalidationId est le même avis.'
        : 'This write follows the acknowledgement, outside the membership transaction. The next pass reads only rows where publishedAt is empty, so this one is not sent again. Escalia does not call the outbox back: Kafka keeps the message until the consumer commits its offset. A second delivery of the same invalidationId is the same notice.',
      cast: {
        chapter: fr ? '3 · Le job envoie' : '3 · The job sends',
        marie: fr ? 'Elle ne voit pas cette ligne.' : 'She does not see this row.',
        paul: fr ? 'Escalia peut recevoir l’avis après, ou pas encore.' : 'Escalia may receive the notice afterwards, or not yet.',
        paulHere: true,
      },
    },
    {
      n: 7,
      from: 'Kafka',
      to: gateway,
      label: fr ? 'Livrer l’invalidation' : 'Deliver the invalidation',
      method: 'EVENT',
      url: 'tisseria.local.iam.escalia.events',
      request: event,
      response: { status: 200, body: { duplicate: false } },
      note: fr
        ? 'Au moins une fois. Le même invalidationId est le même avis. Seule la passerelle consomme ce topic. Le message ne porte pas les nouvelles permissions.'
        : 'At least once. The same invalidationId is the same notice. Only the gateway consumes this topic. The message does not carry the new permissions.',
      cast: {
        chapter: fr ? '4 · La passerelle jette la ligne' : '4 · The gateway drops the line',
        marie: fr ? 'Déjà repartie avec la réponse du membership.' : 'Already gone with the membership response.',
        paul: fr ? 'Son prochain appel ne doit plus lire l’ancien contexte.' : 'His next call must not read the old context.',
        paulHere: true,
      },
    },
    {
      n: 8,
      from: gateway,
      to: gateway,
      label: fr ? 'Retirer la ligne' : 'Drop the cache line',
      method: 'DROP',
      url: 'escalia|tnt-marie|mbr-paul',
      request: { productId: 'escalia', tenantId: tenant, membershipId: 'mbr-paul' },
      response: { status: 200, body: { cache: 'dropped' } },
      note: fr
        ? 'La clé est le produit, le tenant et le membershipId. Après cet événement, cette ligne est vide. La copie du backend expire à validUntil et sera remplacée au prochain appel.'
        : 'The key is the product, the tenant, and the membershipId. After this event that line is empty. The backend copy expires at validUntil and is replaced on the next call.',
      cast: {
        chapter: fr ? '4 · La passerelle jette la ligne' : '4 · The gateway drops the line',
        marie: fr ? 'Sa propre ligne n’est pas cette clé.' : 'Her own line is not this key.',
        paul: fr ? 'Ligne jetée : escalia, tnt-marie, mbr-paul.' : 'Line dropped: escalia, tnt-marie, mbr-paul.',
        paulHere: true,
      },
    },
    {
      n: 9,
      from: gateway,
      to: 'IAM',
      label: fr ? 'Recharger le contexte' : 'Reload the context',
      method: 'GET',
      url: `http://localhost:8081/api/v1/access/context/me/${tenant}`,
      request: { authorization: 'Bearer <human access token of Paul>' },
      response: spec.access,
      note: fr
        ? 'Au prochain appel humain sur /api, la passerelle recharge IAM avec le bearer humain de Paul. Le corps est un exemple : cette page n’appelle pas la passerelle.'
        : 'On the next human /api call, the gateway reloads IAM with Paul’s human bearer. The body is an example: this page does not call the gateway.',
      cast: {
        chapter: fr ? '5 · Le contexte repart' : '5 · The context is read again',
        marie: fr ? 'Elle n’est pas l’appelante de cette lecture.' : 'She is not the caller of this read.',
        paul: spec.paulAfter,
        paulHere: true,
      },
    },
    {
      n: 10,
      from: gateway,
      to: 'Escalia',
      label: fr ? 'Joindre le contexte' : 'Attach the context',
      method: 'GET',
      url: 'http://localhost:8092/api/v1/tenants/tnt-marie/leases',
      request: {
        authorization: 'Bearer <internal JWT>',
        'X-Tisseria-Access-Context': spec.access.body,
      },
      response: spec.access,
      note: spec.accessNote,
      cast: {
        chapter: fr ? '5 · Le contexte repart' : '5 · The context is read again',
        marie: fr ? 'Le calcul se fait dans IAM, pas dans le message Kafka.' : 'The calculation happens in IAM, not in the Kafka message.',
        paul: spec.paulAfter,
        paulHere: true,
      },
    },
  ];
}

function actionSpec(action: Action, fr: boolean) {
  const base = `/tenants/${tenant}/memberships/${user}`;
  if (action === 'suspend') {
    return {
      label: fr ? 'Suspendre Paul' : 'Suspend Paul',
      method: 'POST',
      path: `${base}/suspend`,
      reason: 'MEMBERSHIP_SUSPENDED',
      request: { authorization: 'Bearer <human access token of Marie>' },
      membership: membership('SUSPENDED', ['VIEWER']),
      access: denied,
      note: fr
        ? 'Seul un propriétaire actif peut suspendre. Le dernier propriétaire actif est refusé : 409 LAST_OWNER_PROTECTED, et aucune ligne d’invalidation n’est écrite. Se déconnecter ne publie pas cet événement.'
        : 'Only an active owner can suspend. The last active owner is refused: 409 LAST_OWNER_PROTECTED, and no invalidation row is written. Signing out does not publish this event.',
      paulAfter: fr ? 'Suspendu. La relecture répond 403.' : 'Suspended. The next read answers 403.',
      accessNote: fr
        ? 'Un membership suspendu n’est plus actif. IAM répond 403 sans dire si la personne existe.'
        : 'A suspended membership is no longer active. IAM answers 403 without saying whether the person exists.',
    };
  }
  if (action === 'remove') {
    return {
      label: fr ? 'Retirer Paul' : 'Remove Paul',
      method: 'POST',
      path: `${base}/remove`,
      reason: 'MEMBERSHIP_REMOVED',
      request: { authorization: 'Bearer <human access token of Marie>' },
      membership: membership('REMOVED', ['VIEWER']),
      access: denied,
      note: fr
        ? 'Le retrait ferme la place. Un membership REMOVED ne se rouvre pas. Le dernier propriétaire actif reste protégé.'
        : 'Removal closes the place. A REMOVED membership is not reopened. The last active owner stays protected.',
      paulAfter: fr ? 'Retiré de tnt-marie. La relecture répond 403.' : 'Removed from tnt-marie. The next read answers 403.',
      accessNote: fr
        ? 'La relecture ne distingue pas un membership retiré d’un membership absent.'
        : 'The next read does not distinguish a removed membership from a missing one.',
    };
  }
  if (action === 'activate') {
    return {
      label: fr ? 'Réactiver Paul' : 'Activate Paul',
      method: 'POST',
      path: `${base}/activate`,
      reason: 'MEMBERSHIP_ACTIVATED',
      request: { authorization: 'Bearer <human access token of Marie>' },
      membership: membership('ACTIVE', ['VIEWER']),
      access: context(['VIEWER'], ['memberships-read']),
      note: fr
        ? 'Seule une place suspendue redevient active. La réactivation invalide aussi le cache : l’ancien refus ne doit pas rester.'
        : 'Only a suspended place becomes active again. Activation invalidates the cache too: the old refusal must not stay.',
      paulAfter: fr ? 'De nouveau actif, rôle VIEWER.' : 'Active again, role VIEWER.',
      accessNote: fr
        ? 'Le nouveau contexte vient du rechargement IAM. Kafka n’a pas transporté les permissions. La bibliothèque remplace sa copie.'
        : 'The new context comes from the IAM reload. Kafka did not carry the permissions. The library replaces its copy.',
    };
  }
  return {
    label: fr ? 'Changer les rôles de Paul' : 'Change Paul’s roles',
    method: 'POST',
    path: `${base}/roles`,
    reason: 'MEMBERSHIP_ROLES_CHANGED',
    request: { authorization: 'Bearer <human access token of Marie>', roles: ['VIEWER'] },
    membership: membership('ACTIVE', ['VIEWER']),
    access: context(['VIEWER'], ['memberships-read']),
    note: fr
      ? 'Le rôle demandé doit déjà exister pour le produit. Un rôle inconnu répond 409 UNKNOWN_ROLE et n’écrit pas d’invalidation. Retirer le dernier propriétaire actif est refusé.'
      : 'The requested role must already exist for the product. An unknown role answers 409 UNKNOWN_ROLE and writes no invalidation. Removing the last active owner is refused.',
    paulAfter: fr ? 'Toujours actif, maintenant VIEWER.' : 'Still active, now VIEWER.',
    accessNote: fr
      ? 'La passerelle jette l’ancienne ligne, puis joint celle-ci. Le message Kafka ne contenait pas VIEWER.'
      : 'The gateway drops the old line, then attaches this one. The Kafka message did not contain VIEWER.',
  };
}

function membership(state: string, roles: string[]) {
  return {
    membershipId: 'mbr-paul',
    productId: 'escalia',
    tenantId: tenant,
    userId: user,
    roles,
    state,
    origin: 'GRANTED',
  };
}

export function InvalidationPlayground() {
  const { locale } = useI18n();
  const fr = locale === 'fr';
  const [action, setAction] = useState<Action>('suspend');
  const labels: Record<Action, string> = fr
    ? {
        suspend: 'Suspendre',
        roles: 'Changer les rôles',
        remove: 'Retirer',
        activate: 'Réactiver',
      }
    : {
        suspend: 'Suspend',
        roles: 'Change roles',
        remove: 'Remove',
        activate: 'Activate',
      };

  return (
    <div className="lane-set">
      <div className="backend-tabs" role="tablist" aria-label={fr ? 'Action sur la place' : 'Action on the place'}>
        {actions.map((item) => (
          <button key={item} type="button" role="tab" aria-selected={item === action} onClick={() => setAction(item)}>
            {labels[item]}
          </button>
        ))}
      </div>
      <Sequence
        key={`${locale ?? 'en'}-${action}`}
        summary={
          fr
            ? 'Marie change la place de Paul. IAM écrit le membership et l’outbox ensemble. tisseria-job envoie le payload, puis pose publishedAt. La passerelle retire la ligne et la recharge au prochain appel.'
            : 'Marie changes Paul’s place. IAM writes the membership and the outbox together. tisseria-job sends the payload, then sets publishedAt. The gateway drops the line and reloads it on the next call.'
        }
        actors={fr ? ['Marie', 'Passerelle', 'IAM', 'Mongo', 'Job', 'Kafka', 'Escalia'] : ['Marie', 'Gateway', 'IAM', 'Mongo', 'Job', 'Kafka', 'Escalia']}
        steps={story(action, fr)}
        badge="Simulation"
        requestLabel={fr ? 'Requête' : 'Request'}
        responseLabel={fr ? 'Réponse' : 'Response'}
      />
    </div>
  );
}
