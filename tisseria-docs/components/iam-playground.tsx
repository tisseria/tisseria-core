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

const signInContext = {
  productId: 'escalia',
  tenantId: 'tenant-north',
  membershipId: 'mbr-alice',
  roles: ['OWNER'],
  effectivePermissions: ['leases-read'],
  restrictedPermissions: [],
  validUntil: '2026-12-11T23:05:00Z',
};

const authenticated: Payload = {
  status: 200,
  body: {
    status: 'AUTHENTICATED',
    accessToken: 'example-access-token',
    tokenType: 'Bearer',
    expiresIn: 3600,
    context: signInContext,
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
  'X-Tisseria-Tenant-Id': 'tenant-north',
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
    note: 'The BFF does not send a client secret. productCode in the body is ignored. X-Tisseria-Tenant-Id is a header. When the status is AUTHENTICATED, the response includes context. Without the header, the token comes back alone. A challenge has no context.',
  },
  {
    n: 2,
    from: 'Gateway',
    to: 'IAM',
    label: 'Rewrite to IAM',
    method: 'POST',
    url: 'http://localhost:8081/api/v1/auth/login',
    request: {
      username: 'alice@tisseria.example',
      password: 'change-me',
      productCode: 'escalia',
    },
    response: {
      status: 200,
      body: {
        status: 'AUTHENTICATED',
        accessToken: 'example-access-token',
        tokenType: 'Bearer',
        expiresIn: 3600,
      },
    },
    variants: [
      {
        id: 'authenticated',
        label: 'Authenticated',
        response: {
          status: 200,
          body: {
            status: 'AUTHENTICATED',
            accessToken: 'example-access-token',
            tokenType: 'Bearer',
            expiresIn: 3600,
          },
        },
      },
      { id: 'challenge', label: 'Challenge required', response: challenge },
    ],
    note: 'The host sets productCode to escalia and overwrites any client value. Callers do not use the IAM port. IAM returns the token. The gateway adds context afterwards.',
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
    from: 'Gateway',
    to: 'IAM',
    label: 'Load the access context',
    method: 'GET',
    url: 'http://localhost:8081/api/v1/access/context/me/tenant-north',
    request: { authorization: 'Bearer example-access-token' },
    response: { status: 200, body: signInContext },
    note: 'Runs only when status is AUTHENTICATED and X-Tisseria-Tenant-Id is present. The gateway stores the line. A challenge skips this call. The machine token is not used here.',
  },
  {
    n: 5,
    from: 'BFF',
    to: 'Gateway',
    label: 'Answer the challenge',
    method: 'POST',
    url: `${host}/auth/login/challenges/chal_example/respond`,
    request: { 'X-Tisseria-Tenant-Id': 'tenant-north', code: '123456' },
    response: authenticated,
    note: 'The body contains exactly one of code, newPassword, or method. The gateway rewrites this call the same way as login. With the tenant header and AUTHENTICATED, the response includes context.',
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
    url: `${host}/api/v1/tenants/tenant-north/leases`,
    request: {
      authorization: 'Bearer example-access-token',
      'X-Tisseria-Tenant-Id': 'tenant-north',
    },
    response: { status: 200, body: { id: 'lease-1', tenantId: 'tenant-north' } },
    note: 'Human bearer on /api. The tenant header selects the cached context. The gateway returns the backend body unchanged.',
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
    note: '401 if the bearer is missing or invalid. 403 if the client is not registered for escalia, or if the registered client is M2M: no internal JWT is minted. 503 if revocation is enabled and the check cannot be done.',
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
    note: 'Example claims, not a signed token. The private key stays on the gateway. The claims identify the caller. They do not carry permissions. Authorization on the forwarded call becomes Bearer example-internal-token.',
  },
  {
    n: 4,
    from: 'Gateway',
    to: 'Escalia',
    label: 'Forward /api',
    method: 'GET',
    url: 'http://localhost:8092/api/v1/tenants/tenant-north/leases',
    request: {
      authorization: 'Bearer example-internal-token',
      'X-Tisseria-Access-Context': signInContext,
    },
    response: { status: 200, body: { id: 'lease-1', tenantId: 'tenant-north' } },
    note: 'The path is unchanged. The bearer is the internal JWT. The gateway attaches the cached context. Escalia does not call GET /access/context/me.',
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
    note: 'Signature, iss, exp, sub, token_use access, product_id escalia, client_id, and caller_type. RequireAllEffectivePermissions("leases-read") reads the library copy of X-Tisseria-Access-Context. The copy expires at validUntil. No call to Cognito or IAM.',
  },
];

const mariePaul: Exchange[] = [
  {
    n: 1,
    from: 'Marie',
    to: 'BFF',
    label: 'Marie signs up',
    method: 'POST',
    url: 'BFF /signup',
    request: { username: 'marie@escalia.example', email: 'marie@escalia.example', consumerReference: 'signup-marie' },
    response: { status: 200, body: {} },
    note: 'Marie waits on this call. She does not know a tenantId and she does not call IAM. The password travels on the wire and is not shown. The response of this signup is step 9.',
    cast: {
      chapter: '1 · Marie arrives',
      marie: 'She sends the sign-up to the BFF. No account, no customer.',
      paul: 'Not here.',
      paulHere: false,
    },
  },
  {
    n: 2,
    from: 'BFF',
    to: 'Gateway',
    label: 'POST /signup',
    method: 'POST',
    url: `${host}/signup`,
    request: { username: 'marie@escalia.example', email: 'marie@escalia.example', consumerReference: 'signup-marie' },
    response: { status: 200, body: {} },
    note: 'No bearer. The product comes from the host escalia.api.tisseria.com. The gateway answers this call. Escalia’s backend is not on this path.',
    cast: {
      chapter: '1 · Marie arrives',
      marie: 'Still waiting. She never sees a machine token.',
      paul: 'Not here.',
      paulHere: false,
    },
  },
  {
    n: 3,
    from: 'Gateway',
    to: 'IAM',
    label: 'Machine token',
    method: 'POST',
    url: 'http://localhost:8081/api/v1/auth/m2m/token',
    request: { productCode: 'escalia' },
    response: { status: 200, body: { accessToken: 'example-machine-token', tokenType: 'Bearer', expiresIn: 3600 } },
    note: 'The gateway asks IAM for the product machine token and keeps it until it expires. The next signup reuses it. The token never leaves the gateway.',
    cast: {
      chapter: '2 · The machine token',
      marie: 'Still waiting. The secret stays on IAM.',
      paul: 'Not here.',
      paulHere: false,
    },
  },
  {
    n: 4,
    from: 'IAM',
    to: 'Cognito',
    label: 'client_credentials',
    method: 'POST',
    url: 'Cognito token endpoint, server-side',
    request: { grantType: 'client_credentials', scope: 'tisseria-iam/provisioning' },
    response: { status: 200, body: { accessToken: 'example-machine-token', tokenType: 'Bearer', expiresIn: 3600 } },
    note: 'The client id and the secret stay in IAM. They are not in this panel.',
    cast: {
      chapter: '2 · The machine token',
      marie: 'Still waiting.',
      paul: 'Not here.',
      paulHere: false,
    },
  },
  {
    n: 5,
    from: 'Gateway',
    to: 'IAM',
    label: 'Open her account',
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
      body: { tenantId: 'tnt-marie', membershipId: 'mbr-marie', role: 'OWNER', origin: 'ACCOUNT_OPENING' },
    },
    note: 'The machine bearer stays on this call. There is no productCode in the body. IAM mints tnt-marie. POST /provisioning is outside the internal-JWT exchange.',
    cast: {
      chapter: '3 · Her customer is born',
      marie: 'Owner of a new customer, tnt-marie.',
      paul: 'Not here.',
      paulHere: false,
    },
  },
  {
    n: 6,
    from: 'Gateway',
    to: 'IAM',
    label: 'Sign her in',
    method: 'POST',
    url: 'http://localhost:8081/api/v1/auth/login',
    request: { username: 'marie@escalia.example', productCode: 'escalia' },
    response: {
      status: 200,
      body: { status: 'AUTHENTICATED', accessToken: 'example-access-token', tokenType: 'Bearer', expiresIn: 3600 },
    },
    note: 'The password is sent and is not shown. productCode is the host product. This is the human token, not the machine token.',
    cast: {
      chapter: '3 · Her customer is born',
      marie: 'IAM signs her in. She is still waiting on the signup call.',
      paul: 'Not here.',
      paulHere: false,
    },
  },
  {
    n: 7,
    from: 'IAM',
    to: 'Cognito',
    label: 'Human password',
    method: 'POST',
    url: 'identity provider, server-side',
    request: { username: 'marie@escalia.example' },
    response: { status: 200, body: { subject: 'provider-sub-marie' } },
    note: 'sub is the provider subject. It is not membershipId. The password stays on the server.',
    cast: {
      chapter: '3 · Her customer is born',
      marie: 'Identity confirmed. sub and membershipId stay different.',
      paul: 'Not here.',
      paulHere: false,
    },
  },
  {
    n: 8,
    from: 'Gateway',
    to: 'IAM',
    label: 'Load her context',
    method: 'GET',
    url: 'http://localhost:8081/api/v1/access/context/me/tnt-marie',
    request: { authorization: 'Bearer example-access-token' },
    response: {
      status: 200,
      body: {
        productId: 'escalia',
        tenantId: 'tnt-marie',
        membershipId: 'mbr-marie',
        roles: ['OWNER'],
        effectivePermissions: ['leases-read'],
        restrictedPermissions: [],
        validUntil: '2026-12-11T23:05:00Z',
      },
    },
    note: 'Only when the login status is AUTHENTICATED. The gateway stores the line. A challenge skips this call. The human bearer is used, never the machine token.',
    cast: {
      chapter: '4 · Signup answers',
      marie: 'Her rights are leases-read until validUntil.',
      paul: 'Not here.',
      paulHere: false,
    },
  },
  {
    n: 9,
    from: 'Gateway',
    to: 'BFF',
    label: 'Signup response',
    method: 'POST',
    url: `${host}/signup`,
    request: { username: 'marie@escalia.example', email: 'marie@escalia.example', consumerReference: 'signup-marie' },
    response: {
      status: 200,
      body: {
        status: 'AUTHENTICATED',
        accessToken: 'example-access-token',
        tokenType: 'Bearer',
        expiresIn: 3600,
        tenantId: 'tnt-marie',
        membershipId: 'mbr-marie',
        role: 'OWNER',
        origin: 'ACCOUNT_OPENING',
        context: {
          productId: 'escalia',
          tenantId: 'tnt-marie',
          membershipId: 'mbr-marie',
          roles: ['OWNER'],
          effectivePermissions: ['leases-read'],
          restrictedPermissions: [],
          validUntil: '2026-12-11T23:05:00Z',
        },
      },
    },
    variants: [
      {
        id: 'authenticated',
        label: 'Authenticated',
        response: {
          status: 200,
          body: {
            status: 'AUTHENTICATED',
            accessToken: 'example-access-token',
            tokenType: 'Bearer',
            expiresIn: 3600,
            tenantId: 'tnt-marie',
            membershipId: 'mbr-marie',
            role: 'OWNER',
            origin: 'ACCOUNT_OPENING',
            context: {
              productId: 'escalia',
              tenantId: 'tnt-marie',
              membershipId: 'mbr-marie',
              roles: ['OWNER'],
              effectivePermissions: ['leases-read'],
              restrictedPermissions: [],
              validUntil: '2026-12-11T23:05:00Z',
            },
          },
        },
      },
      {
        id: 'email',
        label: 'Verify email',
        response: {
          status: 200,
          body: {
            status: 'CHALLENGE_REQUIRED',
            tenantId: 'tnt-marie',
            membershipId: 'mbr-marie',
            role: 'OWNER',
            origin: 'ACCOUNT_OPENING',
            challenge: { id: 'chal_email_marie', type: 'EMAIL_OTP_REQUIRED' },
          },
        },
      },
    ],
    note: 'This is the response of her signup. AUTHENTICATED returns the human token and the context. The machine token is absent. EMAIL_OTP_REQUIRED returns the account ids and the challenge, without a context.',
    cast: {
      chapter: '4 · Signup answers',
      marie: 'Still on the signup call. The answer is a token and her context, or a check of her email.',
      paul: 'Not here.',
      paulHere: false,
    },
  },
  {
    n: 10,
    from: 'BFF',
    to: 'Gateway',
    label: 'Confirm her email',
    method: 'POST',
    url: `${host}/auth/login/challenges/chal_email_marie/respond`,
    request: { 'X-Tisseria-Tenant-Id': 'tnt-marie', code: '123456' },
    response: {
      status: 200,
      body: {
        status: 'AUTHENTICATED',
        accessToken: 'example-access-token',
        tokenType: 'Bearer',
        expiresIn: 3600,
        context: {
          productId: 'escalia',
          tenantId: 'tnt-marie',
          membershipId: 'mbr-marie',
          roles: ['OWNER'],
          effectivePermissions: ['leases-read'],
          restrictedPermissions: [],
          validUntil: '2026-12-11T23:05:00Z',
        },
      },
    },
    note: 'Only when the signup response was EMAIL_OTP_REQUIRED. The tenant header comes from that response. AUTHENTICATED then includes the context.',
    cast: {
      chapter: '4 · Signup answers',
      marie: 'Email confirmed. She now holds example-access-token and her context.',
      paul: 'Not here.',
      paulHere: false,
    },
  },
  {
    n: 11,
    from: 'BFF',
    to: 'Gateway',
    label: 'Marie adds Paul',
    method: 'POST',
    url: `${host}/tenants/tnt-marie/memberships`,
    request: { authorization: 'Bearer example-access-token', roles: ['VIEWER'] },
    response: {
      status: 200,
      body: { membershipId: 'mbr-paul', tenantId: 'tnt-marie', roles: ['VIEWER'], state: 'ACTIVE', origin: 'GRANTED' },
    },
    note: 'Paul joins Marie’s customer. The bearer is the human token. This call does not create a tenant and does not use the machine token.',
    cast: {
      chapter: '5 · Paul joins her customer',
      marie: 'Owner. She gives Paul a place on tnt-marie.',
      paul: 'Member of Marie’s customer. Same tenant, role VIEWER.',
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
    note: "Le BFF n'envoie pas de secret client. Le productCode du corps est ignoré. X-Tisseria-Tenant-Id est un en-tête. Lorsque le statut est AUTHENTICATED, la réponse contient le contexte. Sans l'en-tête, le jeton revient seul. Un défi n'a pas de contexte.",
    variants: { authenticated: 'Authentifié', challenge: 'Défi requis' },
  },
  2: {
    label: 'Réécriture vers IAM',
    note: "L'hôte fixe productCode à escalia et écrase toute valeur du client. Les appelants n'utilisent pas le port IAM. IAM renvoie le jeton. La passerelle ajoute le contexte ensuite.",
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
    label: 'Lire le contexte d’accès',
    note: "Seulement si le statut est AUTHENTICATED et que X-Tisseria-Tenant-Id est présent. La passerelle range la ligne. Un défi saute cet appel. Le jeton machine n'est pas utilisé ici.",
  },
  5: {
    label: 'Répondre au défi',
    note: "Le corps contient exactement un seul de code, newPassword ou method. La passerelle réécrit cet appel comme la connexion. Avec l'en-tête tenant et AUTHENTICATED, la réponse contient le contexte.",
  },
};

const mariePaulFr: Record<number, StepCopy> = {
  1: {
    label: 'Marie s’inscrit',
    note: "Marie attend sur cet appel. Elle ne connaît pas de tenantId et elle n'appelle pas IAM. Le mot de passe voyage sur le fil et n'est pas affiché. La réponse de cette inscription est l'étape 9.",
    cast: {
      chapter: '1 · Marie arrive',
      marie: "Elle envoie l'inscription au BFF. Pas de compte, pas de client.",
      paul: 'Pas là.',
      paulHere: false,
    },
  },
  2: {
    label: 'POST /signup',
    note: "Pas de bearer. Le produit vient de l'hôte escalia.api.tisseria.com. La passerelle répond à cet appel. Le backend Escalia n'est pas sur ce chemin.",
    cast: {
      chapter: '1 · Marie arrive',
      marie: 'Elle attend. Elle ne voit jamais de jeton machine.',
      paul: 'Pas là.',
      paulHere: false,
    },
  },
  3: {
    label: 'Jeton machine',
    note: "La passerelle demande à IAM le jeton machine du produit et le garde jusqu'à expiration. L'inscription suivante le réutilise. Le jeton ne quitte pas la passerelle.",
    cast: {
      chapter: '2 · Le jeton machine',
      marie: 'Elle attend toujours. Le secret reste dans IAM.',
      paul: 'Pas là.',
      paulHere: false,
    },
  },
  4: {
    label: 'client_credentials',
    note: "L'identifiant client et le secret restent dans IAM. Ils ne figurent pas ici.",
    url: 'Point de jeton Cognito, côté serveur',
    cast: {
      chapter: '2 · Le jeton machine',
      marie: 'Elle attend toujours.',
      paul: 'Pas là.',
      paulHere: false,
    },
  },
  5: {
    label: 'Ouvrir son compte',
    note: "Le bearer machine reste sur cet appel. Pas de productCode dans le corps. IAM invente tnt-marie. POST /provisioning est hors de l'échange du JWT interne.",
    cast: {
      chapter: '3 · Son client naît',
      marie: "Propriétaire d'un nouveau client, tnt-marie.",
      paul: 'Pas là.',
      paulHere: false,
    },
  },
  6: {
    label: 'La connecter',
    note: "Le mot de passe est envoyé et n'est pas affiché. productCode est le produit de l'hôte. C'est le jeton humain, pas le jeton machine.",
    cast: {
      chapter: '3 · Son client naît',
      marie: "IAM la connecte. Elle attend encore sur l'appel d'inscription.",
      paul: 'Pas là.',
      paulHere: false,
    },
  },
  7: {
    label: 'Mot de passe humain',
    note: "sub est le sujet du fournisseur. Ce n'est pas le membershipId. Le mot de passe reste sur le serveur.",
    url: "fournisseur d'identité, côté serveur",
    cast: {
      chapter: '3 · Son client naît',
      marie: 'Identité confirmée. sub et membershipId restent distincts.',
      paul: 'Pas là.',
      paulHere: false,
    },
  },
  8: {
    label: 'Lire son contexte',
    note: "Seulement si le statut du login est AUTHENTICATED. La passerelle range la ligne. Un défi saute cet appel. Le bearer humain est utilisé, jamais le jeton machine.",
    cast: {
      chapter: "4 · L'inscription répond",
      marie: "Ses droits sont leases-read jusqu'à validUntil.",
      paul: 'Pas là.',
      paulHere: false,
    },
  },
  9: {
    label: "Réponse de l'inscription",
    note: "C'est la réponse de son inscription. AUTHENTICATED renvoie le jeton humain et le contexte. Le jeton machine est absent. EMAIL_OTP_REQUIRED renvoie les identifiants du compte et le défi, sans contexte.",
    variants: { authenticated: 'Authentifiée', email: "Vérifier l'email" },
    cast: {
      chapter: "4 · L'inscription répond",
      marie: "Elle est encore sur l'appel d'inscription. La réponse est un jeton et son contexte, ou une vérification de son email.",
      paul: 'Pas là.',
      paulHere: false,
    },
  },
  10: {
    label: 'Confirmer son email',
    note: "Seulement si l'inscription a renvoyé EMAIL_OTP_REQUIRED. L'en-tête tenant vient de cette réponse. AUTHENTICATED contient alors le contexte.",
    cast: {
      chapter: "4 · L'inscription répond",
      marie: 'Email confirmé. Elle détient example-access-token et son contexte.',
      paul: 'Pas là.',
      paulHere: false,
    },
  },
  11: {
    label: 'Marie ajoute Paul',
    note: "Paul rejoint le client de Marie. Le bearer est le jeton humain. Cet appel ne crée pas de tenant et n'utilise pas le jeton machine.",
    cast: {
      chapter: '5 · Paul rejoint son client',
      marie: 'Propriétaire. Elle donne une place à Paul sur tnt-marie.',
      paul: 'Membre du client de Marie. Même tenant, rôle VIEWER.',
      paulHere: true,
    },
  },
};
const callEscaliaFr: Record<number, StepCopy> = {
  1: {
    label: 'Bearer sur /api',
    note: "Bearer humain sur /api. L'en-tête tenant choisit le contexte en cache. La passerelle renvoie le corps du backend tel quel.",
  },
  2: {
    label: 'Hôte et client',
    note: "401 si le bearer est absent ou invalide. 403 si le client n'est pas enregistré pour escalia, ou si le client enregistré est M2M : aucun JWT interne n'est émis. 503 si la révocation est activée et que le contrôle est impossible.",
  },
  3: {
    label: 'Émettre le JWT interne',
    note: "Claims d'exemple, pas un jeton signé. La clé privée reste sur la passerelle. Les claims identifient l'appelant. Ils ne portent pas les permissions. Authorization de l'appel transmis devient Bearer example-internal-token.",
    url: 'clé de signature de la passerelle',
  },
  4: {
    label: 'Transmettre /api',
    note: "Le chemin est inchangé. Le bearer est le JWT interne. La passerelle joint le contexte en cache. Escalia n'appelle pas GET /access/context/me.",
  },
  5: {
    label: 'Valider localement',
    note: 'Signature, iss, exp, sub, token_use access, product_id escalia, client_id et caller_type. RequireAllEffectivePermissions("leases-read") lit la copie de X-Tisseria-Access-Context dans la bibliothèque. La copie expire à validUntil. Aucun appel à Cognito ni à IAM.',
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

export function IamPlayground({ scene = 'marie-paul' }: { scene?: 'marie-paul' | 'sign-in' | 'call-escalia' }) {
  const { locale } = useI18n();
  const fr = locale === 'fr';
  const names: Record<string, string> = fr ? { Gateway: 'Passerelle' } : {};
  const playgrounds = [
    {
      id: 'marie-paul' as const,
      summary: fr
        ? 'Marie inscrit son compte. Le BFF appelle POST /signup. La passerelle ouvre le compte, puis le BFF donne une place à Paul.'
        : 'Marie signs up. The BFF calls POST /signup. The gateway opens the account, then the BFF gives Paul a place.',
      actors: fr
        ? ['Marie', 'BFF', 'Passerelle', 'IAM', 'Cognito']
        : ['Marie', 'BFF', 'Gateway', 'IAM', 'Cognito'],
      steps: fr ? localize(mariePaul, mariePaulFr, names) : mariePaul,
    },
    {
      id: 'sign-in' as const,
      summary: fr
        ? "Un BFF Escalia demande un jeton d'accès humain. Avec X-Tisseria-Tenant-Id, la réponse contient aussi le contexte."
        : 'An Escalia BFF asks for a human access token. With X-Tisseria-Tenant-Id, the response also contains the context.',
      actors: fr ? ['BFF', 'Passerelle', 'IAM', 'Cognito'] : ['BFF', 'Gateway', 'IAM', 'Cognito'],
      steps: fr ? localize(signIn, signInFr, names) : signIn,
    },
    {
      id: 'call-escalia' as const,
      summary: fr
        ? 'Le BFF appelle un chemin produit. La passerelle émet un JWT interne H2M et joint le contexte. Escalia lit la copie de la bibliothèque.'
        : 'The BFF calls a product path. The gateway mints an H2M internal JWT and attaches the context. Escalia reads the library copy.',
      actors: fr ? ['BFF', 'Passerelle', 'Escalia'] : ['BFF', 'Gateway', 'Escalia'],
      steps: fr ? localize(callEscalia, callEscaliaFr, names) : callEscalia,
    },
  ];
  const current = playgrounds.find((item) => item.id === scene) ?? playgrounds[0];

  return (
    <Sequence
      key={`${locale ?? 'en'}-${current.id}`}
      summary={current.summary}
      actors={current.actors}
      steps={current.steps}
      badge="Simulation"
      requestLabel={fr ? 'Requête' : 'Request'}
      responseLabel={fr ? 'Réponse' : 'Response'}
    />
  );
}
