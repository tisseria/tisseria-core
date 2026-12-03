'use client';

import { useI18n } from 'fumadocs-ui/contexts/i18n';
import { useState } from 'react';

type Payload = {
  status: number;
  body: unknown;
};

type Variant = {
  id: string;
  label: string;
  response: Payload;
};

type Exchange = {
  n: number;
  from: string;
  to: string;
  label: string;
  method: string;
  url: string;
  request: unknown;
  response: Payload;
  variants?: Variant[];
  note?: string;
};

const host = 'http://escalia.api.tisseria.com:8888';

const authenticated: Payload = {
  status: 200,
  body: {
    status: 'AUTHENTICATED',
    accessToken: 'example-access-token',
    tokenType: 'Bearer',
    expiresIn: 3600,
  },
};

const challenge: Payload = {
  status: 200,
  body: {
    status: 'CHALLENGE_REQUIRED',
    challenge: { id: 'chal_example', type: 'TOTP_MFA_REQUIRED' },
  },
};

const loginRequest = {
  username: 'alice@tisseria.example',
  password: 'change-me',
};

const signIn: Exchange[] = [
  {
    n: 1,
    from: 'BFF',
    to: 'Gateway',
    label: 'POST /auth/login',
    method: 'POST',
    url: `${host}/auth/login`,
    request: loginRequest,
    response: authenticated,
    variants: [
      { id: 'authenticated', label: 'Authenticated', response: authenticated },
      { id: 'challenge', label: 'Challenge required', response: challenge },
    ],
    note: 'The BFF does not send a client secret. productCode in the body is ignored.',
  },
  {
    n: 2,
    from: 'Gateway',
    to: 'IAM',
    label: 'Rewrite to IAM',
    method: 'POST',
    url: 'http://localhost:8081/api/v1/auth/login',
    request: { ...loginRequest, productCode: 'escalia' },
    response: authenticated,
    variants: [
      { id: 'authenticated', label: 'Authenticated', response: authenticated },
      { id: 'challenge', label: 'Challenge required', response: challenge },
    ],
    note: 'The host sets productCode to escalia and overwrites any client value. Callers do not use the IAM port.',
  },
  {
    n: 3,
    from: 'IAM',
    to: 'Cognito',
    label: 'Human client',
    method: 'POST',
    url: 'identity provider, server-side',
    request: {
      productCode: 'escalia',
      username: 'alice@tisseria.example',
      client: 'human client configured for escalia',
    },
    response: { status: 200, body: { status: 'AUTHENTICATED' } },
    variants: [
      { id: 'authenticated', label: 'Authenticated', response: { status: 200, body: { status: 'AUTHENTICATED' } } },
      {
        id: 'challenge',
        label: 'Challenge required',
        response: { status: 200, body: { status: 'CHALLENGE_REQUIRED', type: 'TOTP_MFA_REQUIRED' } },
      },
    ],
    note: 'The client secret and the Cognito session stay on the server. They are not in this exchange.',
  },
  {
    n: 4,
    from: 'BFF',
    to: 'Gateway',
    label: 'Answer the challenge',
    method: 'POST',
    url: `${host}/auth/login/challenges/chal_example/respond`,
    request: { code: '123456' },
    response: authenticated,
    note: 'The body contains exactly one of code, newPassword, or method. The gateway rewrites this call the same way as login.',
  },
];

const internalClaims = {
  iss: 'https://identity.tisseria.local',
  sub: 'provider-sub-example',
  exp: 1764780900,
  iat: 1764780000,
  jti: 'example-jti',
  token_use: 'access',
  product_id: 'escalia',
  client_id: 'example-human-client',
  caller_type: 'H2M',
};

const callEscalia: Exchange[] = [
  {
    n: 1,
    from: 'BFF',
    to: 'Gateway',
    label: 'Bearer on /api',
    method: 'GET',
    url: `${host}/api/v1/example`,
    request: { authorization: 'Bearer example-access-token' },
    response: { status: 200, body: { passedThrough: true } },
    note: 'Any path under /api. /api/v1/example is not an Escalia route. The gateway returns the backend body unchanged.',
  },
  {
    n: 2,
    from: 'Gateway',
    to: 'Gateway',
    label: 'Host and client',
    method: 'CHECK',
    url: 'escalia.api.tisseria.com',
    request: {
      host: 'escalia.api.tisseria.com',
      authorization: 'Bearer example-access-token',
    },
    response: {
      status: 200,
      body: {
        productId: 'escalia',
        clientId: 'example-human-client',
        callerType: 'H2M',
        subject: 'provider-sub-example',
      },
    },
    note: '401 if the bearer is missing or invalid. 403 if the client is not registered for escalia. 503 if revocation is enabled and the check cannot be done.',
  },
  {
    n: 3,
    from: 'Gateway',
    to: 'Gateway',
    label: 'Mint internal JWT',
    method: 'MINT',
    url: 'gateway signing key',
    request: {
      subject: 'provider-sub-example',
      productId: 'escalia',
      clientId: 'example-human-client',
      callerType: 'H2M',
    },
    response: { status: 200, body: internalClaims },
    note: 'Example claims, not a signed token. The private key stays on the gateway. Authorization on the forwarded call becomes Bearer example-internal-token.',
  },
  {
    n: 4,
    from: 'Gateway',
    to: 'Escalia',
    label: 'Forward /api',
    method: 'GET',
    url: 'http://localhost:8092/api/v1/example',
    request: { authorization: 'Bearer example-internal-token' },
    response: { status: 200, body: { passedThrough: true } },
    note: 'The path is unchanged. The bearer is the internal JWT, not the Cognito token.',
  },
  {
    n: 5,
    from: 'Escalia',
    to: 'Escalia',
    label: 'Validate locally',
    method: 'CHECK',
    url: 'http://api.tisseria.com:8888/.well-known/jwks.json',
    request: internalClaims,
    response: { status: 200, body: { authenticated: true } },
    note: 'Signature, iss, exp, sub, token_use access, product_id escalia, client_id, and caller_type. No call to Cognito or IAM.',
  },
];

function text(value: unknown) {
  return JSON.stringify(value, null, 2);
}

type StepCopy = {
  label: string;
  note: string;
  url?: string;
  request?: unknown;
  variants?: Record<string, string>;
};

const signInFr: Record<number, StepCopy> = {
  1: {
    label: 'POST /auth/login',
    note: "Le BFF n'envoie pas de secret client. Le productCode du corps est ignoré.",
    variants: { authenticated: 'Authentifié', challenge: 'Défi requis' },
  },
  2: {
    label: 'Réécriture vers IAM',
    note: "L'hôte fixe productCode à escalia et écrase toute valeur du client. Les appelants n'utilisent pas le port IAM.",
    variants: { authenticated: 'Authentifié', challenge: 'Défi requis' },
  },
  3: {
    label: 'Client humain',
    note: 'Le secret client et la session Cognito restent sur le serveur. Ils ne figurent pas dans cet échange.',
    url: "fournisseur d'identité, côté serveur",
    request: {
      productCode: 'escalia',
      username: 'alice@tisseria.example',
      client: 'client humain configuré pour escalia',
    },
    variants: { authenticated: 'Authentifié', challenge: 'Défi requis' },
  },
  4: {
    label: 'Répondre au défi',
    note: "Le corps contient exactement un seul de code, newPassword ou method. La passerelle réécrit cet appel comme la connexion.",
  },
};

const callEscaliaFr: Record<number, StepCopy> = {
  1: {
    label: 'Bearer sur /api',
    note: "N'importe quel chemin sous /api. /api/v1/example n'est pas une route Escalia. La passerelle renvoie le corps du backend tel quel.",
  },
  2: {
    label: 'Hôte et client',
    note: "401 si le bearer est absent ou invalide. 403 si le client n'est pas enregistré pour escalia. 503 si la révocation est activée et que le contrôle est impossible.",
  },
  3: {
    label: 'Émettre le JWT interne',
    note: "Claims d'exemple, pas un jeton signé. La clé privée reste sur la passerelle. Authorization de l'appel transmis devient Bearer example-internal-token.",
    url: 'clé de signature de la passerelle',
  },
  4: {
    label: 'Transmettre /api',
    note: "Le chemin est inchangé. Le bearer est le JWT interne, pas le jeton Cognito.",
  },
  5: {
    label: 'Valider localement',
    note: 'Signature, iss, exp, sub, token_use access, product_id escalia, client_id et caller_type. Aucun appel à Cognito ni à IAM.',
  },
};

function localize(steps: Exchange[], copy: Record<number, StepCopy>, actors: Record<string, string>): Exchange[] {
  return steps.map((step) => {
    const next = copy[step.n];
    return {
      ...step,
      from: actors[step.from] ?? step.from,
      to: actors[step.to] ?? step.to,
      label: next?.label ?? step.label,
      note: next?.note ?? step.note,
      url: next?.url ?? step.url,
      request: next?.request ?? step.request,
      variants: step.variants?.map((item) => ({
        ...item,
        label: next?.variants?.[item.id] ?? item.label,
      })),
    };
  });
}

function Sequence({
  summary,
  actors,
  steps,
  badge,
  requestLabel,
  responseLabel,
}: {
  summary: string;
  actors: string[];
  steps: Exchange[];
  badge: string;
  requestLabel: string;
  responseLabel: string;
}) {
  const [current, setCurrent] = useState(steps[0].n);
  const [variantId, setVariantId] = useState<string | null>(null);
  const step = steps.find((item) => item.n === current) ?? steps[0];
  const variant = step.variants?.find((item) => item.id === variantId) ?? step.variants?.[0];
  const response = variant?.response ?? step.response;
  const columns = `repeat(${actors.length}, minmax(0, 1fr))`;

  function select(next: Exchange) {
    setCurrent(next.n);
    setVariantId(next.variants?.[0]?.id ?? null);
  }

  return (
    <section className="lane-play">
      <p>{summary}</p>
      <div className="lane">
        <div className="lane-actors" style={{ gridTemplateColumns: columns }}>
          {actors.map((actor) => (
            <div key={actor} className="lane-actor">
              {actor}
            </div>
          ))}
        </div>
        <div className="lane-body">
          {steps.map((item) => {
            const from = actors.indexOf(item.from);
            const to = actors.indexOf(item.to);
            const start = Math.min(from, to) + 1;
            const end = Math.max(from, to) + 2;
            return (
              <div key={item.n} className="lane-row" style={{ gridTemplateColumns: columns }}>
                {actors.map((actor) => (
                  <span key={actor} className="lane-life" />
                ))}
                <button
                  type="button"
                  className="lane-msg"
                  style={{ gridColumn: `${start} / ${end}` }}
                  data-back={from > to || undefined}
                  data-self={from === to || undefined}
                  aria-pressed={item.n === step.n}
                  onClick={() => select(item)}
                >
                  <span className="lane-n">{item.n}</span>
                  <span className="lane-text">{item.label}</span>
                </button>
              </div>
            );
          })}
        </div>
      </div>
      <div className="sim">
        <header className="sim-bar">
          <div className="flex items-center gap-2">
            <h3 className="sim-title">
              {step.n}. {step.from} → {step.to}
            </h3>
            <span className="sim-badge">{badge}</span>
          </div>
        </header>
        {step.variants ? (
          <div className="sim-choices">
            {step.variants.map((item) => (
              <button
                key={item.id}
                type="button"
                className="sim-choice"
                aria-pressed={(variant?.id ?? step.variants?.[0].id) === item.id}
                onClick={() => setVariantId(item.id)}
              >
                {item.label}
              </button>
            ))}
          </div>
        ) : null}
        {step.note ? <p className="sim-note">{step.note}</p> : null}
        <div className="sim-grid">
          <pre className="sim-request">
            <span className="sim-k">{requestLabel}</span>
            {'\n'}
            <span className="sim-method">{step.method}</span> {step.url}
            {'\n\n'}
            {text(step.request)}
          </pre>
          <pre className="sim-response">
            <span className="sim-k">{responseLabel}</span>
            {'\n'}
            {response.status}
            {'\n\n'}
            {text(response.body)}
          </pre>
        </div>
      </div>
    </section>
  );
}

export function IamPlayground() {
  const { locale } = useI18n();
  const fr = locale === 'fr';
  const names: Record<string, string> = fr ? { Gateway: 'Passerelle' } : {};
  const playgrounds = [
    {
      id: 'sign-in' as const,
      label: fr ? 'Connexion' : 'Sign in',
      summary: fr
        ? "Un BFF Escalia demande un jeton d'accès humain à l'hôte Escalia."
        : 'An Escalia BFF asks the Escalia host for a human access token.',
      actors: fr ? ['BFF', 'Passerelle', 'IAM', 'Cognito'] : ['BFF', 'Gateway', 'IAM', 'Cognito'],
      steps: fr ? localize(signIn, signInFr, names) : signIn,
    },
    {
      id: 'call-escalia' as const,
      label: fr ? 'Appeler Escalia' : 'Call Escalia',
      summary: fr
        ? "Le BFF appelle un chemin produit. La passerelle remplace le jeton Cognito par un JWT interne avant qu'Escalia ne le voie."
        : 'The BFF calls a product path. The gateway swaps the Cognito token for an internal JWT before Escalia sees it.',
      actors: fr ? ['BFF', 'Passerelle', 'Escalia'] : ['BFF', 'Gateway', 'Escalia'],
      steps: fr ? localize(callEscalia, callEscaliaFr, names) : callEscalia,
    },
  ];
  const [tab, setTab] = useState<(typeof playgrounds)[number]['id']>('sign-in');
  const current = playgrounds.find((item) => item.id === tab) ?? playgrounds[0];

  return (
    <div className="lane-set">
      <div className="backend-tabs" role="tablist" aria-label={fr ? 'Simulations' : 'Playgrounds'}>
        {playgrounds.map((item) => (
          <button key={item.id} type="button" role="tab" aria-selected={item.id === current.id} onClick={() => setTab(item.id)}>
            {item.label}
          </button>
        ))}
      </div>
      <Sequence
        key={current.id}
        summary={current.summary}
        actors={current.actors}
        steps={current.steps}
        badge="Simulation"
        requestLabel={fr ? 'Requête' : 'Request'}
        responseLabel={fr ? 'Réponse' : 'Response'}
      />
    </div>
  );
}
