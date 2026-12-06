export type CognitoTokenClaims = Record<string, unknown> & {
  sub?: string;
  preferred_username?: string;
  email?: string;
  username?: string;
  client_id?: string;
  exp?: number;
};

export type IamMachine = {
  authenticated: boolean;
  clientId: string;
  productCode: string;
  scopes: string[];
};

export type AuthChallenge = {
  id: string;
  type: string;
  reason?: string | null;
  parameters?: {
    destination?: string | null;
    secretCode?: string | null;
  } | null;
};

export type HumanLoginResponse = {
  status: 'AUTHENTICATED' | 'CHALLENGE_REQUIRED';
  accessToken?: string | null;
  tokenType?: string | null;
  expiresIn?: number | null;
  refreshToken?: string | null;
  challenge?: AuthChallenge | null;
};

export type M2mTokenResult = {
  accessToken: string;
  tokenType?: string;
  expiresIn?: number;
};

export type RestrictedPermission = {
  permission: string;
  reason: string;
};

export type EffectiveAccessContext = {
  productId: string;
  tenantId: string;
  userId: string;
  membershipId: string;
  roles: string[];
  effectivePermissions: string[];
  restrictedPermissions: RestrictedPermission[];
  validUntil: string;
};

export type InternalJwtPreview = {
  tokenUse: string;
  accessToken?: string | null;
  claims: Record<string, string>;
  error?: string | null;
};

export type CatalogPermissionsHeadline = {
  productCode: string;
  displayName?: string;
  permissions?: { code: string }[];
};

export class PasswordRecoveryRequiredError extends Error {
  constructor(readonly username: string) {
    super('Password recovery is required');
    this.name = 'PasswordRecoveryRequiredError';
  }
}

export function iamConfig() {
  return {
    gatewayBaseUrl: (process.env.NEXT_PUBLIC_GATEWAY_BASE_URL ?? '').replace(/\/$/, ''),
    productCode: (process.env.NEXT_PUBLIC_PRODUCT_CODE ?? 'tisseria').trim() || 'tisseria',
    defaultTenantId: (process.env.NEXT_PUBLIC_DEFAULT_TENANT_ID ?? 'local').trim() || 'local',
  };
}

export function assertConfig(): void {
  if (!iamConfig().gatewayBaseUrl) {
    throw new Error('Missing env: VITE_GATEWAY_BASE_URL. Copy .env.example to .env.local');
  }
}

function authPath(suffix: string): string {
  const path = suffix.startsWith('/') ? suffix : `/${suffix}`;
  return `${iamConfig().gatewayBaseUrl}/auth${path}`;
}

function accessPath(suffix: string): string {
  const path = suffix.startsWith('/') ? suffix : `/${suffix}`;
  return `${iamConfig().gatewayBaseUrl}/access${path}`;
}

function devPath(suffix: string): string {
  const path = suffix.startsWith('/') ? suffix : `/${suffix}`;
  return `${iamConfig().gatewayBaseUrl}/dev${path}`;
}

function productPath(suffix: string): string {
  const path = suffix.startsWith('/') ? suffix : `/${suffix}`;
  return `${iamConfig().gatewayBaseUrl}${path}`;
}

async function parseIamFailure(response: Response, bodyOverride?: Record<string, unknown> | null) {
  const body = bodyOverride ?? ((await response.json().catch(() => null)) as Record<string, unknown> | null);
  if (body?.status === 'AUTHENTICATION_FAILED' && body.error && typeof body.error === 'object') {
    const err = body.error as { code?: string; message?: string };
    const code = err.code ? ` (${err.code})` : '';
    return { message: (err.message ?? 'Authentication failed') + code, code: err.code };
  }
  if (body?.message && typeof body.message === 'string') return { message: body.message };
  return { message: `Request failed (${response.status}).` };
}

async function readIamError(response: Response): Promise<string> {
  return (await parseIamFailure(response)).message;
}

export function decodeTokenClaims(accessToken: string): CognitoTokenClaims {
  const payload = accessToken.split('.')[1];
  if (!payload) throw new Error('Invalid Cognito access token.');
  const normalized = payload.replace(/-/g, '+').replace(/_/g, '/');
  const padded = normalized.padEnd(Math.ceil(normalized.length / 4) * 4, '=');
  try {
    return JSON.parse(atob(padded)) as CognitoTokenClaims;
  } catch {
    throw new Error('Unable to decode Cognito access token claims.');
  }
}

export function tokenClaim(claims: CognitoTokenClaims, name: string): string {
  const value = claims[name];
  return typeof value === 'string' && value.trim() ? value.trim() : '—';
}

export function tokenDisplayName(claims: CognitoTokenClaims): string {
  if (tokenClaim(claims, 'preferred_username') !== '—') return tokenClaim(claims, 'preferred_username');
  if (tokenClaim(claims, 'email') !== '—') return tokenClaim(claims, 'email');
  if (tokenClaim(claims, 'username') !== '—') return tokenClaim(claims, 'username');
  return tokenClaim(claims, 'sub');
}

export function shortenJwt(jwt: string): string {
  const trimmed = jwt.trim();
  if (trimmed.length <= 48) return trimmed;
  return `${trimmed.slice(0, 24)}…${trimmed.slice(-16)}`;
}

export function formatValidUntil(iso: string): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return iso;
  return new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' }).format(date);
}

export async function submitLogin(username: string, password: string): Promise<HumanLoginResponse> {
  const response = await fetch(authPath('/login'), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
    body: JSON.stringify({ username, password, productCode: iamConfig().productCode }),
  });
  if (!response.ok) {
    const body = (await response.json().catch(() => null)) as Record<string, unknown> | null;
    const failure = await parseIamFailure(response, body);
    if (failure.code === 'PASSWORD_RESET_REQUIRED') throw new PasswordRecoveryRequiredError(username);
    throw new Error(failure.message);
  }
  return (await response.json()) as HumanLoginResponse;
}

export async function respondToChallenge(
  challengeId: string,
  fields: { newPassword?: string; code?: string; method?: string },
): Promise<HumanLoginResponse> {
  const response = await fetch(authPath(`/login/challenges/${encodeURIComponent(challengeId)}/respond`), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
    body: JSON.stringify({ productCode: iamConfig().productCode, ...fields }),
  });
  if (!response.ok) throw new Error(await readIamError(response));
  return (await response.json()) as HumanLoginResponse;
}

export async function passwordForgot(username: string): Promise<void> {
  const response = await fetch(authPath('/password/forgot'), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
    body: JSON.stringify({ username, productCode: iamConfig().productCode }),
  });
  if (!response.ok) throw new Error(await readIamError(response));
}

export async function passwordConfirm(username: string, code: string, newPassword: string): Promise<void> {
  const response = await fetch(authPath('/password/confirm'), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
    body: JSON.stringify({ username, code, newPassword, productCode: iamConfig().productCode }),
  });
  if (!response.ok) throw new Error(await readIamError(response));
}

export async function totpEnroll(accessToken: string): Promise<{ secretCode: string }> {
  const response = await fetch(authPath('/mfa/totp/enroll'), {
    method: 'POST',
    headers: { Authorization: `Bearer ${accessToken}`, Accept: 'application/json' },
  });
  if (!response.ok) throw new Error(await readIamError(response));
  return (await response.json()) as { secretCode: string };
}

export async function totpVerify(accessToken: string, code: string): Promise<void> {
  const response = await fetch(authPath('/mfa/totp/verify'), {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${accessToken}`,
      'Content-Type': 'application/json',
      Accept: 'application/json',
    },
    body: JSON.stringify({ code }),
  });
  if (!response.ok) throw new Error(await readIamError(response));
}

export async function reportCompromise(accessToken: string): Promise<void> {
  const response = await fetch(authPath('/security/compromise'), {
    method: 'POST',
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  if (!response.ok) throw new Error(await readIamError(response));
}

export async function fetchInternalJwtPreview(accessToken: string): Promise<InternalJwtPreview> {
  const response = await fetch(devPath('/internal-jwt/preview'), {
    headers: { Authorization: `Bearer ${accessToken}`, Accept: 'application/json' },
  });
  const body = (await response.json().catch(() => null)) as InternalJwtPreview | null;
  if (!response.ok) throw new Error(body?.error?.trim() || `Platform JWT preview failed (${response.status}).`);
  if (body?.error) throw new Error(body.error);
  return body ?? { tokenUse: 'tisseria-internal', claims: {} };
}

export async function fetchCatalogPermissionsHeadline(accessToken: string): Promise<CatalogPermissionsHeadline> {
  const response = await fetch(productPath('/v1/products/permissions'), {
    headers: { Authorization: `Bearer ${accessToken}`, Accept: 'application/json' },
  });
  if (!response.ok) throw new Error(`Catalog API ${response.status}`);
  return (await response.json()) as CatalogPermissionsHeadline;
}

export async function fetchMyEffectiveAccess(accessToken: string, tenantId: string): Promise<EffectiveAccessContext> {
  const response = await fetch(accessPath(`/context/me/${encodeURIComponent(tenantId)}`), {
    headers: { Authorization: `Bearer ${accessToken}`, Accept: 'application/json' },
  });
  if (!response.ok) throw new Error(await readIamError(response));
  return (await response.json()) as EffectiveAccessContext;
}

export async function fetchM2mToken(): Promise<M2mTokenResult> {
  const response = await fetch(authPath('/m2m/token'), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
    body: JSON.stringify({ productCode: iamConfig().productCode }),
  });
  if (!response.ok) throw new Error(await readIamError(response));
  return (await response.json()) as M2mTokenResult;
}

export async function fetchM2mContext(accessToken: string): Promise<IamMachine> {
  const response = await fetch(authPath('/m2m/context'), {
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  if (response.status === 401) throw new Error('Machine token expired or invalid.');
  if (!response.ok) throw new Error(`IAM returned ${response.status}.`);
  return (await response.json()) as IamMachine;
}

export type AuthenticatedUser = {
  authenticated: boolean;
  userId: string;
  preferredUsername?: string | null;
  email?: string | null;
  username?: string | null;
  productCode: string;
};

export type CatalogPermission = {
  module: string;
  moduleKey?: string | null;
  subModule: string;
  subModuleKey?: string | null;
  code: string;
  label?: string | null;
  action?: string | null;
  commercialFeature?: string | null;
};

export type ProductCatalog = {
  productCode: string;
  displayName?: string | null;
  catalogVersion?: string | null;
  schemaVersion?: string | null;
  permissions: CatalogPermission[];
};

export type Membership = {
  membershipId: string;
  productId: string;
  tenantId: string;
  userId: string;
  roles: string[];
  state: 'ACTIVE' | 'SUSPENDED' | 'REMOVED';
  origin: 'ACCOUNT_OPENING' | 'GRANTED';
};

export type ProductRoleSummary = {
  code: string;
  name: string;
  description: string;
  permissionCount: number;
  state: 'ACTIVE';
};

export type ProductRole = {
  code: string;
  name: string;
  description: string;
  catalogVersion: string;
  permissionCount: number;
  permissions: { code: string; commercialFeature?: string | null }[];
};

function bearer(accessToken: string, json = false): HeadersInit {
  return {
    Authorization: `Bearer ${accessToken}`,
    Accept: 'application/json',
    ...(json ? { 'Content-Type': 'application/json' } : {}),
  };
}

async function iamJson<T>(response: Response): Promise<T> {
  if (!response.ok) throw new Error(await readIamError(response));
  if (response.status === 204) return undefined as T;
  return (await response.json()) as T;
}

function tenantPath(tenantId: string, suffix: string): string {
  return productPath(`/tenants/${encodeURIComponent(tenantId)}${suffix}`);
}

export async function fetchMe(accessToken: string): Promise<AuthenticatedUser> {
  return iamJson(await fetch(authPath('/me'), { headers: bearer(accessToken) }));
}

export async function logout(accessToken: string): Promise<void> {
  await iamJson<void>(await fetch(authPath('/logout'), { method: 'POST', headers: bearer(accessToken) }));
}

export async function fetchProductCatalog(accessToken: string): Promise<ProductCatalog> {
  return iamJson(await fetch(productPath('/v1/products/permissions'), { headers: bearer(accessToken) }));
}

export async function listMemberships(accessToken: string, tenantId: string): Promise<Membership[]> {
  const body = await iamJson<{ memberships: Membership[] }>(
    await fetch(tenantPath(tenantId, '/memberships'), { headers: bearer(accessToken) }),
  );
  return body.memberships;
}

export async function createMembership(
  accessToken: string,
  tenantId: string,
  userId: string,
  roles: string[],
): Promise<Membership> {
  return iamJson(
    await fetch(tenantPath(tenantId, '/memberships'), {
      method: 'POST',
      headers: bearer(accessToken, true),
      body: JSON.stringify({ userId, roles }),
    }),
  );
}

export async function membershipAction(
  accessToken: string,
  tenantId: string,
  userId: string,
  action: 'suspend' | 'activate' | 'remove',
): Promise<Membership> {
  return iamJson(
    await fetch(tenantPath(tenantId, `/memberships/${encodeURIComponent(userId)}/${action}`), {
      method: 'POST',
      headers: bearer(accessToken),
    }),
  );
}

export async function replaceMembershipRoles(
  accessToken: string,
  tenantId: string,
  userId: string,
  roles: string[],
): Promise<Membership> {
  return iamJson(
    await fetch(tenantPath(tenantId, `/memberships/${encodeURIComponent(userId)}/roles`), {
      method: 'POST',
      headers: bearer(accessToken, true),
      body: JSON.stringify({ roles }),
    }),
  );
}

export async function listRoles(accessToken: string, tenantId: string): Promise<ProductRoleSummary[]> {
  const body = await iamJson<{ roles: ProductRoleSummary[] }>(
    await fetch(tenantPath(tenantId, '/roles'), { headers: bearer(accessToken) }),
  );
  return body.roles;
}

export async function getRole(accessToken: string, tenantId: string, roleCode: string): Promise<ProductRole> {
  return iamJson(
    await fetch(tenantPath(tenantId, `/roles/${encodeURIComponent(roleCode)}`), { headers: bearer(accessToken) }),
  );
}

export async function createRole(
  accessToken: string,
  tenantId: string,
  body: { code: string; name: string; description?: string; permissions: string[] },
): Promise<ProductRole> {
  return iamJson(
    await fetch(tenantPath(tenantId, '/roles'), {
      method: 'POST',
      headers: bearer(accessToken, true),
      body: JSON.stringify(body),
    }),
  );
}

export async function replaceRole(
  accessToken: string,
  tenantId: string,
  roleCode: string,
  body: { name: string; description?: string; permissions: string[] },
): Promise<ProductRole> {
  return iamJson(
    await fetch(tenantPath(tenantId, `/roles/${encodeURIComponent(roleCode)}`), {
      method: 'PUT',
      headers: bearer(accessToken, true),
      body: JSON.stringify(body),
    }),
  );
}

export const sessionKeys = {
  human: 'access_token',
  machine: 'm2m_access_token',
  recovery: 'expect_security_recovery',
  emailHint: 'recovery_email_hint',
} as const;
