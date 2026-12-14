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

export class InvalidCredentialsError extends Error {
  constructor() {
    super('INVALID_CREDENTIALS');
    this.name = 'InvalidCredentialsError';
  }
}

export const UNEXPECTED_ERROR_REF = 'ERR-001';

export class UnexpectedError extends Error {
  readonly ref = UNEXPECTED_ERROR_REF;
  constructor() {
    super(UNEXPECTED_ERROR_REF);
    this.name = 'UnexpectedError';
  }
}

type Translate = (fr: string, en: string) => string;

export function unexpectedErrorMessage(t: Translate) {
  return t('Une erreur est survenue.', 'An unexpected error occurred.');
}

export function displayIamError(cause: unknown, t: Translate, fallback?: string): string {
  if (cause instanceof InvalidCredentialsError) {
    return t('Identifiants incorrects.', 'Incorrect email or password.');
  }
  if (cause instanceof ForbiddenError || isTechnicalForbidden(cause)) {
    return t('Cette opération n’est pas autorisée.', 'This operation is not authorized.');
  }
  if (cause instanceof IamClientError) {
    return iamClientMessage(cause, t);
  }
  if (cause instanceof UnexpectedError || isUnsafeClientError(cause)) {
    return unexpectedErrorMessage(t);
  }
  if (cause instanceof Error && cause.message.trim()) {
    return cause.message;
  }
  return fallback ?? unexpectedErrorMessage(t);
}

function iamClientMessage(cause: IamClientError, t: Translate): string {
  switch (cause.code) {
    case 'ACCESS_DENIED':
    case 'INSUFFICIENT_SCOPE':
      return t('Cette opération n’est pas autorisée.', 'This operation is not authorized.');
    case 'MEMBERSHIP_CONFLICT':
      return t(
        'Un collaborateur avec ce nom d’usage ou cet email existe déjà sur ce client.',
        'A collaborator with this display name or email already exists on this client.',
      );
    case 'UNKNOWN_ROLE':
      return t('Un des rôles n’est pas enregistré pour ce produit.', 'One of the roles is not registered for this product.');
    case 'UNKNOWN_PERMISSION':
      return t('Une permission choisie n’est pas dans le catalogue de ce produit.', 'A selected permission is not in this product’s catalog.');
    case 'ROLE_CONFLICT':
      return t('Un rôle avec ce code ou ce nom existe déjà pour ce produit.', 'A role with this code or name already exists for this product.');
    case 'INVALID_REQUEST':
      return t('La demande n’est pas valide. Vérifiez les champs saisis.', 'The request is not valid. Check the fields you entered.');
    case 'ACCESS_CONTEXT_UNAVAILABLE':
      return t('L’invitation par email n’est pas disponible pour le moment.', 'Email invitation is not available right now.');
    case 'GRANT_CONFLICT':
      return t('Les accès ont changé pendant l’enregistrement. Réessayez.', 'Access changed while saving. Try again.');
    default:
      if (cause.message.trim() && !isUnsafeClientError(cause) && !isTechnicalForbidden(cause)) {
        return cause.message;
      }
      return t('Cette opération n’est pas autorisée.', 'This operation is not authorized.');
  }
}

function isTechnicalForbidden(cause: unknown): boolean {
  const text = cause instanceof Error ? cause.message : String(cause ?? '');
  return /outside grant administration scope|missing effective permission|expected authenticated jwt|invalid grant administration/i.test(
    text,
  );
}

function isUnsafeClientError(cause: unknown): boolean {
  const text = cause instanceof Error ? cause.message : String(cause ?? '');
  const trimmed = text.trim();
  if (!trimmed) return false;
  return (
    trimmed.startsWith('{') ||
    trimmed.startsWith('[') ||
    /internal server error/i.test(trimmed) ||
    /"timestamp"\s*:/.test(trimmed) ||
    /"path"\s*:/.test(trimmed) ||
    /Request failed \(5\d\d\)/.test(trimmed) ||
    trimmed === UNEXPECTED_ERROR_REF
  );
}

function isUnexpectedFailure(response: Response, body: Record<string, unknown> | null): boolean {
  if (response.status >= 500) return true;
  if (body?.code === 'UNEXPECTED_ERROR' || body?.errorRef === UNEXPECTED_ERROR_REF) return true;
  if (typeof body?.error === 'string' && /internal server error/i.test(body.error)) return true;
  if (typeof body?.status === 'number' && body.status >= 500) return true;
  if (typeof body?.timestamp === 'string' && typeof body?.path === 'string') return true;
  return false;
}

async function iamFetch(input: string, init?: RequestInit): Promise<Response> {
  const headers = new Headers(init?.headers);
  if (!headers.has('X-Tisseria-Product')) {
    const product = selectedProductCode();
    if (product) headers.set('X-Tisseria-Product', product);
  }
  if (!headers.has('X-Tisseria-Tenant-Id')) {
    const tenant = selectedTenantId();
    if (tenant) headers.set('X-Tisseria-Tenant-Id', tenant);
  }
  headers.set('Cache-Control', 'no-store');
  headers.set('Pragma', 'no-cache');
  try {
    return await globalThis.fetch(input, { ...init, headers });
  } catch {
    throw new UnexpectedError();
  }
}

const storedProductKey = 'tisseria.product';

export function selectedProductCode(): string {
  if (typeof sessionStorage !== 'undefined') {
    const stored = sessionStorage.getItem(storedProductKey)?.trim().toLowerCase();
    if (stored) return stored;
  }
  return (process.env.NEXT_PUBLIC_PRODUCT_CODE ?? 'tisseria').trim().toLowerCase() || 'tisseria';
}

function selectedTenantId(): string {
  if (typeof sessionStorage === 'undefined') return '';
  return sessionStorage.getItem(sessionKeys.tenant)?.trim() ?? '';
}

export function rememberProduct(product: string) {
  const code = product.trim().toLowerCase();
  if (!code) return;
  sessionStorage.setItem(storedProductKey, code);
}

/** A new sign-in must not reuse the previous product or client. */
export function forgetStoredContext() {
  sessionStorage.removeItem(storedProductKey);
  sessionStorage.removeItem(sessionKeys.tenant);
}

export function iamConfig() {
  return {
    gatewayBaseUrl: (process.env.NEXT_PUBLIC_GATEWAY_BASE_URL ?? '').replace(/\/$/, ''),
    productCode: (process.env.NEXT_PUBLIC_PRODUCT_CODE ?? 'tisseria').trim().toLowerCase() || 'tisseria',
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
  if (isUnexpectedFailure(response, body)) {
    return { unexpected: true as const, message: UNEXPECTED_ERROR_REF };
  }
  if (body?.status === 'AUTHENTICATION_FAILED' && body.error && typeof body.error === 'object') {
    const err = body.error as { code?: string; message?: string };
    if (err.code === 'IDENTITY_PROVIDER_ERROR' || isUnsafeClientError(new Error(err.message ?? ''))) {
      return { unexpected: true as const, message: UNEXPECTED_ERROR_REF };
    }
    return { message: err.message ?? 'Authentication failed', code: err.code };
  }
  if (body?.message && typeof body.message === 'string' && !isUnsafeClientError(new Error(body.message))) {
    return { message: body.message, code: typeof body.code === 'string' ? body.code : undefined };
  }
  return { unexpected: true as const, message: UNEXPECTED_ERROR_REF };
}

async function rejectIam(response: Response, bodyOverride?: Record<string, unknown> | null, username?: string): Promise<never> {
  const failure = await parseIamFailure(response, bodyOverride);
  if (failure.unexpected) throw new UnexpectedError();
  if (failure.code === 'PASSWORD_RESET_REQUIRED' && username) {
    throw new PasswordRecoveryRequiredError(username);
  }
  if (response.status === 401 || failure.code === 'INVALID_CREDENTIALS') {
    throw new InvalidCredentialsError();
  }
  if (response.status === 403 || failure.code === 'ACCESS_DENIED' || failure.code === 'INSUFFICIENT_SCOPE') {
    throw new ForbiddenError();
  }
  throw new IamClientError(failure.code, failure.message);
}

export async function submitLogin(username: string, password: string): Promise<HumanLoginResponse> {
  const product = iamConfig().productCode;
  const response = await iamFetch(authPath('/login'), {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'application/json',
      'X-Tisseria-Product': product,
    },
    body: JSON.stringify({ username, password, productCode: product }),
  });
  if (!response.ok) {
    const body = (await response.json().catch(() => null)) as Record<string, unknown> | null;
    await rejectIam(response, body, username);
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
  const product = iamConfig().productCode;
  const response = await iamFetch(authPath(`/login/challenges/${encodeURIComponent(challengeId)}/respond`), {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'application/json',
      'X-Tisseria-Product': product,
    },
    body: JSON.stringify({ productCode: product, ...fields }),
  });
  if (!response.ok) await rejectIam(response);
  return pickLoginFields(await response.json());
}

export async function passwordForgot(username: string): Promise<void> {
  const response = await iamFetch(authPath('/password/forgot'), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
    body: JSON.stringify({ username, productCode: iamConfig().productCode }),
  });
  if (!response.ok) await rejectIam(response);
}

export async function passwordConfirm(username: string, code: string, newPassword: string): Promise<void> {
  const response = await iamFetch(authPath('/password/confirm'), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
    body: JSON.stringify({ username, code, newPassword, productCode: iamConfig().productCode }),
  });
  if (!response.ok) await rejectIam(response);
}

export async function totpEnroll(accessToken: string): Promise<{ secretCode: string }> {
  const response = await iamFetch(authPath('/mfa/totp/enroll'), {
    method: 'POST',
    headers: { Authorization: `Bearer ${accessToken}`, Accept: 'application/json' },
  });
  if (!response.ok) await rejectIam(response);
  return (await response.json()) as { secretCode: string };
}

export async function totpVerify(accessToken: string, code: string): Promise<void> {
  const response = await iamFetch(authPath('/mfa/totp/verify'), {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${accessToken}`,
      'Content-Type': 'application/json',
      Accept: 'application/json',
    },
    body: JSON.stringify({ code }),
  });
  if (!response.ok) await rejectIam(response);
}

export async function reportCompromise(accessToken: string): Promise<void> {
  const response = await iamFetch(authPath('/security/compromise'), {
    method: 'POST',
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  if (!response.ok) await rejectIam(response);
}

export class ConsoleAccessDeniedError extends Error {
  constructor() {
    super('CONSOLE_ACCESS_DENIED');
    this.name = 'ConsoleAccessDeniedError';
  }
}

export async function fetchMyEffectiveAccess(
  accessToken: string,
  tenantId: string,
  productCode?: string,
): Promise<EffectiveAccessContext> {
  const product = productCode?.trim().toLowerCase();
  const response = await iamFetch(accessPath(`/context/me/${encodeURIComponent(tenantId)}`), {
    headers: {
      Authorization: `Bearer ${accessToken}`,
      Accept: 'application/json',
      'X-Tisseria-Tenant-Id': tenantId,
      ...(product ? { 'X-Tisseria-Product': product } : {}),
    },
  });
  if (response.status === 401) throw new SessionExpiredError();
  if (response.status === 403) throw new ConsoleAccessDeniedError();
  if (!response.ok) await rejectIam(response);
  return (await response.json()) as EffectiveAccessContext;
}

export class SessionExpiredError extends Error {
  constructor() {
    super('SESSION_EXPIRED');
    this.name = 'SessionExpiredError';
  }
}

export class ForbiddenError extends Error {
  readonly code = 'ACCESS_DENIED';
  constructor() {
    super('ACCESS_DENIED');
    this.name = 'ForbiddenError';
  }
}

export class IamClientError extends Error {
  constructor(
    readonly code: string | undefined,
    message: string,
  ) {
    super(message);
    this.name = 'IamClientError';
  }
}

export type AuthenticatedUser = {
  authenticated: boolean;
  membershipId?: string | null;
  preferredUsername?: string | null;
  membershipUsername?: string | null;
  email?: string | null;
  username?: string | null;
  firstName?: string | null;
  lastName?: string | null;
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
    await iamFetch(accessPath(`/grant-decisions/${encodeURIComponent(targetProductId)}${query}`), {
      headers: bearer(accessToken),
    }),
  );
  return body.allowed;
}

export async function listRegisteredProducts(accessToken: string): Promise<string[]> {
  const { productCodes } = await iamJson<{ productCodes: string[] }>(
    await iamFetch(productPath('/v1/products'), { headers: catalogHeaders(accessToken) }),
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
  return iamJson(await iamFetch(productGrantPath(key), { headers: bearer(accessToken), cache: 'no-store' }));
}

export async function replaceProductGrant(accessToken: string, key: ProductGrantKey, grant: ProductGrant): Promise<ProductGrant> {
  const response = await iamFetch(productGrantPath(key), {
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
  origin: 'ACCOUNT_OPENING' | 'GRANTED' | 'PLATFORM_GRANT';
  username?: string | null;
  firstName?: string | null;
  lastName?: string | null;
  phoneNumber?: string | null;
  email?: string | null;
  createdAt?: string | null;
  lastLoginAt?: string | null;
  emailVerified?: boolean | null;
  phoneVerified?: boolean | null;
};

export type PersonSeat = {
  membershipId: string;
  productId: string;
  tenantId: string;
  roles: string[];
  state: Membership['state'];
  origin: Membership['origin'];
};

export type PersonSeats = {
  externalId: string;
  username?: string | null;
  firstName?: string | null;
  lastName?: string | null;
  email?: string | null;
  phoneNumber?: string | null;
  phoneVerified?: boolean | null;
  seats: PersonSeat[];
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
  if (response.status === 403) {
    const failure = await parseIamFailure(response);
    if (failure.unexpected) throw new UnexpectedError();
    throw new ForbiddenError();
  }
  if (!response.ok) await rejectIam(response);
  if (response.status === 204) return undefined as T;
  return (await response.json()) as T;
}

function tenantPath(tenantId: string, suffix: string): string {
  return productPath(`/tenants/${encodeURIComponent(tenantId)}${suffix}`);
}

export async function fetchMe(accessToken: string, tenantId?: string): Promise<AuthenticatedUser> {
  const tenant = tenantId?.trim();
  return iamJson(
    await iamFetch(authPath('/me'), {
      headers: {
        Authorization: `Bearer ${accessToken}`,
        Accept: 'application/json',
        ...(tenant ? { 'X-Tisseria-Tenant-Id': tenant } : {}),
      },
    }),
  );
}

export async function logout(accessToken: string): Promise<void> {
  await iamJson<void>(await iamFetch(authPath('/logout'), { method: 'POST', headers: bearer(accessToken) }));
}

function catalogHeaders(accessToken: string): HeadersInit {
  return {
    ...bearer(accessToken),
    // The catalog sits on the console host and only accepts an internal JWT for that host product.
    // After a seat switch, session product/tenant would mint an Escalia JWT and the catalog would reject it.
    'X-Tisseria-Product': iamConfig().productCode,
    'X-Tisseria-Tenant-Id': '',
  };
}

export async function fetchProductCatalog(accessToken: string, productCode = iamConfig().productCode): Promise<ProductCatalog> {
  const specific = await iamFetch(productPath(`/api/v1/products/${encodeURIComponent(productCode)}/permissions`), {
    headers: catalogHeaders(accessToken),
  });
  if (specific.ok) return (await specific.json()) as ProductCatalog;
  if (productCode === iamConfig().productCode) {
    return iamJson(await iamFetch(productPath('/v1/products/permissions'), { headers: catalogHeaders(accessToken) }));
  }
  return rejectIam(specific);
}

export async function listMemberships(accessToken: string, tenantId: string): Promise<Membership[]> {
  const body = await iamJson<{ memberships: Membership[] }>(
    await iamFetch(tenantPath(tenantId, '/memberships'), { headers: bearer(accessToken) }),
  );
  return body.memberships;
}

export async function getMembership(accessToken: string, tenantId: string, membershipId: string): Promise<Membership> {
  return iamJson(
    await iamFetch(tenantPath(tenantId, `/memberships/${encodeURIComponent(membershipId)}`), { headers: bearer(accessToken) }),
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
    await iamFetch(tenantPath(tenantId, '/collaborators'), {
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
    await iamFetch(tenantPath(tenantId, '/memberships'), {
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
    await iamFetch(tenantPath(tenantId, `/memberships/${encodeURIComponent(membershipId)}/${action}`), {
      method: 'POST',
      headers: bearer(accessToken),
    }),
  );
}

export async function updateMembershipProfile(
  accessToken: string,
  tenantId: string,
  membershipId: string,
  profile: { firstName: string; lastName: string; phoneNumber?: string },
): Promise<Membership> {
  return iamJson(
    await iamFetch(tenantPath(tenantId, `/memberships/${encodeURIComponent(membershipId)}/profile`), {
      method: 'PATCH',
      headers: bearer(accessToken, true),
      body: JSON.stringify(profile),
    }),
  );
}

export async function listMembershipSeats(accessToken: string, tenantId: string, membershipId: string): Promise<PersonSeats> {
  return iamJson(
    await iamFetch(tenantPath(tenantId, `/memberships/${encodeURIComponent(membershipId)}/seats`), {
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
    await iamFetch(tenantPath(tenantId, `/memberships/${encodeURIComponent(membershipId)}/roles`), {
      method: 'POST',
      headers: bearer(accessToken, true),
      body: JSON.stringify({ roles }),
    }),
  );
}

export async function listRoles(accessToken: string, tenantId: string): Promise<ProductRoleSummary[]> {
  const body = await iamJson<{ roles: ProductRoleSummary[] }>(
    await iamFetch(tenantPath(tenantId, '/roles'), { headers: bearer(accessToken) }),
  );
  return body.roles;
}

export async function getRole(accessToken: string, tenantId: string, roleCode: string): Promise<ProductRole> {
  return iamJson(
    await iamFetch(tenantPath(tenantId, `/roles/${encodeURIComponent(roleCode)}`), { headers: bearer(accessToken) }),
  );
}

export async function createRole(
  accessToken: string,
  tenantId: string,
  body: { code: string; name: string; description?: string; permissions: string[] },
): Promise<ProductRole> {
  return iamJson(
    await iamFetch(tenantPath(tenantId, '/roles'), {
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
    await iamFetch(tenantPath(tenantId, `/roles/${encodeURIComponent(roleCode)}`), {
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
    await iamFetch(tenantPath(tenantId, `/products/${encodeURIComponent(targetProductId)}/roles`), {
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
    await iamFetch(tenantPath(tenantId, `/collaborators/${encodeURIComponent(subject)}/product-access`), {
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
    await iamFetch(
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
