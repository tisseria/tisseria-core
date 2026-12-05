'use client';

import { type Exchange, Sequence } from '@/components/iam-playground';
import { useI18n } from 'fumadocs-ui/contexts/i18n';
import { useState } from 'react';

type Scene = 'send' | 'other' | 'down' | 'busy';

const scenes: Scene[] = ['send', 'other', 'down', 'busy'];
const topic = 'tisseria.local.iam.escalia.events';

const payload = {
  eventType: 'AccessContextInvalidated',
  invalidationId: 'inv-1',
  productId: 'escalia',
  tenantId: 'tenant-north',
  userId: 'user-ada',
  occurredAt: '2026-12-04T12:00:00Z',
  reason: 'MEMBERSHIP_SUSPENDED',
  contractVersion: 1,
};

const escaliaRow = {
  _id: 'inv-1',
  eventType: 'AccessContextInvalidated',
  productId: 'escalia',
  payload,
  publishedAt: null,
};

const tisseriaRow = {
  _id: 'inv-tisseria',
  eventType: 'AccessContextInvalidated',
  productId: 'tisseria',
  payload: { ...payload, invalidationId: 'inv-tisseria', productId: 'tisseria' },
  publishedAt: null,
};

function story(scene: Scene, fr: boolean): Exchange[] {
  const config = {
    n: 1,
    from: 'Job',
    to: 'Job',
    label: fr ? 'Lire application-local.yml' : 'Read application-local.yml',
    method: 'CONFIG',
    url: 'tisseria-job/src/main/resources/application-local.yml',
    request: {
      name: 'access-invalidation-escalia',
      uri: 'mongodb://localhost:27017',
      database: 'tisseria-iam',
      collection: 'outbox',
      eventType: 'AccessContextInvalidated',
      productId: 'escalia',
      topic,
      cron: '0 * * * * *',
      ttl: '7d',
    },
    response: { status: 200, body: { schedulers: 1 } },
    note: fr
      ? 'Un seul profil pour l’instant, local. Une ligne, un scheduler. Le cron a six champs, la seconde en premier. Rien sur cette page n’appelle Mongo ni Kafka.'
      : 'One profile for now, local. One line, one scheduler. The cron has six fields, seconds first. Nothing on this page calls Mongo or Kafka.',
  };

  if (scene === 'busy') {
    return [
      config,
      {
        n: 2,
        from: 'Job',
        to: 'Job',
        label: fr ? 'Laisser passer le tick' : 'Skip the tick',
        method: 'CRON',
        url: '0 * * * * *',
        request: { running: true },
        response: { status: 200, body: { read: false, sent: false } },
        note: fr
          ? 'Le passage précédent n’est pas fini. Ce tick ne relit pas outbox et n’envoie rien. Le suivant reprendra les lignes encore sans date.'
          : 'The previous pass is still running. This tick does not read outbox and sends nothing. The next one will take the rows that still have no date.',
      },
    ];
  }

  const acknowledged = scene !== 'down';
  return [
    config,
    {
      n: 2,
      from: 'Job',
      to: 'Mongo',
      label: fr ? 'Lire les lignes vides' : 'Read the empty rows',
      method: 'READ',
      url: 'tisseria-iam.outbox',
      request: { eventType: 'AccessContextInvalidated', productId: 'escalia', publishedAt: null },
      response: {
        status: 200,
        body: scene === 'other' ? { taken: [escaliaRow], left: [tisseriaRow] } : { taken: [escaliaRow] },
      },
      note:
        scene === 'other'
          ? fr
            ? 'inv-tisseria a le même eventType, mais productId vaut tisseria. Cette ligne reste. Le scheduler ne la prend pas.'
            : 'inv-tisseria has the same eventType, but productId is tisseria. That row stays. The scheduler does not take it.'
          : fr
            ? 'Le filtre est eventType et productId. publishedAt vide veut dire pas encore acquittée.'
            : 'The filter is eventType and productId. An empty publishedAt means not acknowledged yet.',
    },
    {
      n: 3,
      from: 'Job',
      to: 'Kafka',
      label: fr ? 'Envoyer le payload' : 'Send the payload',
      method: 'SEND',
      url: topic,
      request: { key: 'inv-1', value: payload },
      response: { status: acknowledged ? 200 : 503, body: { acknowledged } },
      note: acknowledged
        ? fr
          ? 'La clé est _id. Le corps est payload, recopié. Le job ne l’ouvre pas.'
          : 'The key is _id. The body is payload, copied. The job does not open it.'
        : fr
          ? '503 ici n’est pas un statut HTTP. L’accusé n’est pas arrivé. L’étape 4 ne pose pas de date. Le tick suivant relit inv-1.'
          : '503 here is not an HTTP status. The acknowledgement did not arrive. Step 4 does not set a date. The next tick reads inv-1 again.',
    },
    {
      n: 4,
      from: 'Job',
      to: 'Mongo',
      label: fr ? 'Poser publishedAt' : 'Set publishedAt',
      method: 'WRITE',
      url: 'tisseria-iam.outbox',
      request: acknowledged
        ? { _id: 'inv-1', publishedAt: '2026-12-04T12:00:01Z' }
        : { _id: 'inv-1', publishedAt: null },
      response: {
        status: 200,
        body: acknowledged
          ? { publishedAt: '2026-12-04T12:00:01Z', left: scene === 'other' ? ['inv-tisseria'] : [] }
          : { publishedAt: null },
      },
      note: acknowledged
        ? fr
          ? 'La date est une date BSON, écrite après l’accusé. Le passage suivant saute cette ligne. Une ligne sans date n’est pas effacée par le TTL de 7 jours.'
          : 'The date is a BSON date, written after the acknowledgement. The next pass skips this row. A row without a date is not removed by the 7 day TTL.'
        : fr
          ? 'Pas d’accusé, pas de date. inv-1 reste à prendre.'
          : 'No acknowledgement, no date. inv-1 stays pending.',
    },
  ];
}

export function JobPlayground() {
  const { locale } = useI18n();
  const fr = locale === 'fr';
  const [scene, setScene] = useState<Scene>('send');
  const labels: Record<Scene, string> = fr
    ? { send: 'Envoyer', other: 'Autre produit', down: 'Broker en panne', busy: 'Tick occupé' }
    : { send: 'Send', other: 'Other product', down: 'Broker down', busy: 'Busy tick' };

  return (
    <div className="lane-set">
      <div className="backend-tabs" role="tablist" aria-label={fr ? 'Cas du job' : 'Job cases'}>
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
            ? 'tisseria-job lit sa ligne locale, prend les invalidations escalia encore sans date, envoie le payload, puis pose publishedAt.'
            : 'tisseria-job reads its local line, takes escalia invalidations that still have no date, sends the payload, then sets publishedAt.'
        }
        actors={['Job', 'Mongo', 'Kafka']}
        steps={story(scene, fr)}
        badge="Simulation"
        requestLabel={fr ? 'Requête' : 'Request'}
        responseLabel={fr ? 'Réponse' : 'Response'}
      />
    </div>
  );
}
