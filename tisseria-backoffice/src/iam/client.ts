export type AuthChallenge = {
  id: string;
  type: string;
  reason?: string | null;
  parameters?: {
    destination?: string | null;
    secretCode?: string | null;
  } | null;
};

// The IAM login payload also carries a refresh token. The console never reads, stores or forwards it.
export type HumanLoginResponse = {
  status: 'AUTHENTICATED' | 'CHALLENGE_REQUIRED';
  accessToken?: string | null;
  challenge?: AuthChallenge | null;
};

export type RestrictedPermission = {
  permission: string;
  reason: string;
};

export type EffectiveAccessContext = {
  productId: string;
  tenantId: string;
  membershipId: string;
  roles: string[];
  effectivePermissions: string[];
  restrictedPermissions: RestrictedPermission[];
  validUntil: string;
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
    docsBaseUrl: (process.env.NEXT_PUBLIC_DOCS_BASE_URL ?? '').replace(/\/$/, ''),
  };
}

export function assertConfig(): void {
  if (!iamConfig().gatewayBaseUrl) {
    throw new Error('Missing env: NEXT_PUBLIC_GATEWAY_BASE_URL. Copy .env.example to .env.local');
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
  return pickLoginFields(await response.json());
}

function pickLoginFields(body: Record<string, unknown>): HumanLoginResponse {
  return {
    status: body.status as HumanLoginResponse['status'],
    accessToken: typeof body.accessToken === 'string' ? body.accessToken : null,
    challenge: (body.challenge as AuthChallenge | null | undefined) ?? null,
  };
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
  return pickLoginFields(await response.json());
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

export class ConsoleAccessDeniedError extends Error {
  constructor() {
    super('CONSOLE_ACCESS_DENIED');
    this.name = 'ConsoleAccessDeniedError';
  }
}

export async function fetchMyEffectiveAccess(accessToken: string, tenantId: string): Promise<EffectiveAccessContext> {
  const response = await fetch(accessPath(`/context/me/${encodeURIComponent(tenantId)}`), {
    headers: {
      Authorization: `Bearer ${accessToken}`,
      Accept: 'application/json',
      'X-Tisseria-Tenant-Id': tenantId,
    },
  });
  if (response.status === 401) throw new SessionExpiredError();
  if (response.status === 403) throw new ConsoleAccessDeniedError();
  if (!response.ok) throw new Error(await readIamError(response));
  return (await response.json()) as EffectiveAccessContext;
}

export class SessionExpiredError extends Error {
  constructor() {
    super('SESSION_EXPIRED');
    this.name = 'SessionExpiredError';
  }
}

export class ForbiddenError extends Error {
  constructor(message: string) {
    super(message);
    this.name = 'ForbiddenError';
  }
}

export type AuthenticatedUser = {
  authenticated: boolean;
  userId: string;
  preferredUsername?: string | null;
  membershipUsername?: string | null;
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

export async function fetchProductGrantDecision(
  accessToken: string,
  targetProductId: string,
  tenantId?: string,
): Promise<boolean> {
  const query = tenantId ? `?tenantId=${encodeURIComponent(tenantId)}` : '';
  const body = await iamJson<{ allowed: boolean }>(
    await fetch(accessPath(`/grant-decisions/${encodeURIComponent(targetProductId)}${query}`), {
      headers: bearer(accessToken),
    }),
  );
  return body.allowed;
}

export async function listRegisteredProducts(accessToken: string): Promise<string[]> {
  const { productCodes } = await iamJson<{ productCodes: string[] }>(
    await fetch(productPath('/v1/products'), { headers: bearer(accessToken) }),
  );
  return productCodes;
}

export type ProductGrantKey = { sourceProductId: string; subject: string; targetProductId: string };
export type ProductGrant = { productGlobal: boolean; tenantIds: string[] };

export class ProductGrantConflictError extends Error {
  constructor() {
    super('Product grant changed concurrently');
    this.name = 'ProductGrantConflictError';
  }
}

function productGrantPath({ sourceProductId, subject, targetProductId }: ProductGrantKey): string {
  return accessPath(`/grants/${[sourceProductId, subject, targetProductId].map(encodeURIComponent).join('/')}`);
}

export async function getProductGrant(accessToken: string, key: ProductGrantKey): Promise<ProductGrant> {
  return iamJson(await fetch(productGrantPath(key), { headers: bearer(accessToken), cache: 'no-store' }));
}

export async function replaceProductGrant(accessToken: string, key: ProductGrantKey, grant: ProductGrant): Promise<ProductGrant> {
  const response = await fetch(productGrantPath(key), {
    method: 'PUT',
    headers: bearer(accessToken, true),
    body: JSON.stringify(grant),
  });
  if (response.status === 409) throw new ProductGrantConflictError();
  return iamJson(response);
}

export type Membership = {
  membershipId: string;
  productId: string;
  tenantId: string;
  externalId: string;
  roles: string[];
  state: 'INVITED' | 'ACTIVATION_PENDING' | 'ACTIVE' | 'SUSPENDED' | 'REMOVED';
  origin: 'ACCOUNT_OPENING' | 'GRANTED';
  username?: string | null;
  firstName?: string | null;
  lastName?: string | null;
  phoneNumber?: string | null;
  email?: string | null;
  createdAt?: string | null;
  lastLoginAt?: string | null;
  emailVerified?: boolean | null;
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
  if (response.status === 401) throw new SessionExpiredError();
  if (response.status === 403) throw new ForbiddenError(await readIamError(response));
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

export async function fetchProductCatalog(accessToken: string, productCode = iamConfig().productCode): Promise<ProductCatalog> {
  const specific = await fetch(productPath(`/api/v1/products/${encodeURIComponent(productCode)}/permissions`), {
    headers: bearer(accessToken),
  });
  if (specific.ok) return (await specific.json()) as ProductCatalog;
  if (productCode === iamConfig().productCode) {
    return iamJson(await fetch(productPath('/v1/products/permissions'), { headers: bearer(accessToken) }));
  }
  throw new Error(await readIamError(specific));
}

export async function listMemberships(accessToken: string, tenantId: string): Promise<Membership[]> {
  const body = await iamJson<{ memberships: Membership[] }>(
    await fetch(tenantPath(tenantId, '/memberships'), { headers: bearer(accessToken) }),
  );
  return body.memberships;
}

export async function getMembership(accessToken: string, tenantId: string, membershipId: string): Promise<Membership> {
  return iamJson(
    await fetch(tenantPath(tenantId, `/memberships/${encodeURIComponent(membershipId)}`), { headers: bearer(accessToken) }),
  );
}

export type CollaboratorProductAccessPayload = {
  targetProductId: string;
  productGlobal?: boolean;
  tenantIds?: string[];
};

export type CreateCollaboratorPayload = {
  username: string;
  firstName: string;
  lastName: string;
  email: string;
  phoneNumber?: string;
  roles: string[];
  sendInvitation: boolean;
  productAccess?: CollaboratorProductAccessPayload[];
};

export type CreateCollaboratorResult = {
  membership: Membership;
  loginUsername: string;
  identityCreated: boolean;
  invitationSent: boolean;
  temporaryPassword?: string | null;
};

export async function createCollaborator(
  accessToken: string,
  tenantId: string,
  payload: CreateCollaboratorPayload,
): Promise<CreateCollaboratorResult> {
  return iamJson(
    await fetch(tenantPath(tenantId, '/collaborators'), {
      method: 'POST',
      headers: bearer(accessToken, true),
      body: JSON.stringify(payload),
    }),
  );
}

export async function createMembership(
  accessToken: string,
  tenantId: string,
  externalId: string,
  roles: string[],
): Promise<Membership> {
  return iamJson(
    await fetch(tenantPath(tenantId, '/memberships'), {
      method: 'POST',
      headers: bearer(accessToken, true),
      body: JSON.stringify({ externalId, roles }),
    }),
  );
}

export async function membershipAction(
  accessToken: string,
  tenantId: string,
  membershipId: string,
  action: 'suspend' | 'activate' | 'remove',
): Promise<Membership> {
  return iamJson(
    await fetch(tenantPath(tenantId, `/memberships/${encodeURIComponent(membershipId)}/${action}`), {
      method: 'POST',
      headers: bearer(accessToken),
    }),
  );
}

export async function replaceMembershipRoles(
  accessToken: string,
  tenantId: string,
  membershipId: string,
  roles: string[],
): Promise<Membership> {
  return iamJson(
    await fetch(tenantPath(tenantId, `/memberships/${encodeURIComponent(membershipId)}/roles`), {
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

export type CollaboratorProductAccessSummary = {
  accessibleProducts: number;
  authorizedTenants: number;
  assignedRoles: number;
};

export type CollaboratorRoleOption = {
  code: string;
  name: string;
};

export type CollaboratorTenantAccess = {
  tenantId: string;
  enabled: boolean;
  membershipId?: string | null;
  membershipState?: string | null;
  roles: string[];
};

export type CollaboratorProductEntry = {
  productId: string;
  displayName: string;
  productGlobal: boolean;
  accessibleTenantCount: number;
  totalTenantCount: number;
  availableRoles: CollaboratorRoleOption[];
  tenants: CollaboratorTenantAccess[];
};

export type CollaboratorProductAccess = {
  sourceProductId: string;
  subject: string;
  summary: CollaboratorProductAccessSummary;
  products: CollaboratorProductEntry[];
};

export async function listTargetProductRoles(
  accessToken: string,
  tenantId: string,
  targetProductId: string,
): Promise<CollaboratorRoleOption[]> {
  const body = await iamJson<{ productId: string; roles: CollaboratorRoleOption[] }>(
    await fetch(tenantPath(tenantId, `/products/${encodeURIComponent(targetProductId)}/roles`), {
      headers: bearer(accessToken),
    }),
  );
  return body.roles;
}

export async function getCollaboratorProductAccess(
  accessToken: string,
  tenantId: string,
  subject: string,
): Promise<CollaboratorProductAccess> {
  return iamJson(
    await fetch(tenantPath(tenantId, `/collaborators/${encodeURIComponent(subject)}/product-access`), {
      headers: bearer(accessToken),
    }),
  );
}

export async function updateCollaboratorTenantAccess(
  accessToken: string,
  tenantId: string,
  subject: string,
  targetProductId: string,
  targetTenantId: string,
  body: { enabled: boolean; roles: string[] },
): Promise<CollaboratorProductAccess> {
  return iamJson(
    await fetch(
      tenantPath(
        tenantId,
        `/collaborators/${encodeURIComponent(subject)}/product-access/${encodeURIComponent(targetProductId)}/tenants/${encodeURIComponent(targetTenantId)}`,
      ),
      {
        method: 'PUT',
        headers: bearer(accessToken, true),
        body: JSON.stringify(body),
      },
    ),
  );
}

export const sessionKeys = {
  human: 'access_token',
  recovery: 'expect_security_recovery',
  emailHint: 'recovery_email_hint',
  tenant: 'tisseria.tenant',
} as const;
