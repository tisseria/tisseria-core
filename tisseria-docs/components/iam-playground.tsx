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

type Cast = {
  chapter: string;
  marie: string;
  paul: string;
  paulHere: boolean;
};

export type Exchange = {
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
  cast?: Cast;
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

const mariePaul: Exchange[] = [
  {
    n: 1,
    from: 'Marie',
    to: 'Gateway',
    label: 'Marie arrives',
    method: 'POST',
    url: `${host}/signup`,
    request: { displayName: 'Marie', email: 'marie@escalia.example' },
    response: { status: 200, body: {} },
    note: 'Marie calls the Escalia host and waits on this call. She does not know a tenantId, she does not call IAM, and she does not log in afterwards. The response of this signup is step 10.',
    cast: {
      chapter: '1 · Marie arrives',
      marie: 'She sends the sign-up to the gateway. No account, no customer.',
      paul: 'Not here.',
      paulHere: false,
    },
  },
  {
    n: 2,
    from: 'Gateway',
    to: 'Escalia',
    label: 'Route to the product',
    method: 'POST',
    url: 'http://localhost:8092/signup',
    request: { displayName: 'Marie', email: 'marie@escalia.example' },
    response: { status: 200, body: {} },
    note: 'The gateway forwards this call straight to Escalia. It does not build a machine token and it does not answer Marie yet. A path under /api would be refused: Marie has no bearer yet, and /api is where the gateway mints the internal JWT.',
    cast: {
      chapter: '1 · Marie arrives',
      marie: 'Escalia now has her sign-up. The gateway only routed it.',
      paul: 'Not here.',
      paulHere: false,
    },
  },
  {
    n: 3,
    from: 'Escalia',
    to: 'Lib',
    label: 'Ask the lib once',
    method: 'call',
    url: 'IamAccountClient.openAccount',
    request: {
      username: 'marie@escalia.example',
      email: 'marie@escalia.example',
      consumerReference: 'signup-marie',
    },
    response: {
      status: 200,
      body: {
        userId: 'usr-marie',
        tenantId: 'tnt-marie',
        membershipId: 'mbr-marie',
        role: 'OWNER',
        origin: 'ACCOUNT_OPENING',
      },
    },
    note: 'This is the only call in Escalia’s code. No machine token, no second request, no secret. The next numbers are what tisseria-iam-lib does.',
    cast: {
      chapter: '2 · Escalia asks the lib',
      marie: 'Waiting. She never sees a machine token.',
      paul: 'Not here.',
      paulHere: false,
    },
  },
  {
    n: 4,
    from: 'Lib',
    to: 'Gateway',
    label: 'Ask for a machine token',
    method: 'POST',
    url: `${host}/auth/m2m/token`,
    request: {},
    response: {
      status: 200,
      body: { accessToken: 'example-machine-token', tokenType: 'Bearer', expiresIn: 3600 },
    },
    note: 'The lib calls this URL and keeps accessToken until it expires. Escalia does not. The gateway’s own machine token is a different one, used only when the gateway calls IAM internally.',
    cast: {
      chapter: '3 · The machine token',
      marie: 'Still waiting.',
      paul: 'Not here.',
      paulHere: false,
    },
  },
  {
    n: 5,
    from: 'Gateway',
    to: 'IAM',
    label: 'Rewrite /auth/m2m/token',
    method: 'POST',
    url: 'http://localhost:8081/api/v1/auth/m2m/token',
    request: { productCode: 'escalia' },
    response: {
      status: 200,
      body: { accessToken: 'example-machine-token', tokenType: 'Bearer', expiresIn: 3600 },
    },
    note: 'The host sets productCode to escalia. IAM keeps the machine client secret and is the one that calls Cognito. The lib does not build client_credentials.',
    cast: {
      chapter: '3 · The machine token',
      marie: 'Still waiting. The secret stays on IAM.',
      paul: 'Not here.',
      paulHere: false,
    },
  },
  {
    n: 6,
    from: 'IAM',
    to: 'Cognito',
    label: 'client_credentials',
    method: 'POST',
    url: 'Cognito token endpoint, server-side',
    request: { grantType: 'client_credentials', scope: 'tisseria-iam/provisioning' },
    response: {
      status: 200,
      body: { accessToken: 'example-machine-token', tokenType: 'Bearer', expiresIn: 3600 },
    },
    note: 'The client id and the secret stay in IAM. They are not in this panel. The lib will send this accessToken on POST /provisioning.',
    cast: {
      chapter: '3 · The machine token',
      marie: 'Still waiting.',
      paul: 'Not here.',
      paulHere: false,
    },
  },
  {
    n: 7,
    from: 'Lib',
    to: 'Gateway',
    label: 'Open her account',
    method: 'POST',
    url: `${host}/provisioning`,
    request: {
      authorization: 'Bearer example-machine-token',
      username: 'marie@escalia.example',
      email: 'marie@escalia.example',
      consumerReference: 'signup-marie',
    },
    response: {
      status: 200,
      body: {
        userId: 'usr-marie',
        tenantId: 'tnt-marie',
        membershipId: 'mbr-marie',
        role: 'OWNER',
        origin: 'ACCOUNT_OPENING',
      },
    },
    note: 'The lib attaches the machine bearer. Escalia does not set this header. No tenantId in the body. IAM mints tnt-marie. The password is not shown. While the token is still valid, the lib skips the token call and only does this one.',
    cast: {
      chapter: '4 · Her customer is born',
      marie: 'Owner of a new customer, tnt-marie.',
      paul: 'Not here.',
      paulHere: false,
    },
  },
  {
    n: 8,
    from: 'Gateway',
    to: 'IAM',
    label: 'Rewrite /provisioning',
    method: 'POST',
    url: 'http://localhost:8081/api/v1/provisioning',
    request: {
      authorization: 'Bearer example-machine-token',
      username: 'marie@escalia.example',
      email: 'marie@escalia.example',
      consumerReference: 'signup-marie',
    },
    response: {
      status: 200,
      body: {
        userId: 'usr-marie',
        tenantId: 'tnt-marie',
        role: 'OWNER',
        origin: 'ACCOUNT_OPENING',
      },
    },
    note: 'The gateway forwards the same bearer. It does not build it. The machine client on the token selects the product. Callers do not use the IAM port.',
    cast: {
      chapter: '4 · Her customer is born',
      marie: 'Owner of tnt-marie. The same reference returns the same ids.',
      paul: 'Not here.',
      paulHere: false,
    },
  },
  {
    n: 9,
    from: 'IAM',
    to: 'Cognito',
    label: 'Create her identity',
    method: 'POST',
    url: 'identity provider, server-side',
    request: { username: 'marie@escalia.example', email: 'marie@escalia.example' },
    response: { status: 200, body: { subject: 'provider-sub-marie' } },
    note: 'sub is the provider subject. It is not userId. The password stays on the server. This is not the client_credentials call.',
    cast: {
      chapter: '4 · Her customer is born',
      marie: 'Identity created. sub and userId stay different.',
      paul: 'Not here.',
      paulHere: false,
    },
  },
  {
    n: 10,
    from: 'Gateway',
    to: 'Marie',
    label: 'Signup response',
    method: 'POST',
    url: `${host}/signup`,
    request: { displayName: 'Marie', email: 'marie@escalia.example' },
    response: authenticated,
    variants: [
      { id: 'authenticated', label: 'Authenticated', response: authenticated },
      {
        id: 'email',
        label: 'Verify email',
        response: {
          status: 200,
          body: {
            status: 'CHALLENGE_REQUIRED',
            challenge: {
              id: 'chal_email_marie',
              type: 'EMAIL_OTP_REQUIRED',
              parameters: { destination: 'm***@escalia.example' },
            },
          },
        },
      },
    ],
    note: 'This is the response of her signup. She does not call POST /auth/login. AUTHENTICATED gives her the human access token. EMAIL_OTP_REQUIRED asks her to confirm the address. Escalia already stored tnt-marie.',
    cast: {
      chapter: '5 · Signup answers',
      marie: 'Still on the signup call. The answer is a token, or a check of her email.',
      paul: 'Not here.',
      paulHere: false,
    },
  },
  {
    n: 11,
    from: 'Marie',
    to: 'Gateway',
    label: 'Confirm her email',
    method: 'POST',
    url: `${host}/auth/login/challenges/chal_email_marie/respond`,
    request: { code: '123456' },
    response: authenticated,
    note: 'Only when the signup response was EMAIL_OTP_REQUIRED. This finishes the signup. It is not a login. The code returns the same human access token.',
    cast: {
      chapter: '5 · Signup answers',
      marie: 'Email confirmed. She now holds example-access-token.',
      paul: 'Not here.',
      paulHere: false,
    },
  },
  {
    n: 12,
    from: 'Escalia',
    to: 'Gateway',
    label: 'Marie adds Paul',
    method: 'POST',
    url: `${host}/tenants/tnt-marie/memberships`,
    request: {
      authorization: 'Bearer example-access-token',
      userId: 'usr-paul',
      roles: ['VIEWER'],
    },
    response: {
      status: 200,
      body: {
        userId: 'usr-paul',
        tenantId: 'tnt-marie',
        roles: ['VIEWER'],
        state: 'ACTIVE',
        origin: 'GRANTED',
      },
    },
    note: 'Paul joins Marie’s customer. This call does not create a tenant. Paul already has an identity in Escalia. A missing identity returns IDENTITY_NOT_FOUND.',
    cast: {
      chapter: '6 · Paul joins her customer',
      marie: 'Owner. She gives Paul a place on tnt-marie.',
      paul: 'Member of Marie’s customer. Same tenant, role VIEWER.',
      paulHere: true,
    },
  },
  {
    n: 13,
    from: 'Marie',
    to: 'Gateway',
    label: 'Switch tenant',
    method: 'GET',
    url: `${host}/access/context/me/tnt-other`,
    request: { authorization: 'Bearer example-access-token' },
    response: {
      status: 200,
      body: {
        productId: 'escalia',
        tenantId: 'tnt-other',
        userId: 'usr-marie',
        membershipId: 'mbr-other',
        roles: ['OWNER'],
        effectivePermissions: ['memberships-read'],
        restrictedPermissions: [],
        validUntil: '2026-12-04T18:00:00Z',
      },
    },
    note: 'Same human access token. No new JWT. The response is only tnt-other. A missing membership is 403. The product drops the context it was showing for tnt-marie.',
    cast: {
      chapter: '7 · Her session',
      marie: 'She keeps example-access-token and asks for another customer.',
      paul: 'Still on tnt-marie. This call does not move him.',
      paulHere: true,
    },
  },
  {
    n: 14,
    from: 'Marie',
    to: 'Gateway',
    label: 'Renew the access token',
    method: 'POST',
    url: `${host}/auth/refresh`,
    request: { username: 'marie@escalia.example', refreshToken: 'example-refresh-token' },
    response: {
      status: 200,
      body: { accessToken: 'example-access-token-2', tokenType: 'Bearer', expiresIn: 3600 },
    },
    note: 'The human client secret stays in IAM. IAM calls Cognito and does not store the refresh token. The access context already cached stays until validUntil.',
    cast: {
      chapter: '7 · Her session',
      marie: 'New access token. Her rights are unchanged.',
      paul: 'Still on tnt-marie.',
      paulHere: true,
    },
  },
  {
    n: 15,
    from: 'Marie',
    to: 'Gateway',
    label: 'Sign out',
    method: 'POST',
    url: `${host}/auth/logout`,
    request: { authorization: 'Bearer example-access-token-2' },
    response: { status: 204, body: {} },
    note: 'IAM revokes the Cognito session. The product clears its local access context. The access token already signed stays acceptable until it expires.',
    cast: {
      chapter: '7 · Her session',
      marie: 'Signed out. Cognito will refuse the refresh token.',
      paul: 'His membership remains. This does not remove him.',
      paulHere: true,
    },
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
  cast?: Cast;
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

const mariePaulFr: Record<number, StepCopy> = {
  1: {
    label: 'Marie arrive',
    note: "Marie appelle l'hôte Escalia et attend sur cet appel. Elle ne connaît pas de tenantId, elle n'appelle pas IAM, et elle ne se connecte pas ensuite. La réponse de cette inscription est l'étape 10.",
    cast: {
      chapter: '1 · Marie arrive',
      marie: "Elle envoie l'inscription à la passerelle. Pas de compte, pas de client.",
      paul: 'Pas là.',
      paulHere: false,
    },
  },
  2: {
    label: 'Routage vers le produit',
    note: "La passerelle transmet l'appel tel quel à Escalia. Elle ne construit pas de jeton machine et elle ne répond pas encore à Marie. Un chemin sous /api serait refusé : Marie n'a pas encore de bearer, et /api est l'endroit où la passerelle émet le JWT interne.",
    cast: {
      chapter: '1 · Marie arrive',
      marie: "Escalia a maintenant son inscription. La passerelle n'a fait que router.",
      paul: 'Pas là.',
      paulHere: false,
    },
  },
  3: {
    label: 'Demander à la lib',
    note: "C'est le seul appel dans le code d'Escalia. Pas de jeton machine, pas de second appel, pas de secret. Les numéros suivants sont ce que fait tisseria-iam-lib.",
    url: 'IamAccountClient.openAccount',
    cast: {
      chapter: '2 · Escalia demande à la lib',
      marie: 'Elle attend. Elle ne voit jamais de jeton machine.',
      paul: 'Pas là.',
      paulHere: false,
    },
  },
  4: {
    label: 'Demander un jeton machine',
    note: "La lib appelle cette URL et garde accessToken jusqu'à son expiration. Escalia ne le fait pas. Le jeton machine de la passerelle est un autre jeton, utilisé seulement quand la passerelle appelle IAM en interne.",
    cast: {
      chapter: '3 · Le jeton machine',
      marie: 'Elle attend toujours.',
      paul: 'Pas là.',
      paulHere: false,
    },
  },
  5: {
    label: 'Réécriture /auth/m2m/token',
    note: "L'hôte fixe productCode à escalia. IAM garde le secret du client machine et c'est lui qui appelle Cognito. La lib ne construit pas client_credentials.",
    cast: {
      chapter: '3 · Le jeton machine',
      marie: 'Elle attend toujours. Le secret reste dans IAM.',
      paul: 'Pas là.',
      paulHere: false,
    },
  },
  6: {
    label: 'client_credentials',
    note: "L'identifiant client et le secret restent dans IAM. Ils ne figurent pas ici. La lib enverra cet accessToken sur POST /provisioning.",
    url: 'Point de jeton Cognito, côté serveur',
    cast: {
      chapter: '3 · Le jeton machine',
      marie: 'Elle attend toujours.',
      paul: 'Pas là.',
      paulHere: false,
    },
  },
  7: {
    label: 'Ouvrir son compte',
    note: "La lib ajoute le bearer machine. Escalia ne pose pas cet en-tête. Pas de tenantId dans le corps. IAM invente tnt-marie. Le mot de passe n'est pas affiché. Tant que le jeton est valable, la lib saute l'appel du jeton et ne fait que celui-ci.",
    cast: {
      chapter: '4 · Son client naît',
      marie: "Propriétaire d'un nouveau client, tnt-marie.",
      paul: 'Pas là.',
      paulHere: false,
    },
  },
  8: {
    label: 'Réécriture /provisioning',
    note: "La passerelle transmet le même bearer. Elle ne le construit pas. Le client machine du jeton choisit le produit. Les appelants n'utilisent pas le port IAM.",
    cast: {
      chapter: '4 · Son client naît',
      marie: 'Propriétaire de tnt-marie. La même référence renvoie les mêmes identifiants.',
      paul: 'Pas là.',
      paulHere: false,
    },
  },
  9: {
    label: 'Créer son identité',
    note: "sub est le sujet du fournisseur. Ce n'est pas le userId. Le mot de passe reste sur le serveur. Ce n'est pas l'appel client_credentials.",
    url: "fournisseur d'identité, côté serveur",
    cast: {
      chapter: '4 · Son client naît',
      marie: 'Identité créée. sub et userId restent distincts.',
      paul: 'Pas là.',
      paulHere: false,
    },
  },
  10: {
    label: "Réponse de l'inscription",
    note: "C'est la réponse de son inscription. Elle n'appelle pas POST /auth/login. AUTHENTICATED lui donne le jeton humain. EMAIL_OTP_REQUIRED lui demande de confirmer l'adresse. Escalia a déjà rangé tnt-marie.",
    variants: { authenticated: 'Authentifiée', email: "Vérifier l'email" },
    cast: {
      chapter: "5 · L'inscription répond",
      marie: "Elle est encore sur l'appel d'inscription. La réponse est un jeton, ou une vérification de son email.",
      paul: 'Pas là.',
      paulHere: false,
    },
  },
  11: {
    label: 'Confirmer son email',
    note: "Seulement si l'inscription a renvoyé EMAIL_OTP_REQUIRED. Cela termine l'inscription. Ce n'est pas une connexion. Le code renvoie le même jeton d'accès humain.",
    cast: {
      chapter: "5 · L'inscription répond",
      marie: 'Email confirmé. Elle détient example-access-token.',
      paul: 'Pas là.',
      paulHere: false,
    },
  },
  12: {
    label: 'Marie ajoute Paul',
    note: "Paul rejoint le client de Marie. Cet appel ne crée pas de tenant. Paul a déjà une identité dans Escalia. Une identité absente répond IDENTITY_NOT_FOUND. Le bearer est le jeton humain, pas le jeton machine.",
    cast: {
      chapter: '6 · Paul rejoint son client',
      marie: 'Propriétaire. Elle donne une place à Paul sur tnt-marie.',
      paul: 'Membre du client de Marie. Même tenant, rôle VIEWER.',
      paulHere: true,
    },
  },
  13: {
    label: 'Changer de tenant',
    note: "Même jeton d'accès humain. Pas de nouveau JWT. La réponse ne concerne que tnt-other. Un membership absent donne 403. Le produit jette le contexte affiché pour tnt-marie.",
    cast: {
      chapter: '7 · Sa session',
      marie: 'Elle garde example-access-token et demande un autre client.',
      paul: 'Toujours sur tnt-marie. Cet appel ne le déplace pas.',
      paulHere: true,
    },
  },
  14: {
    label: "Renouveler le jeton d'accès",
    note: "Le secret du client humain reste dans IAM. IAM appelle Cognito et ne conserve pas le refresh token. Le contexte d'accès déjà en cache reste valable jusqu'à validUntil.",
    cast: {
      chapter: '7 · Sa session',
      marie: "Nouveau jeton d'accès. Ses droits ne changent pas.",
      paul: 'Toujours sur tnt-marie.',
      paulHere: true,
    },
  },
  15: {
    label: 'Se déconnecter',
    note: "IAM révoque la session Cognito. Le produit vide son contexte d'accès local. Le jeton d'accès déjà signé reste acceptable jusqu'à son expiration.",
    cast: {
      chapter: '7 · Sa session',
      marie: 'Déconnectée. Cognito refusera le refresh token.',
      paul: 'Son membership reste. Cela ne le retire pas.',
      paulHere: true,
    },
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
      cast: next?.cast ?? step.cast,
      request: next?.request ?? step.request,
      variants: step.variants?.map((item) => ({
        ...item,
        label: next?.variants?.[item.id] ?? item.label,
      })),
    };
  });
}

export function Sequence({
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
      {step.cast ? (
        <div className="cast">
          <p className="cast-chapter">{step.cast.chapter}</p>
          <div className="cast-row">
            <article className="cast-card" data-who="marie">
              <span className="cast-face" aria-hidden="true">M</span>
              <div>
                <strong>Marie</strong>
                <p>{step.cast.marie}</p>
              </div>
            </article>
            <article className="cast-card" data-who="paul" data-absent={step.cast.paulHere ? undefined : 'true'}>
              <span className="cast-face" aria-hidden="true">P</span>
              <div>
                <strong>Paul</strong>
                <p>{step.cast.paul}</p>
              </div>
            </article>
          </div>
        </div>
      ) : null}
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
      id: 'marie-paul' as const,
      label: fr ? 'Marie et Paul' : 'Marie and Paul',
      summary: fr
        ? "Marie arrive. Escalia demande une fois à la lib. La lib ouvre le compte, puis Marie donne une place à Paul."
        : 'Marie arrives. Escalia asks the lib once. The lib opens the account, then Marie gives Paul a place.',
      actors: fr
        ? ['Marie', 'Escalia', 'Lib', 'Passerelle', 'IAM', 'Cognito']
        : ['Marie', 'Escalia', 'Lib', 'Gateway', 'IAM', 'Cognito'],
      steps: fr ? localize(mariePaul, mariePaulFr, names) : mariePaul,
    },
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
  const [tab, setTab] = useState<(typeof playgrounds)[number]['id']>('marie-paul');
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
