import './style.css';

type CognitoTokenClaims = Record<string, unknown> & {
  sub?: string;
  preferred_username?: string;
  email?: string;
  username?: string;
  client_id?: string;
  exp?: number;
};

type IamMachine = {
  authenticated: boolean;
  clientId: string;
  productCode: string;
  scopes: string[];
};

type AuthChallenge = {
  id: string;
  type: string;
  reason?: string | null;
  parameters?: {
    destination?: string | null;
    secretCode?: string | null;
  } | null;
};

type HumanLoginResponse = {
  status: 'AUTHENTICATED' | 'CHALLENGE_REQUIRED';
  accessToken?: string | null;
  tokenType?: string | null;
  expiresIn?: number | null;
  refreshToken?: string | null;
  challenge?: AuthChallenge | null;
};

type M2mTokenResult = {
  accessToken: string;
  tokenType?: string;
  expiresIn?: number;
};

type RestrictedPermission = {
  permission: string;
  reason: string;
};

type EffectiveAccessContext = {
  productId: string;
  tenantId: string;
  userId: string;
  membershipId: string;
  roles: string[];
  effectivePermissions: string[];
  restrictedPermissions: RestrictedPermission[];
  validUntil: string;
};

type InternalJwtPreview = {
  tokenUse: string;
  accessToken?: string | null;
  claims: Record<string, string>;
  error?: string | null;
};

type CatalogPermissionsHeadline = {
  productCode: string;
  displayName?: string;
  permissions?: { code: string }[];
};

type AuthMode = 'h2m' | 'm2m';

class PasswordRecoveryRequiredError extends Error {
  constructor(readonly username: string) {
    super('Password recovery is required');
    this.name = 'PasswordRecoveryRequiredError';
  }
}

type PendingChallenge = {
  challenge: AuthChallenge;
  usernameHint?: string;
};

function gatewayBaseUrl(): string {
  const raw =
    (import.meta.env.VITE_GATEWAY_BASE_URL as string | undefined) ??
    (import.meta.env.VITE_IAM_BASE_URL as string | undefined) ??
    '';
  return raw.replace(/\/$/, '');
}

function authPath(suffix: string): string {
  const path = suffix.startsWith('/') ? suffix : `/${suffix}`;
  return `${gatewayBaseUrl()}/auth${path}`;
}

function accessPath(suffix: string): string {
  const path = suffix.startsWith('/') ? suffix : `/${suffix}`;
  return `${gatewayBaseUrl()}/access${path}`;
}

function devPath(suffix: string): string {
  const path = suffix.startsWith('/') ? suffix : `/${suffix}`;
  return `${gatewayBaseUrl()}/dev${path}`;
}

function productPath(suffix: string): string {
  const path = suffix.startsWith('/') ? suffix : `/${suffix}`;
  return `${gatewayBaseUrl()}${path}`;
}

const config = {
  get gatewayBaseUrl() {
    return gatewayBaseUrl();
  },
  productCode: ((import.meta.env.VITE_PRODUCT_CODE as string | undefined) ?? 'tisseria').trim(),
  get defaultTenantId() {
    return ((import.meta.env.VITE_DEFAULT_TENANT_ID as string | undefined) ?? 'local').trim();
  },
};

let pendingChallenge: PendingChallenge | null = null;

function decodeTokenClaims(accessToken: string): CognitoTokenClaims {
  const payload = accessToken.split('.')[1];
  if (!payload) {
    throw new Error('Invalid Cognito access token.');
  }
  const normalized = payload.replace(/-/g, '+').replace(/_/g, '/');
  const padded = normalized.padEnd(Math.ceil(normalized.length / 4) * 4, '=');
  try {
    return JSON.parse(atob(padded)) as CognitoTokenClaims;
  } catch {
    throw new Error('Unable to decode Cognito access token claims.');
  }
}

function tokenClaim(claims: CognitoTokenClaims, name: string): string {
  const value = claims[name];
  return typeof value === 'string' && value.trim() ? value.trim() : '—';
}

function tokenDisplayName(claims: CognitoTokenClaims): string {
  return (
    tokenClaim(claims, 'preferred_username') !== '—'
      ? tokenClaim(claims, 'preferred_username')
      : tokenClaim(claims, 'email') !== '—'
        ? tokenClaim(claims, 'email')
        : tokenClaim(claims, 'username') !== '—'
          ? tokenClaim(claims, 'username')
          : tokenClaim(claims, 'sub')
  );
}

function assertConfig(): void {
  const hasGateway =
    Boolean(import.meta.env.VITE_GATEWAY_BASE_URL?.trim()) ||
    Boolean(import.meta.env.VITE_IAM_BASE_URL?.trim());
  if (!hasGateway) {
    throw new Error('Missing env: VITE_GATEWAY_BASE_URL. Copy .env.example to .env.local');
  }
}

const app = document.querySelector<HTMLDivElement>('#app')!;

function escapeHtml(value: string): string {
  return value.replace(/[&<>'"]/g, (character) => ({
    '&': '&amp;',
    '<': '&lt;',
    '>': '&gt;',
    '"': '&quot;',
    "'": '&#039;',
  })[character] ?? character);
}

function authTabs(active: AuthMode): string {
  return `
    <nav class="auth-tabs" aria-label="Authentication mode">
      <a class="auth-tab ${active === 'h2m' ? 'auth-tab-active' : ''}" href="/">H2M</a>
      <a class="auth-tab ${active === 'm2m' ? 'auth-tab-active' : ''}" href="/m2m">M2M</a>
    </nav>
  `;
}

function renderShell(content: string, active: AuthMode): void {
  app.innerHTML = `<main class="shell"><div class="brand"><span class="brand-mark">T</span><span>TISSERIA</span><span class="eyebrow">BACKOFFICE</span></div>${authTabs(active)}${content}</main>`;
}

async function parseIamFailure(
  response: Response,
  bodyOverride?: Record<string, unknown> | null,
): Promise<{ message: string; code?: string }> {
  const body = bodyOverride ?? ((await response.json().catch(() => null)) as Record<string, unknown> | null);
  if (
    body?.status === 'AUTHENTICATION_FAILED' &&
    body.error &&
    typeof body.error === 'object'
  ) {
    const err = body.error as { code?: string; message?: string };
    const code = err.code ? ` (${err.code})` : '';
    return {
      message: (err.message ?? 'Authentication failed') + code,
      code: err.code,
    };
  }
  if (body?.message && typeof body.message === 'string') {
    return { message: body.message };
  }
  return { message: `Request failed (${response.status}).` };
}

async function readIamError(response: Response): Promise<string> {
  return (await parseIamFailure(response)).message;
}

function storeHumanToken(accessToken: string): void {
  sessionStorage.setItem('access_token', accessToken);
  pendingChallenge = null;
  window.location.assign('/dashboard');
}

function storeM2mToken(accessToken: string): void {
  sessionStorage.setItem('m2m_access_token', accessToken);
  window.location.assign('/m2m/dashboard');
}

function applyLoginResponse(result: HumanLoginResponse, usernameHint?: string): void {
  if (result.status === 'AUTHENTICATED') {
    const token = result.accessToken?.trim();
    if (!token) throw new Error('No access token returned.');
    storeHumanToken(token);
    return;
  }
  if (result.status === 'CHALLENGE_REQUIRED' && result.challenge?.id) {
    pendingChallenge = { challenge: result.challenge, usernameHint };
    renderChallengeFlow();
    return;
  }
  throw new Error('Unexpected sign-in response from IAM.');
}

async function completeSecurityRecovery(
  username: string,
  currentPassword: string,
  newPassword: string,
): Promise<HumanLoginResponse | undefined> {
  const login = await submitLogin(username, currentPassword);
  if (login.status === 'CHALLENGE_REQUIRED' && login.challenge?.id) {
    if (login.challenge.type === 'PASSWORD_CHANGE_REQUIRED') {
      return respondToChallenge(login.challenge.id, { newPassword });
    }
    pendingChallenge = { challenge: login.challenge, usernameHint: username };
    sessionStorage.removeItem('expect_security_recovery');
    renderChallengeFlow();
    return undefined;
  }
  if (login.status === 'AUTHENTICATED') {
    throw new Error(
      'IAM did not require a new password. Report compromise again from a signed-in session, or use Forgot password if IAM was restarted.',
    );
  }
  throw new Error('Unexpected sign-in response from IAM.');
}

async function submitLogin(username: string, password: string): Promise<HumanLoginResponse> {
  const response = await fetch(authPath('/login'), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
    body: JSON.stringify({ username, password, productCode: config.productCode }),
  });
  if (!response.ok) {
    const body = (await response.json().catch(() => null)) as Record<string, unknown> | null;
    const failure = await parseIamFailure(response, body);
    if (failure.code === 'PASSWORD_RESET_REQUIRED') {
      throw new PasswordRecoveryRequiredError(username);
    }
    throw new Error(failure.message);
  }
  return (await response.json()) as HumanLoginResponse;
}

function openPasswordRecoveryForRequiredReset(email: string): void {
  passwordRecoveryPage({
    startOnConfirm: true,
    prefillEmail: email,
    loginRecoveryRequired: true,
  });
}

async function respondToChallenge(
  challengeId: string,
  fields: { newPassword?: string; code?: string; method?: string },
): Promise<HumanLoginResponse> {
  const response = await fetch(
    authPath(`/login/challenges/${encodeURIComponent(challengeId)}/respond`),
    {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
      body: JSON.stringify({ productCode: config.productCode, ...fields }),
    },
  );
  if (!response.ok) {
    throw new Error(await readIamError(response));
  }
  return (await response.json()) as HumanLoginResponse;
}

async function passwordForgot(username: string): Promise<void> {
  const response = await fetch(authPath('/password/forgot'), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
    body: JSON.stringify({ username, productCode: config.productCode }),
  });
  if (!response.ok) {
    throw new Error(await readIamError(response));
  }
}

async function passwordConfirm(username: string, code: string, newPassword: string): Promise<void> {
  const response = await fetch(authPath('/password/confirm'), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
    body: JSON.stringify({ username, code, newPassword, productCode: config.productCode }),
  });
  if (!response.ok) {
    throw new Error(await readIamError(response));
  }
}

async function totpEnroll(accessToken: string): Promise<{ secretCode: string }> {
  const response = await fetch(authPath('/mfa/totp/enroll'), {
    method: 'POST',
    headers: { Authorization: `Bearer ${accessToken}`, Accept: 'application/json' },
  });
  if (!response.ok) {
    throw new Error(await readIamError(response));
  }
  return (await response.json()) as { secretCode: string };
}

async function totpVerify(accessToken: string, code: string): Promise<void> {
  const response = await fetch(authPath('/mfa/totp/verify'), {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${accessToken}`,
      'Content-Type': 'application/json',
      Accept: 'application/json',
    },
    body: JSON.stringify({ code }),
  });
  if (!response.ok) {
    throw new Error(await readIamError(response));
  }
}

async function reportCompromise(accessToken: string): Promise<void> {
  const response = await fetch(authPath('/security/compromise'), {
    method: 'POST',
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  if (!response.ok) {
    throw new Error(await readIamError(response));
  }
}

function shortenJwt(jwt: string): string {
  const trimmed = jwt.trim();
  if (trimmed.length <= 48) {
    return trimmed;
  }
  return `${trimmed.slice(0, 24)}…${trimmed.slice(-16)}`;
}

function renderClaimsTable(claims: Record<string, string>): string {
  const rows = Object.entries(claims)
    .map(
      ([key, value]) =>
        `<tr><th scope="row">${escapeHtml(key)}</th><td><code>${escapeHtml(value)}</code></td></tr>`,
    )
    .join('');
  if (!rows) {
    return '<p class="muted">No claims.</p>';
  }
  return `<table class="claims-table"><tbody>${rows}</tbody></table>`;
}

async function fetchInternalJwtPreview(accessToken: string): Promise<InternalJwtPreview> {
  const response = await fetch(devPath('/internal-jwt/preview'), {
    headers: { Authorization: `Bearer ${accessToken}`, Accept: 'application/json' },
  });
  const body = (await response.json().catch(() => null)) as InternalJwtPreview | null;
  if (!response.ok) {
    const message = body?.error?.trim() || `Platform JWT preview failed (${response.status}).`;
    throw new Error(message);
  }
  if (body?.error) {
    throw new Error(body.error);
  }
  return body ?? { tokenUse: 'tisseria-internal', claims: {} };
}

async function fetchCatalogPermissionsHeadline(
  accessToken: string,
): Promise<CatalogPermissionsHeadline> {
  const response = await fetch(
    productPath('/v1/products/permissions'),
    { headers: { Authorization: `Bearer ${accessToken}`, Accept: 'application/json' } },
  );
  if (!response.ok) {
    throw new Error(`Catalog API ${response.status}`);
  }
  return (await response.json()) as CatalogPermissionsHeadline;
}

async function fetchMyEffectiveAccess(
  accessToken: string,
  tenantId: string,
): Promise<EffectiveAccessContext> {
  const response = await fetch(
    accessPath(`/context/me/${encodeURIComponent(tenantId)}`),
    {
      headers: { Authorization: `Bearer ${accessToken}`, Accept: 'application/json' },
    },
  );
  if (!response.ok) {
    throw new Error(await readIamError(response));
  }
  return (await response.json()) as EffectiveAccessContext;
}

function renderPermissionList(permissions: string[], emptyLabel: string): string {
  if (permissions.length === 0) {
    return `<p class="muted">${escapeHtml(emptyLabel)}</p>`;
  }
  return `<ul class="perm-list">${permissions
    .map((permission) => `<li><code class="perm-chip">${escapeHtml(permission)}</code></li>`)
    .join('')}</ul>`;
}

function formatValidUntil(iso: string): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) {
    return iso;
  }
  return new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' }).format(date);
}

async function fetchM2mToken(): Promise<M2mTokenResult> {
  const response = await fetch(authPath('/m2m/token'), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
    body: JSON.stringify({ productCode: config.productCode }),
  });
  if (!response.ok) {
    throw new Error(await readIamError(response));
  }
  return (await response.json()) as M2mTokenResult;
}

function challengeCopy(challenge: AuthChallenge): { title: string; lead: string } {
  const reason = challenge.reason?.trim();
  switch (challenge.type) {
    case 'PASSWORD_CHANGE_REQUIRED':
      if (reason === 'SECURITY_COMPROMISE') {
        return {
          title: 'Secure your account.',
          lead: 'Your account was marked as compromised. Choose a new password before continuing.',
        };
      }
      return {
        title: 'Set your password.',
        lead: 'Your account requires a new password before you can access the workspace.',
      };
    case 'TOTP_MFA_REQUIRED':
      return {
        title: 'Authenticator code.',
        lead: 'Enter the 6-digit code from your authenticator app.',
      };
    case 'MFA_SETUP_REQUIRED': {
      const secret = challenge.parameters?.secretCode?.trim();
      const lead = secret
        ? 'Add this secret to your authenticator app, then enter the verification code.'
        : 'Complete multi-factor setup with your verification code.';
      return { title: 'Set up authenticator.', lead };
    }
    case 'MFA_SELECTION_REQUIRED':
      return {
        title: 'Choose MFA method.',
        lead: 'Select how you want to verify your identity (TOTP is enabled for this product).',
      };
    default:
      return {
        title: 'Additional verification.',
        lead: `Challenge type: ${challenge.type}`,
      };
  }
}

function renderChallengeFlow(): void {
  if (!pendingChallenge) {
    humanLogin();
    return;
  }
  const { challenge } = pendingChallenge;
  const copy = challengeCopy(challenge);
  const secret = challenge.parameters?.secretCode?.trim();
  const isPassword = challenge.type === 'PASSWORD_CHANGE_REQUIRED';
  const isTotp = challenge.type === 'TOTP_MFA_REQUIRED' || challenge.type === 'MFA_SETUP_REQUIRED';
  const isSelection = challenge.type === 'MFA_SELECTION_REQUIRED';

  renderShell(
    `
    <section class="panel login-panel">
      <p class="eyebrow">H2M · ${escapeHtml(challenge.type)}</p>
      <h1>${escapeHtml(copy.title)}</h1>
      <p class="lead">${escapeHtml(copy.lead)}</p>
      ${secret ? `<div class="secret-box" role="group" aria-label="TOTP secret"><span class="eyebrow">Secret</span><code id="totp-secret">${escapeHtml(secret)}</code><button type="button" class="link-button" id="copy-secret">Copy</button></div>` : ''}
      <form id="challenge-form" class="login-form">
        ${
          isPassword
            ? `
        <label class="field"><span>New password</span><input id="challenge-password" type="password" autocomplete="new-password" required minlength="8" /></label>
        <label class="field"><span>Confirm password</span><input id="challenge-password-confirm" type="password" autocomplete="new-password" required minlength="8" /></label>
        `
            : ''
        }
        ${
          isTotp
            ? `<label class="field"><span>Verification code</span><input id="challenge-code" type="text" inputmode="numeric" autocomplete="one-time-code" required minlength="6" maxlength="8" /></label>`
            : ''
        }
        ${
          isSelection
            ? `<div class="action-row"><button type="submit" class="primary-button" data-method="SOFTWARE_TOKEN_MFA">Use authenticator app <span>→</span></button></div>`
            : `<button class="primary-button" type="submit">Continue <span>→</span></button>`
        }
        <p id="challenge-error" class="form-error" hidden></p>
      </form>
      <p class="fine-print">Challenge id · ${escapeHtml(challenge.id)}</p>
      <button type="button" class="link-button" id="challenge-cancel">← Back to sign in</button>
    </section>
  `,
    'h2m',
  );

  document.querySelector('#challenge-cancel')!.addEventListener('click', () => {
    pendingChallenge = null;
    humanLogin();
  });

  const copyBtn = document.querySelector('#copy-secret');
  copyBtn?.addEventListener('click', () => {
    const el = document.querySelector('#totp-secret');
    if (el?.textContent) {
      void navigator.clipboard.writeText(el.textContent);
    }
  });

  const form = document.querySelector<HTMLFormElement>('#challenge-form')!;
  const errorEl = document.querySelector<HTMLParagraphElement>('#challenge-error')!;
  const submit = form.querySelector<HTMLButtonElement>('button[type="submit"]');

  form.addEventListener('submit', (event) => {
    event.preventDefault();
    errorEl.hidden = true;
    if (submit) submit.disabled = true;

    let payload: { newPassword?: string; code?: string; method?: string };
    if (isPassword) {
      const newPassword = (document.querySelector('#challenge-password') as HTMLInputElement).value;
      const confirm = (document.querySelector('#challenge-password-confirm') as HTMLInputElement).value;
      if (newPassword !== confirm) {
        errorEl.textContent = 'Passwords do not match.';
        errorEl.hidden = false;
        if (submit) submit.disabled = false;
        return;
      }
      payload = { newPassword };
    } else if (isTotp) {
      payload = { code: (document.querySelector('#challenge-code') as HTMLInputElement).value.trim() };
    } else if (isSelection) {
      const target = event.submitter as HTMLButtonElement | null;
      payload = { method: target?.dataset.method ?? 'SOFTWARE_TOKEN_MFA' };
    } else {
      errorEl.textContent = 'This challenge type is not supported in the backoffice demo.';
      errorEl.hidden = false;
      if (submit) submit.disabled = false;
      return;
    }

    void respondToChallenge(challenge.id, payload)
      .then((result) => applyLoginResponse(result, pendingChallenge?.usernameHint))
      .catch((error: unknown) => {
        errorEl.textContent = error instanceof Error ? error.message : 'Challenge failed.';
        errorEl.hidden = false;
      })
      .finally(() => {
        if (submit) submit.disabled = false;
      });
  });
}

async function humanDashboard(): Promise<void> {
  const token = sessionStorage.getItem('access_token');
  if (!token) {
    window.location.assign('/');
    return;
  }
  renderShell(
  `
    <section class="panel">
      <p class="eyebrow">H2M · PRODUCT ACCESS</p>
      <h1>Welcome to your workspace.</h1>
      <div id="iam-card" class="card"><span class="spinner"></span> Checking IAM session…</div>
      <div id="access-card" class="card access-card" hidden>
        <div class="card-icon">◎</div>
        <div class="access-card-body">
          <p class="eyebrow">EFFECTIVE ACCESS · COGNITO TOKEN</p>
          <h2 id="access-title">Resolving tenant…</h2>
          <p id="access-meta" class="muted">Route <code>/access/**</code> — Bearer Cognito inchangé.</p>
          <div id="access-effective" class="access-section"></div>
          <div id="access-restricted" class="access-section" hidden></div>
        </div>
      </div>
      <div id="platform-jwt-card" class="card access-card" hidden>
        <div class="card-icon">⬡</div>
        <div class="access-card-body">
          <p class="eyebrow">PLATFORM JWT · MINT GATEWAY</p>
          <h2 id="platform-jwt-title">Tisseria internal access token</h2>
          <p id="platform-jwt-meta" class="muted">Route <code>/api/**</code> — la gateway remplace le Bearer par un JWT RSA Tisseria.</p>
          <code id="platform-jwt-short" class="secret-inline" hidden></code>
          <div id="platform-jwt-claims" class="access-section"><span class="spinner"></span></div>
          <button type="button" id="simulate-product-api" class="secondary-button">Call product API</button>
          <p id="platform-catalog-note" class="muted fine-print" hidden></p>
        </div>
      </div>
      <div id="security-actions" class="card actions-card" hidden>
        <div>
          <p class="eyebrow">Security</p>
          <h2>Account controls</h2>
          <p class="muted">Voluntary TOTP enrollment and self-service compromise simulation.</p>
        </div>
        <div class="action-row">
          <button type="button" id="enroll-totp" class="secondary-button">Enable TOTP</button>
          <button type="button" id="report-compromise" class="danger-button">Report compromise</button>
        </div>
        <div id="enroll-panel" class="enroll-panel" hidden>
          <p class="eyebrow">Enrollment</p>
          <code id="enroll-secret" class="secret-inline"></code>
          <form id="enroll-verify-form" class="login-form">
            <label class="field"><span>Verification code</span><input id="enroll-code" type="text" inputmode="numeric" required minlength="6" /></label>
            <p id="enroll-error" class="form-error" hidden></p>
            <button type="submit" class="primary-button">Confirm TOTP <span>→</span></button>
          </form>
        </div>
        <p id="security-msg" class="form-error" hidden></p>
      </div>
      <button id="logout" class="link-button">Sign out</button>
    </section>
  `,
    'h2m',
  );

  document.querySelector('#logout')!.addEventListener('click', () => {
    sessionStorage.removeItem('access_token');
    pendingChallenge = null;
    window.location.assign('/');
  });

  const card = document.querySelector<HTMLDivElement>('#iam-card')!;
  const actions = document.querySelector<HTMLDivElement>('#security-actions')!;
  try {
    const claims = decodeTokenClaims(token);
    const loginHint = tokenClaim(claims, 'email') !== '—'
      ? tokenClaim(claims, 'email')
      : tokenClaim(claims, 'username');
    if (loginHint !== '—') {
      sessionStorage.setItem('recovery_email_hint', loginHint);
    }
    card.innerHTML = `<div class="card-icon">✓</div><div><p class="eyebrow">COGNITO TOKEN · LOCAL CLAIMS</p><h2>${escapeHtml(tokenDisplayName(claims))}</h2><p class="muted">Subject · ${escapeHtml(tokenClaim(claims, 'sub'))} · Client · ${escapeHtml(tokenClaim(claims, 'client_id'))}</p></div><span class="status">TOKEN PRESENT</span>`;
    actions.hidden = false;

    const accessCard = document.querySelector<HTMLDivElement>('#access-card')!;
    const accessTitle = document.querySelector<HTMLHeadingElement>('#access-title')!;
    const accessMeta = document.querySelector<HTMLParagraphElement>('#access-meta')!;
    const accessEffective = document.querySelector<HTMLDivElement>('#access-effective')!;
    const accessRestricted = document.querySelector<HTMLDivElement>('#access-restricted')!;
    accessCard.hidden = false;
    accessTitle.textContent = `Tenant ${config.defaultTenantId}`;
    accessMeta.textContent = 'Loading effective permissions from IAM…';
    accessEffective.innerHTML = '<span class="spinner"></span>';
    try {
      const access = await fetchMyEffectiveAccess(token, config.defaultTenantId);
      const roles = access.roles.length > 0 ? access.roles.join(', ') : '(none)';
      accessTitle.textContent = `Tenant ${access.tenantId}`;
      accessMeta.textContent = `Membership ${access.membershipId} · roles ${roles} · valid until ${formatValidUntil(access.validUntil)}`;
      accessEffective.innerHTML = `
        <p class="eyebrow">Effective permissions</p>
        ${renderPermissionList(access.effectivePermissions, 'No effective permissions.')}
      `;
      if (access.restrictedPermissions.length > 0) {
        const rows = access.restrictedPermissions
          .map(
            (item) =>
              `<li><code class="perm-chip muted-chip">${escapeHtml(item.permission)}</code> <span class="muted">(${escapeHtml(item.reason)})</span></li>`,
          )
          .join('');
        accessRestricted.hidden = false;
        accessRestricted.innerHTML = `
          <p class="eyebrow">Restricted (diagnostic)</p>
          <ul class="perm-list">${rows}</ul>
        `;
      } else {
        accessRestricted.hidden = true;
        accessRestricted.innerHTML = '';
      }
    } catch (accessError) {
      const message = accessError instanceof Error ? accessError.message : 'Effective access unavailable.';
      accessTitle.textContent = 'Effective access unavailable';
      accessMeta.textContent = message;
      accessEffective.innerHTML = '';
      accessRestricted.hidden = true;
    }

    const platformCard = document.querySelector<HTMLDivElement>('#platform-jwt-card')!;
    const platformShort = document.querySelector<HTMLElement>('#platform-jwt-short')!;
    const platformClaims = document.querySelector<HTMLDivElement>('#platform-jwt-claims')!;
    const simulateProductApi = document.querySelector<HTMLButtonElement>('#simulate-product-api')!;
    const platformCatalogNote = document.querySelector<HTMLParagraphElement>('#platform-catalog-note')!;
    platformCard.hidden = false;
    simulateProductApi.addEventListener('click', () => {
      simulateProductApi.disabled = true;
      platformCatalogNote.hidden = false;
      platformCatalogNote.textContent = 'Calling /v1/products/permissions through the gateway…';
      void fetchCatalogPermissionsHeadline(token)
        .then((catalog) => {
          const count = catalog.permissions?.length ?? 0;
          platformCatalogNote.textContent =
            `API OK · ${catalog.productCode} · ${count} permission(s). The gateway sent a Tisseria JWT to the product backend.`;
        })
        .catch((error: unknown) => {
          platformCatalogNote.textContent =
            error instanceof Error ? error.message : 'Product API call failed.';
        })
        .finally(() => {
          simulateProductApi.disabled = false;
        });
    });
    try {
      const preview = await fetchInternalJwtPreview(token);
      const jwt = preview.accessToken?.trim() ?? '';
      if (jwt) {
        platformShort.hidden = false;
        platformShort.textContent = shortenJwt(jwt);
        platformShort.title = jwt;
      }
      platformClaims.innerHTML = `
        <p class="eyebrow">Claims (mint local)</p>
        ${renderClaimsTable(preview.claims)}
      `;
    } catch (platformError) {
      platformClaims.innerHTML = `<p class="form-error">${escapeHtml(platformError instanceof Error ? platformError.message : 'Preview unavailable.')}</p>`;
    }

    const securityMsg = document.querySelector<HTMLParagraphElement>('#security-msg')!;
    const enrollPanel = document.querySelector<HTMLDivElement>('#enroll-panel')!;
    const enrollSecret = document.querySelector<HTMLElement>('#enroll-secret')!;
    const enrollForm = document.querySelector<HTMLFormElement>('#enroll-verify-form')!;
    const enrollError = document.querySelector<HTMLParagraphElement>('#enroll-error')!;

    document.querySelector('#enroll-totp')!.addEventListener('click', () => {
      securityMsg.hidden = true;
      enrollError.hidden = true;
      void totpEnroll(token)
        .then((result) => {
          enrollSecret.textContent = result.secretCode;
          enrollPanel.hidden = false;
        })
        .catch((error: unknown) => {
          securityMsg.textContent = error instanceof Error ? error.message : 'Enrollment failed.';
          securityMsg.hidden = false;
        });
    });

    enrollForm.addEventListener('submit', (event) => {
      event.preventDefault();
      enrollError.hidden = true;
      const code = (document.querySelector('#enroll-code') as HTMLInputElement).value.trim();
      void totpVerify(token, code)
        .then(() => {
          enrollPanel.hidden = true;
          securityMsg.textContent = 'TOTP is now enabled for your account.';
          securityMsg.className = 'form-success';
          securityMsg.hidden = false;
        })
        .catch((error: unknown) => {
          enrollError.textContent = error instanceof Error ? error.message : 'Verification failed.';
          enrollError.hidden = false;
        });
    });

    document.querySelector('#report-compromise')!.addEventListener('click', () => {
      if (!window.confirm('Revoke all sessions and require a password change on next sign-in?')) {
        return;
      }
      void reportCompromise(token)
        .then(() => {
          sessionStorage.removeItem('access_token');
          sessionStorage.setItem('expect_security_recovery', '1');
          window.location.assign('/?reason=access_revoked');
        })
        .catch((error: unknown) => {
          securityMsg.textContent = error instanceof Error ? error.message : 'Compromise request failed.';
          securityMsg.className = 'form-error';
          securityMsg.hidden = false;
        });
    });
  } catch (error) {
    const message = error instanceof Error ? error.message : 'Try again later.';
    card.innerHTML = `<div class="card-icon error">!</div><div><p class="eyebrow">TISSERIA IAM</p><h2>Connection unavailable</h2><p class="muted">${escapeHtml(message)}</p></div>`;
  }
}

async function m2mDashboard(): Promise<void> {
  const token = sessionStorage.getItem('m2m_access_token');
  if (!token) {
    window.location.assign('/m2m');
    return;
  }
  renderShell(
    '<section class="panel"><p class="eyebrow">M2M · SERVICE ACCESS</p><h1>Machine context.</h1><div id="m2m-card" class="card"><span class="spinner"></span> Checking IAM machine context…</div><button id="m2m-logout" class="link-button">Clear token</button></section>',
    'm2m',
  );
  document.querySelector('#m2m-logout')!.addEventListener('click', () => {
    sessionStorage.removeItem('m2m_access_token');
    window.location.assign('/m2m');
  });
  const card = document.querySelector<HTMLDivElement>('#m2m-card')!;
  try {
    const response = await fetch(authPath('/m2m/context'), {
      headers: { Authorization: `Bearer ${token}` },
    });
    if (response.status === 401) throw new Error('Machine token expired or invalid.');
    if (!response.ok) throw new Error(`IAM returned ${response.status}.`);
    const machine = (await response.json()) as IamMachine;
    const scopes = machine.scopes.length > 0 ? machine.scopes.join(', ') : '(none)';
    card.innerHTML = `<div class="card-icon">⚙</div><div><p class="eyebrow">${escapeHtml(machine.productCode)} M2M</p><h2>${escapeHtml(machine.clientId)}</h2><p class="muted">Scopes · ${escapeHtml(scopes)}</p></div><span class="status">CONNECTED</span>`;
  } catch (error) {
    const message = error instanceof Error ? error.message : 'Try again later.';
    card.innerHTML = `<div class="card-icon error">!</div><div><p class="eyebrow">TISSERIA IAM</p><h2>Machine context unavailable</h2><p class="muted">${escapeHtml(message)}</p></div>`;
  }
}

function humanLogin(): void {
  const securityRecovery = new URLSearchParams(window.location.search).get('reason') === 'access_revoked'
    || sessionStorage.getItem('expect_security_recovery') === '1';

  renderShell(
    `
    <section class="panel login-panel">
      <p class="eyebrow">H2M · ${securityRecovery ? 'SECURITY RECOVERY' : 'SECURE WORKSPACE'}</p>
      <h1>${securityRecovery ? 'Secure your account.' : 'One place for your TISSERIA operations.'}</h1>
      <p class="lead">${
        securityRecovery
          ? 'Confirm your identity and set a <strong>new password</strong> in one step. Your revoked session cannot be reused until this is done.'
          : `Sign in with your email and password (product <strong>${escapeHtml(config.productCode)}</strong>).`
      }</p>
      <p id="login-banner" class="form-success recovery-banner" hidden></p>
      <form id="login-form" class="login-form">
        <label class="field"><span>Email</span><input id="username" type="email" autocomplete="username" required /></label>
        <label class="field"><span>${securityRecovery ? 'Current password' : 'Password'}</span><input id="password" type="password" autocomplete="current-password" required /></label>
        ${
          securityRecovery
            ? `
        <label class="field"><span>New password</span><input id="recovery-new-password" type="password" autocomplete="new-password" required minlength="8" /></label>
        <label class="field"><span>Confirm new password</span><input id="recovery-confirm-password" type="password" autocomplete="new-password" required minlength="8" /></label>
        `
            : ''
        }
        <p id="login-error" class="form-error" hidden></p>
        <button id="login-submit" class="primary-button" type="submit">${securityRecovery ? 'Update password and sign in' : 'Sign in'} <span>→</span></button>
      </form>
      <p class="fine-print"><a class="text-link" href="/forgot">Forgot password?</a>${
        securityRecovery ? ' · <button type="button" id="exit-recovery" class="link-button">Standard sign in</button>' : ''
      } · Credentials are verified through IAM.</p>
    </section>
  `,
    'h2m',
  );
  const form = document.querySelector<HTMLFormElement>('#login-form')!;
  const errorEl = document.querySelector<HTMLParagraphElement>('#login-error')!;
  const bannerEl = document.querySelector<HTMLParagraphElement>('#login-banner')!;
  const submit = document.querySelector<HTMLButtonElement>('#login-submit')!;
  const reason = new URLSearchParams(window.location.search).get('reason');
  if (reason === 'access_revoked') {
    sessionStorage.setItem('expect_security_recovery', '1');
    bannerEl.textContent =
      'Your previous session was revoked after a security signal. Enter your current password and choose a new one below.';
    bannerEl.hidden = false;
    window.history.replaceState({}, '', '/');
  }
  const emailInput = document.querySelector('#username') as HTMLInputElement;
  const emailHint = sessionStorage.getItem('recovery_email_hint')?.trim();
  if (securityRecovery && emailHint) {
    emailInput.value = emailHint;
  }
  document.querySelector('#exit-recovery')?.addEventListener('click', () => {
    sessionStorage.removeItem('expect_security_recovery');
    sessionStorage.removeItem('recovery_email_hint');
    humanLogin();
  });
  form.addEventListener('submit', (event) => {
    event.preventDefault();
    const username = emailInput.value.trim();
    const password = (document.querySelector('#password') as HTMLInputElement).value;
    errorEl.hidden = true;
    submit.disabled = true;
    const recoveryPromise = securityRecovery
      ? (() => {
          const newPassword = (document.querySelector('#recovery-new-password') as HTMLInputElement).value;
          const confirm = (document.querySelector('#recovery-confirm-password') as HTMLInputElement).value;
          if (newPassword !== confirm) {
            return Promise.reject(new Error('New passwords do not match.'));
          }
          if (newPassword === password) {
            return Promise.reject(new Error('New password must be different from your current password.'));
          }
          return completeSecurityRecovery(username, password, newPassword);
        })()
      : submitLogin(username, password);
    void recoveryPromise
      .then((result) => {
        if (result === undefined) {
          return;
        }
        if (securityRecovery) {
          sessionStorage.removeItem('expect_security_recovery');
          sessionStorage.removeItem('recovery_email_hint');
        }
        applyLoginResponse(result, username);
      })
      .catch((error: unknown) => {
        if (error instanceof PasswordRecoveryRequiredError) {
          openPasswordRecoveryForRequiredReset(error.username);
          return;
        }
        errorEl.textContent = error instanceof Error ? error.message : 'Sign-in failed.';
        errorEl.hidden = false;
      })
      .finally(() => {
        submit.disabled = false;
      });
  });
}

function bindPasswordConfirmForm(prefillEmail: string): void {
  const form = document.querySelector<HTMLFormElement>('#reset-form')!;
  const errorEl = document.querySelector<HTMLParagraphElement>('#reset-error')!;
  const successEl = document.querySelector<HTMLParagraphElement>('#reset-success')!;
  const usernameInput = document.querySelector('#reset-username') as HTMLInputElement;
  if (prefillEmail) {
    usernameInput.value = prefillEmail;
  }
  if (form.dataset.bound === 'true') {
    return;
  }
  form.dataset.bound = 'true';
  form.addEventListener('submit', (event) => {
    event.preventDefault();
    errorEl.hidden = true;
    successEl.hidden = true;
    const username = usernameInput.value.trim();
    const code = (document.querySelector('#reset-code') as HTMLInputElement).value.trim();
    const newPassword = (document.querySelector('#reset-password') as HTMLInputElement).value;
    const confirm = (document.querySelector('#reset-password-confirm') as HTMLInputElement).value;
    if (newPassword !== confirm) {
      errorEl.textContent = 'Passwords do not match.';
      errorEl.hidden = false;
      return;
    }
    const submit = form.querySelector<HTMLButtonElement>('button[type="submit"]');
    if (submit) submit.disabled = true;
    void passwordConfirm(username, code, newPassword)
      .then(() => {
        successEl.textContent = 'Password updated. You can sign in now.';
        successEl.hidden = false;
        form.querySelectorAll('input').forEach((input) => {
          input.disabled = true;
        });
      })
      .catch((error: unknown) => {
        errorEl.textContent = error instanceof Error ? error.message : 'Reset failed.';
        errorEl.hidden = false;
      })
      .finally(() => {
        if (submit) submit.disabled = false;
      });
  });
  const codeInput = document.querySelector('#reset-code') as HTMLInputElement | null;
  codeInput?.focus();
}

function showConfirmStep(email: string): void {
  const requestBlock = document.querySelector<HTMLDivElement>('#recovery-request');
  const confirmBlock = document.querySelector<HTMLDivElement>('#recovery-confirm');
  const successEl = document.querySelector<HTMLParagraphElement>('#forgot-success');
  if (requestBlock) requestBlock.hidden = true;
  if (confirmBlock) {
    confirmBlock.hidden = false;
    bindPasswordConfirmForm(email);
  }
  if (successEl) {
    successEl.textContent =
      'Request accepted. Enter the verification code below.';
    successEl.hidden = false;
  }
}

function passwordRecoveryPage(options: {
  startOnConfirm?: boolean;
  prefillEmail?: string;
  loginRecoveryRequired?: boolean;
}): void {
  const email = options.prefillEmail?.trim() ?? '';
  const onConfirm = options.startOnConfirm ?? false;
  const requiredByLogin = options.loginRecoveryRequired ?? false;

  renderShell(
    `
    <section class="panel login-panel">
      <p class="eyebrow">H2M · RECOVERY</p>
      <h1>${requiredByLogin ? 'Password recovery required.' : 'Reset your password.'}</h1>
      <p class="lead">${
        requiredByLogin
          ? 'Your account must be recovered before you can sign in. Use the verification code and set a new password.'
          : 'Step 1 — request a code. Step 2 — enter the code and set a new password.'
      }</p>
      <div id="recovery-request" class="recovery-block" ${onConfirm ? 'hidden' : ''}>
        <p class="eyebrow">Step 1</p>
        <form id="forgot-form" class="login-form">
          <label class="field"><span>Email</span><input id="forgot-username" type="email" autocomplete="username" required value="${escapeHtml(email)}" /></label>
          <p id="forgot-error" class="form-error" hidden></p>
          <button class="primary-button" type="submit">Send reset code <span>→</span></button>
        </form>
        <p class="fine-print"><button type="button" class="link-button" id="skip-to-code">I already have a code</button></p>
      </div>
      <p id="forgot-success" class="form-success recovery-banner" ${onConfirm ? '' : 'hidden'}></p>
      <div id="recovery-confirm" class="recovery-block" ${onConfirm ? '' : 'hidden'}>
        <p class="eyebrow">Step 2</p>
        <form id="reset-form" class="login-form">
          <label class="field"><span>Email</span><input id="reset-username" type="email" autocomplete="username" required value="${escapeHtml(email)}" /></label>
          <label class="field"><span>Verification code</span><input id="reset-code" type="text" inputmode="numeric" autocomplete="one-time-code" required placeholder="6-digit code" /></label>
          <label class="field"><span>New password</span><input id="reset-password" type="password" autocomplete="new-password" required minlength="8" /></label>
          <label class="field"><span>Confirm password</span><input id="reset-password-confirm" type="password" autocomplete="new-password" required minlength="8" /></label>
          <p id="reset-error" class="form-error" hidden></p>
          <p id="reset-success" class="form-success" hidden></p>
          <button class="primary-button" type="submit">Update password <span>→</span></button>
        </form>
        <p class="fine-print"><button type="button" class="link-button" id="resend-code">Resend verification code</button></p>
      </div>
      <p class="fine-print"><a class="text-link" href="/">← Back to sign in</a></p>
    </section>
  `,
    'h2m',
  );

  if (onConfirm) {
    bindPasswordConfirmForm(email);
    const successEl = document.querySelector<HTMLParagraphElement>('#forgot-success');
    if (successEl) {
      successEl.textContent = requiredByLogin
        ? 'Enter the verification code below, then your new password. Use Resend if you need a new code by email.'
        : 'Enter the verification code you received.';
      successEl.hidden = false;
    }
  }

  document.querySelector('#resend-code')?.addEventListener('click', () => {
    const username = (document.querySelector('#reset-username') as HTMLInputElement).value.trim();
    const banner = document.querySelector<HTMLParagraphElement>('#forgot-success');
    if (!username) {
      if (banner) {
        banner.textContent = 'Enter your email first.';
        banner.className = 'form-error recovery-banner';
        banner.hidden = false;
      }
      return;
    }
    void passwordForgot(username)
      .then(() => {
        if (banner) {
          banner.textContent = 'Verification code requested again.';
          banner.className = 'form-success recovery-banner';
          banner.hidden = false;
        }
      })
      .catch((error: unknown) => {
        if (banner) {
          banner.textContent = error instanceof Error ? error.message : 'Resend failed.';
          banner.className = 'form-error recovery-banner';
          banner.hidden = false;
        }
      });
  });

  const form = document.querySelector<HTMLFormElement>('#forgot-form');
  const errorEl = document.querySelector<HTMLParagraphElement>('#forgot-error');
  form?.addEventListener('submit', (event) => {
    event.preventDefault();
    if (!errorEl) return;
    errorEl.hidden = true;
    const username = (document.querySelector('#forgot-username') as HTMLInputElement).value.trim();
    if (!username) {
      errorEl.textContent = 'Email is required.';
      errorEl.hidden = false;
      return;
    }
    const submit = form.querySelector<HTMLButtonElement>('button[type="submit"]');
    if (submit) submit.disabled = true;
    void passwordForgot(username)
      .then(() => showConfirmStep(username))
      .catch((error: unknown) => {
        errorEl.textContent = error instanceof Error ? error.message : 'Request failed.';
        errorEl.hidden = false;
      })
      .finally(() => {
        if (submit) submit.disabled = false;
      });
  });

  document.querySelector('#skip-to-code')?.addEventListener('click', () => {
    const username = (document.querySelector('#forgot-username') as HTMLInputElement | null)?.value.trim() ?? '';
    showConfirmStep(username);
  });
}

function forgotPasswordPage(): void {
  passwordRecoveryPage({ startOnConfirm: false });
}

function resetPasswordPage(): void {
  const params = new URLSearchParams(window.location.search);
  passwordRecoveryPage({
    startOnConfirm: true,
    prefillEmail: params.get('email') ?? '',
  });
}

function m2mPanel(): void {
  renderShell(
    `
    <section class="panel login-panel">
      <p class="eyebrow">M2M · CLIENT CREDENTIALS</p>
      <h1>Machine access token.</h1>
      <p class="lead">Issue a Cognito client_credentials token for product <strong>${escapeHtml(config.productCode)}</strong> via IAM (no secret in the browser).</p>
      <p id="m2m-error" class="form-error" hidden></p>
      <button id="m2m-fetch" class="primary-button" type="button">Get machine token <span>→</span></button>
      <p class="fine-print">Demo slice — production services use tisseria-iam-lib.</p>
    </section>
  `,
    'm2m',
  );
  const errorEl = document.querySelector<HTMLParagraphElement>('#m2m-error')!;
  const button = document.querySelector<HTMLButtonElement>('#m2m-fetch')!;
  button.addEventListener('click', () => {
    errorEl.hidden = true;
    button.disabled = true;
    void fetchM2mToken()
      .then((result) => {
        const token = result.accessToken?.trim();
        if (!token) throw new Error('No access token returned.');
        storeM2mToken(token);
      })
      .catch((error: unknown) => {
        errorEl.textContent = error instanceof Error ? error.message : 'Token request failed.';
        errorEl.hidden = false;
      })
      .finally(() => {
        button.disabled = false;
      });
  });
}

async function boot(): Promise<void> {
  try {
    assertConfig();
    const path = window.location.pathname.replace(/\/$/, '') || '/';
    if (path === '/dashboard') {
      await humanDashboard();
    } else if (path === '/m2m/dashboard') {
      await m2mDashboard();
    } else if (path === '/m2m') {
      m2mPanel();
    } else if (path === '/forgot') {
      forgotPasswordPage();
    } else if (path === '/reset') {
      resetPasswordPage();
    } else if (pendingChallenge) {
      renderChallengeFlow();
    } else {
      humanLogin();
    }
  } catch (error) {
    renderShell(
      `<section class="panel"><p class="eyebrow">AUTHENTICATION ERROR</p><h1>We could not sign you in.</h1><p class="lead">${error instanceof Error ? error.message : 'Please try again.'}</p><a class="primary-button" href="/">Return</a></section>`,
      'h2m',
    );
  }
}

void boot();