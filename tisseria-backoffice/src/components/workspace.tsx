'use client';

import { useEffect, useState } from 'react';
import { Building2, ShieldCheck, Users } from 'lucide-react';
import { Badge, Button, Card, Input, Table, usePreferences } from '@/src/ui';
import {
  PasswordRecoveryRequiredError,
  assertConfig,
  decodeTokenClaims,
  fetchCatalogPermissionsHeadline,
  fetchInternalJwtPreview,
  fetchM2mContext,
  fetchM2mToken,
  fetchMyEffectiveAccess,
  formatValidUntil,
  iamConfig,
  passwordConfirm,
  passwordForgot,
  reportCompromise,
  respondToChallenge,
  sessionKeys,
  shortenJwt,
  submitLogin,
  tokenClaim,
  tokenDisplayName,
  totpEnroll,
  totpVerify,
  type AuthChallenge,
  type EffectiveAccessContext,
  type HumanLoginResponse,
  type IamMachine,
  type InternalJwtPreview,
} from '@/src/iam/client';

export type PendingChallenge = { challenge: AuthChallenge; usernameHint?: string };

function challengeCopy(challenge: AuthChallenge, t: (fr: string, en: string) => string) {
  const reason = challenge.reason?.trim();
  switch (challenge.type) {
    case 'PASSWORD_CHANGE_REQUIRED':
      if (reason === 'SECURITY_COMPROMISE') {
        return {
          title: t('Sécurisez le compte.', 'Secure your account.'),
          lead: t(
            'Le compte a été marqué comme compromis. Choisissez un nouveau mot de passe.',
            'Your account was marked as compromised. Choose a new password before continuing.',
          ),
        };
      }
      return {
        title: t('Définissez le mot de passe.', 'Set your password.'),
        lead: t(
          'Le compte exige un nouveau mot de passe avant l’accès.',
          'Your account requires a new password before you can access the workspace.',
        ),
      };
    case 'TOTP_MFA_REQUIRED':
      return {
        title: t('Code d’authentification.', 'Authenticator code.'),
        lead: t('Saisissez le code à 6 chiffres.', 'Enter the 6-digit code from your authenticator app.'),
      };
    case 'MFA_SETUP_REQUIRED': {
      const secret = challenge.parameters?.secretCode?.trim();
      return {
        title: t('Configurez l’authentificateur.', 'Set up authenticator.'),
        lead: secret
          ? t(
              'Ajoutez ce secret à l’application, puis saisissez le code.',
              'Add this secret to your authenticator app, then enter the verification code.',
            )
          : t('Terminez la configuration avec le code de vérification.', 'Complete multi-factor setup with your verification code.'),
      };
    }
    case 'MFA_SELECTION_REQUIRED':
      return {
        title: t('Choisissez la méthode MFA.', 'Choose MFA method.'),
        lead: t(
          'TOTP est la méthode activée pour ce produit.',
          'Select how you want to verify your identity (TOTP is enabled for this product).',
        ),
      };
    default:
      return {
        title: t('Vérification supplémentaire.', 'Additional verification.'),
        lead: challenge.type,
      };
  }
}

export function SignInScreen({
  recovery,
  emailHint,
  pending,
  onPending,
  onAuthenticated,
  onRecoveryRequired,
  onExitRecovery,
}: {
  recovery: boolean;
  emailHint: string;
  pending: PendingChallenge | null;
  onPending: (value: PendingChallenge | null) => void;
  onAuthenticated: (token: string, username: string) => void;
  onRecoveryRequired: (username: string) => void;
  onExitRecovery: () => void;
}) {
  const { t } = usePreferences();
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function apply(result: HumanLoginResponse, username?: string) {
    if (result.status === 'AUTHENTICATED') {
      const token = result.accessToken?.trim();
      if (!token) throw new Error('No access token returned.');
      onPending(null);
      onAuthenticated(token, username ?? '');
      return;
    }
    if (result.status === 'CHALLENGE_REQUIRED' && result.challenge?.id) {
      onPending({ challenge: result.challenge, usernameHint: username });
      return;
    }
    throw new Error('Unexpected sign-in response from IAM.');
  }

  if (pending) {
    const { challenge } = pending;
    const copy = challengeCopy(challenge, t);
    const secret = challenge.parameters?.secretCode?.trim();
    const isPassword = challenge.type === 'PASSWORD_CHANGE_REQUIRED';
    const isTotp = challenge.type === 'TOTP_MFA_REQUIRED' || challenge.type === 'MFA_SETUP_REQUIRED';
    const isSelection = challenge.type === 'MFA_SELECTION_REQUIRED';
    return (
      <Card className="stack" style={{ maxWidth: 520 }}>
        <div className="muted">H2M · {challenge.type}</div>
        <h2>{copy.title}</h2>
        <p className="muted">{copy.lead}</p>
        {secret ? (
          <div className="secret">
            <div className="muted">{t('Secret', 'Secret')}</div>
            <pre className="code">{secret}</pre>
            <button
              type="button"
              className="linkish"
              onClick={() => void navigator.clipboard.writeText(secret)}
            >
              {t('Copier', 'Copy')}
            </button>
          </div>
        ) : null}
        <form
          onSubmit={(event) => {
            event.preventDefault();
            const form = new FormData(event.currentTarget);
            setError('');
            setBusy(true);
            const run = async () => {
              if (isPassword) {
                const next = String(form.get('password') ?? '');
                const confirm = String(form.get('confirm') ?? '');
                if (next !== confirm) throw new Error(t('Les mots de passe diffèrent.', 'Passwords do not match.'));
                return respondToChallenge(challenge.id, { newPassword: next });
              }
              if (isTotp) return respondToChallenge(challenge.id, { code: String(form.get('code') ?? '').trim() });
              if (isSelection) return respondToChallenge(challenge.id, { method: 'SOFTWARE_TOKEN_MFA' });
              throw new Error(t('Type de défi non pris en charge.', 'This challenge type is not supported in the backoffice.'));
            };
            void run()
              .then((result) => apply(result, pending.usernameHint))
              .catch((cause: unknown) => setError(cause instanceof Error ? cause.message : 'Challenge failed.'))
              .finally(() => setBusy(false));
          }}
        >
          {isPassword ? (
            <>
              <label htmlFor="challenge-password">{t('Nouveau mot de passe', 'New password')}</label>
              <Input id="challenge-password" name="password" type="password" autoComplete="new-password" required minLength={8} />
              <label htmlFor="challenge-confirm">{t('Confirmation', 'Confirm password')}</label>
              <Input id="challenge-confirm" name="confirm" type="password" autoComplete="new-password" required minLength={8} />
            </>
          ) : null}
          {isTotp ? (
            <>
              <label htmlFor="challenge-code">{t('Code de vérification', 'Verification code')}</label>
              <Input id="challenge-code" name="code" inputMode="numeric" autoComplete="one-time-code" required minLength={6} maxLength={8} />
            </>
          ) : null}
          {error ? <p className="form-error" role="alert">{error}</p> : null}
          <div className="row" style={{ marginTop: 18 }}>
            <Button type="submit" disabled={busy}>
              {isSelection ? t('Utiliser l’authentificateur', 'Use authenticator app') : t('Continuer', 'Continue')}
            </Button>
            <Button type="button" variant="outline" onClick={() => onPending(null)}>
              {t('Retour', 'Back to sign in')}
            </Button>
          </div>
        </form>
        <p className="muted">Challenge id · {challenge.id}</p>
      </Card>
    );
  }

  return (
    <Card className="stack" style={{ maxWidth: 520 }}>
      <div className="muted">{recovery ? t('Compte', 'Account') : t('Console', 'Console')}</div>
      <h2>{recovery ? t('Sécurisez le compte.', 'Secure your account.') : t('Connexion', 'Sign in')}</h2>
      <p className="muted">
        {recovery
          ? t(
              'Confirmez votre identité, puis choisissez un nouveau mot de passe.',
              'Confirm your identity, then choose a new password.',
            )
          : t(
              'Connectez-vous pour administrer votre produit.',
              'Sign in to administer your product.',
            )}
      </p>
      <form
        onSubmit={(event) => {
          event.preventDefault();
          const form = new FormData(event.currentTarget);
          const username = String(form.get('username') ?? '').trim();
          const password = String(form.get('password') ?? '');
          setError('');
          setBusy(true);
          const run = async () => {
            if (!recovery) return submitLogin(username, password);
            const next = String(form.get('next') ?? '');
            const confirm = String(form.get('confirm') ?? '');
            if (next !== confirm) throw new Error(t('Les nouveaux mots de passe diffèrent.', 'New passwords do not match.'));
            if (next === password) {
              throw new Error(t('Le nouveau mot de passe doit être différent.', 'New password must be different from your current password.'));
            }
            const login = await submitLogin(username, password);
            if (login.status === 'CHALLENGE_REQUIRED' && login.challenge?.id) {
              if (login.challenge.type === 'PASSWORD_CHANGE_REQUIRED') {
                return respondToChallenge(login.challenge.id, { newPassword: next });
              }
              onPending({ challenge: login.challenge, usernameHint: username });
              sessionStorage.removeItem(sessionKeys.recovery);
              return undefined;
            }
            if (login.status === 'AUTHENTICATED') {
              throw new Error(
                'IAM did not require a new password. Report compromise again from a signed-in session, or use Forgot password if IAM was restarted.',
              );
            }
            throw new Error('Unexpected sign-in response from IAM.');
          };
          void run()
            .then((result) => {
              if (!result) return;
              if (recovery) {
                sessionStorage.removeItem(sessionKeys.recovery);
                sessionStorage.removeItem(sessionKeys.emailHint);
              }
              return apply(result, username);
            })
            .catch((cause: unknown) => {
              if (cause instanceof PasswordRecoveryRequiredError) {
                onRecoveryRequired(cause.username);
                return;
              }
              setError(cause instanceof Error ? cause.message : 'Sign-in failed.');
            })
            .finally(() => setBusy(false));
        }}
      >
        <label htmlFor="username">{t('E-mail', 'Email')}</label>
        <Input id="username" name="username" type="email" autoComplete="username" required defaultValue={recovery ? emailHint : ''} />
        <label htmlFor="password">{recovery ? t('Mot de passe actuel', 'Current password') : t('Mot de passe', 'Password')}</label>
        <Input id="password" name="password" type="password" autoComplete="current-password" required />
        {recovery ? (
          <>
            <label htmlFor="next">{t('Nouveau mot de passe', 'New password')}</label>
            <Input id="next" name="next" type="password" autoComplete="new-password" required minLength={8} />
            <label htmlFor="confirm-next">{t('Confirmation', 'Confirm new password')}</label>
            <Input id="confirm-next" name="confirm" type="password" autoComplete="new-password" required minLength={8} />
          </>
        ) : null}
        {error ? <p className="form-error" role="alert">{error}</p> : null}
        <div className="row" style={{ marginTop: 18 }}>
          <Button type="submit" disabled={busy}>{recovery ? t('Mettre à jour et entrer', 'Update password and sign in') : t('Entrer', 'Sign in')}</Button>
        </div>
      </form>
      <p className="muted" style={{ marginTop: 14 }}>
        {recovery ? (
          <button type="button" className="linkish" onClick={onExitRecovery}>
            {t('Connexion standard', 'Standard sign in')}
          </button>
        ) : (
          t('Saisissez l’e-mail et le mot de passe de votre compte.', 'Enter the email and password of your account.')
        )}
      </p>
    </Card>
  );
}

export function PasswordScreen({
  startOnConfirm,
  prefillEmail,
  requiredByLogin,
}: {
  startOnConfirm: boolean;
  prefillEmail: string;
  requiredByLogin: boolean;
}) {
  const { t } = usePreferences();
  const [confirming, setConfirming] = useState(startOnConfirm);
  const [email, setEmail] = useState(prefillEmail);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState(
    startOnConfirm
      ? requiredByLogin
        ? t('Saisissez le code reçu, puis le nouveau mot de passe.', 'Enter the verification code below, then your new password.')
        : t('Saisissez le code reçu.', 'Enter the verification code you received.')
      : '',
  );
  const [done, setDone] = useState(false);
  const [busy, setBusy] = useState(false);

  return (
    <Card className="stack" style={{ maxWidth: 520 }}>
      <div className="muted">{t('Compte', 'Account')}</div>
      <h2>{requiredByLogin ? t('Récupération requise.', 'Password recovery required.') : t('Réinitialiser le mot de passe.', 'Reset your password.')}</h2>
      <p className="muted">
        {requiredByLogin
          ? t('Le compte doit être récupéré avant la connexion.', 'Your account must be recovered before you can sign in.')
          : t('Étape 1, demander un code. Étape 2, choisir un mot de passe.', 'Step 1 — request a code. Step 2 — enter the code and set a new password.')}
      </p>
      {notice ? <p className="form-success">{notice}</p> : null}
      {confirming ? (
        <form
          onSubmit={(event) => {
            event.preventDefault();
            const form = new FormData(event.currentTarget);
            const username = String(form.get('username') ?? '').trim();
            const code = String(form.get('code') ?? '').trim();
            const next = String(form.get('password') ?? '');
            const confirm = String(form.get('confirm') ?? '');
            setError('');
            if (next !== confirm) {
              setError(t('Les mots de passe diffèrent.', 'Passwords do not match.'));
              return;
            }
            setBusy(true);
            void passwordConfirm(username, code, next)
              .then(() => {
                setDone(true);
                setNotice(t('Mot de passe mis à jour. Vous pouvez vous connecter.', 'Password updated. You can sign in now.'));
              })
              .catch((cause: unknown) => setError(cause instanceof Error ? cause.message : 'Reset failed.'))
              .finally(() => setBusy(false));
          }}
        >
          <div className="muted">{t('Étape 2', 'Step 2')}</div>
          <label htmlFor="reset-username">{t('E-mail', 'Email')}</label>
          <Input id="reset-username" name="username" type="email" required defaultValue={email} disabled={done} />
          <label htmlFor="reset-code">{t('Code de vérification', 'Verification code')}</label>
          <Input id="reset-code" name="code" inputMode="numeric" autoComplete="one-time-code" required disabled={done} />
          <label htmlFor="reset-password">{t('Nouveau mot de passe', 'New password')}</label>
          <Input id="reset-password" name="password" type="password" autoComplete="new-password" required minLength={8} disabled={done} />
          <label htmlFor="reset-confirm">{t('Confirmation', 'Confirm password')}</label>
          <Input id="reset-confirm" name="confirm" type="password" autoComplete="new-password" required minLength={8} disabled={done} />
          {error ? <p className="form-error" role="alert">{error}</p> : null}
          <div className="row" style={{ marginTop: 18 }}>
            <Button type="submit" disabled={busy || done}>{t('Mettre à jour', 'Update password')}</Button>
            <Button
              type="button"
              variant="outline"
              onClick={() => {
                const username = email.trim();
                if (!username) {
                  setError(t('Saisissez l’e-mail.', 'Enter your email first.'));
                  return;
                }
                void passwordForgot(username)
                  .then(() => setNotice(t('Code demandé à nouveau.', 'Verification code requested again.')))
                  .catch((cause: unknown) => setError(cause instanceof Error ? cause.message : 'Resend failed.'));
              }}
            >
              {t('Renvoyer le code', 'Resend verification code')}
            </Button>
          </div>
        </form>
      ) : (
        <form
          onSubmit={(event) => {
            event.preventDefault();
            const username = String(new FormData(event.currentTarget).get('username') ?? '').trim();
            setError('');
            if (!username) {
              setError(t('L’e-mail est requis.', 'Email is required.'));
              return;
            }
            setBusy(true);
            void passwordForgot(username)
              .then(() => {
                setEmail(username);
                setConfirming(true);
                setNotice(t('Demande acceptée. Saisissez le code.', 'Request accepted. Enter the verification code below.'));
              })
              .catch((cause: unknown) => setError(cause instanceof Error ? cause.message : 'Request failed.'))
              .finally(() => setBusy(false));
          }}
        >
          <div className="muted">{t('Étape 1', 'Step 1')}</div>
          <label htmlFor="forgot-username">{t('E-mail', 'Email')}</label>
          <Input id="forgot-username" name="username" type="email" required defaultValue={email} onChange={(event) => setEmail(event.target.value)} />
          {error ? <p className="form-error" role="alert">{error}</p> : null}
          <div className="row" style={{ marginTop: 18 }}>
            <Button type="submit" disabled={busy}>{t('Envoyer le code', 'Send reset code')}</Button>
            <Button type="button" variant="outline" onClick={() => setConfirming(true)}>
              {t('J’ai déjà un code', 'I already have a code')}
            </Button>
          </div>
        </form>
      )}
    </Card>
  );
}

export function SessionScreens({
  token,
  mode,
  onSignedOut,
  onCompromised,
}: {
  token: string;
  mode: 'overview' | 'access' | 'security';
  onSignedOut: () => void;
  onCompromised: () => void;
}) {
  const { t } = usePreferences();
  const [error, setError] = useState('');
  const [name, setName] = useState('');
  const [subject, setSubject] = useState('');
  const [clientId, setClientId] = useState('');
  const [access, setAccess] = useState<EffectiveAccessContext | null>(null);
  const [accessError, setAccessError] = useState('');
  const [preview, setPreview] = useState<InternalJwtPreview | null>(null);
  const [previewError, setPreviewError] = useState('');
  const [catalogNote, setCatalogNote] = useState('');
  const [secret, setSecret] = useState('');
  const [securityNote, setSecurityNote] = useState('');
  const [securityError, setSecurityError] = useState('');

  useEffect(() => {
    try {
      assertConfig();
      const claims = decodeTokenClaims(token);
      setName(tokenDisplayName(claims));
      setSubject(tokenClaim(claims, 'sub'));
      setClientId(tokenClaim(claims, 'client_id'));
      const hint = tokenClaim(claims, 'email') !== '—' ? tokenClaim(claims, 'email') : tokenClaim(claims, 'username');
      if (hint !== '—') sessionStorage.setItem(sessionKeys.emailHint, hint);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Try again later.');
    }
    const tenant = iamConfig().defaultTenantId;
    void fetchMyEffectiveAccess(token, tenant)
      .then(setAccess)
      .catch((cause: unknown) => setAccessError(cause instanceof Error ? cause.message : 'Effective access unavailable.'));
    void fetchInternalJwtPreview(token)
      .then(setPreview)
      .catch((cause: unknown) => setPreviewError(cause instanceof Error ? cause.message : 'Preview unavailable.'));
  }, [token]);

  if (error) {
    return (
      <Card>
        <h2>{t('Connexion indisponible', 'Connection unavailable')}</h2>
        <p className="form-error">{error}</p>
      </Card>
    );
  }

  const permissions = access?.effectivePermissions ?? [];
  const restricted = access?.restrictedPermissions ?? [];

  return (
    <>
      {mode === 'overview' ? (
        <>
          <div className="metrics">
            {[
              [t('Permissions', 'Permissions'), permissions.length, ShieldCheck],
              [t('Rôles', 'Roles'), access?.roles.length ?? 0, Users],
              [t('Restreintes', 'Restricted'), restricted.length, Building2],
            ].map(([label, value, icon]) => {
              const Icon = icon as typeof ShieldCheck;
              return (
                <Card className="metric" key={String(label)}>
                  <div className="row">
                    <span className="muted grow">{String(label)}</span>
                    <Icon size={18} className="accent" />
                  </div>
                  <b>{String(value)}</b>
                  <span className="muted">{access ? access.tenantId : iamConfig().defaultTenantId}</span>
                </Card>
              );
            })}
          </div>
          <div className="split">
            <Card>
              <div className="muted">COGNITO TOKEN · LOCAL CLAIMS</div>
              <h3>{name || '…'}</h3>
              <p className="muted">Subject · {subject || '—'} · Client · {clientId || '—'}</p>
              <Badge>{t('Jeton présent', 'Token present')}</Badge>
            </Card>
            <Card>
              <h3>{t('Accès effectif', 'Effective access')}</h3>
              {accessError ? <p className="form-error">{accessError}</p> : null}
              {access ? (
                <p className="muted">
                  {t('Adhésion', 'Membership')} {access.membershipId} · {access.roles.join(', ') || t('(aucun)', '(none)')} ·{' '}
                  {formatValidUntil(access.validUntil)}
                </p>
              ) : accessError ? null : (
                <p className="muted">{t('Chargement…', 'Loading…')}</p>
              )}
            </Card>
          </div>
        </>
      ) : null}

      {mode === 'access' || mode === 'overview' ? (
        <Card style={{ marginTop: 12 }}>
          <h3>{t('Permissions effectives', 'Effective permissions')}</h3>
          <p className="muted">GET /access/context/me/{iamConfig().defaultTenantId}</p>
          {accessError ? <p className="form-error">{accessError}</p> : null}
          <Table>
            <thead>
              <tr>
                <th>{t('Permission', 'Permission')}</th>
                <th>{t('Statut', 'Status')}</th>
              </tr>
            </thead>
            <tbody>
              {permissions.length === 0 ? (
                <tr>
                  <td colSpan={2}>{access ? t('Aucune permission effective.', 'No effective permissions.') : t('Chargement…', 'Loading…')}</td>
                </tr>
              ) : (
                permissions.map((permission) => (
                  <tr key={permission}>
                    <td><strong>{permission}</strong></td>
                    <td><Badge>{t('Effective', 'Effective')}</Badge></td>
                  </tr>
                ))
              )}
              {restricted.map((item) => (
                <tr key={item.permission}>
                  <td><strong>{item.permission}</strong></td>
                  <td><Badge development>{item.reason}</Badge></td>
                </tr>
              ))}
            </tbody>
          </Table>
          <div style={{ marginTop: 16 }}>
            <h3>{t('JWT interne', 'Platform JWT')}</h3>
            <p className="muted">{t('La passerelle remplace le Bearer sur /api/**.', 'The gateway replaces the bearer on /api/**.')}</p>
            {previewError ? <p className="form-error">{previewError}</p> : null}
            {preview?.accessToken ? <pre className="code">{shortenJwt(preview.accessToken)}</pre> : null}
            {preview ? (
              <Table>
                <thead>
                  <tr>
                    <th>Claim</th>
                    <th>{t('Valeur', 'Value')}</th>
                  </tr>
                </thead>
                <tbody>
                  {Object.entries(preview.claims).map(([key, value]) => (
                    <tr key={key}>
                      <td><strong>{key}</strong></td>
                      <td>{value}</td>
                    </tr>
                  ))}
                </tbody>
              </Table>
            ) : null}
            <div className="row" style={{ marginTop: 12 }}>
              <Button
                variant="outline"
                onClick={() => {
                  setCatalogNote(t('Appel de /v1/products/permissions…', 'Calling /v1/products/permissions through the gateway…'));
                  void fetchCatalogPermissionsHeadline(token)
                    .then((catalog) => {
                      const count = catalog.permissions?.length ?? 0;
                      setCatalogNote(`API OK · ${catalog.productCode} · ${count} permission(s).`);
                    })
                    .catch((cause: unknown) => setCatalogNote(cause instanceof Error ? cause.message : 'Product API call failed.'));
                }}
              >
                {t('Appeler l’API produit', 'Call product API')}
              </Button>
            </div>
            {catalogNote ? <p className="muted">{catalogNote}</p> : null}
          </div>
        </Card>
      ) : null}

      {mode === 'security' ? (
        <Card className="stack" style={{ maxWidth: 640 }}>
          <div className="muted">{t('Sécurité', 'Security')}</div>
          <h2>{t('Contrôles du compte', 'Account controls')}</h2>
          <p className="muted">{t('Enrôlement TOTP volontaire et signalement de compromission.', 'Voluntary TOTP enrollment and self-service compromise simulation.')}</p>
          <div className="row">
            <Button
              variant="outline"
              onClick={() => {
                setSecurityError('');
                void totpEnroll(token)
                  .then((result) => setSecret(result.secretCode))
                  .catch((cause: unknown) => setSecurityError(cause instanceof Error ? cause.message : 'Enrollment failed.'));
              }}
            >
              {t('Activer TOTP', 'Enable TOTP')}
            </Button>
            <Button
              variant="outline"
              onClick={() => {
                if (!window.confirm(t('Révoquer les sessions et exiger un nouveau mot de passe ?', 'Revoke all sessions and require a password change on next sign-in?'))) return;
                void reportCompromise(token)
                  .then(onCompromised)
                  .catch((cause: unknown) => setSecurityError(cause instanceof Error ? cause.message : 'Compromise request failed.'));
              }}
            >
              {t('Signaler une compromission', 'Report compromise')}
            </Button>
            <Button variant="ghost" onClick={onSignedOut}>{t('Sortir', 'Sign out')}</Button>
          </div>
          {secret ? (
            <form
              onSubmit={(event) => {
                event.preventDefault();
                const code = String(new FormData(event.currentTarget).get('code') ?? '').trim();
                setSecurityError('');
                void totpVerify(token, code)
                  .then(() => {
                    setSecret('');
                    setSecurityNote(t('TOTP activé.', 'TOTP is now enabled for your account.'));
                  })
                  .catch((cause: unknown) => setSecurityError(cause instanceof Error ? cause.message : 'Verification failed.'));
              }}
            >
              <pre className="code">{secret}</pre>
              <label htmlFor="enroll-code">{t('Code de vérification', 'Verification code')}</label>
              <Input id="enroll-code" name="code" inputMode="numeric" required minLength={6} />
              <div style={{ marginTop: 12 }}>
                <Button type="submit">{t('Confirmer TOTP', 'Confirm TOTP')}</Button>
              </div>
            </form>
          ) : null}
          {securityNote ? <p className="form-success">{securityNote}</p> : null}
          {securityError ? <p className="form-error" role="alert">{securityError}</p> : null}
        </Card>
      ) : null}

      {mode === 'overview' ? (
        <div className="row" style={{ marginTop: 12 }}>
          <Button variant="outline" onClick={onSignedOut}>{t('Sortir', 'Sign out')}</Button>
        </div>
      ) : null}
    </>
  );
}

export function MachineScreen() {
  const { t } = usePreferences();
  const [token, setToken] = useState<string | null>(null);
  const [machine, setMachine] = useState<IamMachine | null>(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const product = iamConfig().productCode;

  useEffect(() => {
    const stored = sessionStorage.getItem(sessionKeys.machine);
    if (!stored) return;
    setToken(stored);
    void fetchM2mContext(stored)
      .then(setMachine)
      .catch((cause: unknown) => setError(cause instanceof Error ? cause.message : 'Try again later.'));
  }, []);

  return (
    <Card className="stack" style={{ maxWidth: 640 }}>
      <div className="muted">M2M · {machine ? 'SERVICE ACCESS' : 'CLIENT CREDENTIALS'}</div>
      <h2>{machine ? t('Contexte machine', 'Machine context.') : t('Jeton machine', 'Machine access token.')}</h2>
      <p className="muted">
        {t(
          `Émet un jeton client_credentials pour ${product}. Le secret ne passe pas par le navigateur.`,
          `Issue a Cognito client_credentials token for product ${product} via IAM (no secret in the browser).`,
        )}
      </p>
      {machine ? (
        <div className="item">
          <div className="grow">
            <strong>{machine.clientId}</strong>
            <div className="muted">{machine.productCode} · {machine.scopes.join(', ') || t('(aucun)', '(none)')}</div>
          </div>
          <Badge>{t('Connecté', 'Connected')}</Badge>
        </div>
      ) : null}
      {error ? <p className="form-error" role="alert">{error}</p> : null}
      <div className="row">
        <Button
          disabled={busy}
          onClick={() => {
            setError('');
            setBusy(true);
            void fetchM2mToken()
              .then((result) => {
                const next = result.accessToken?.trim();
                if (!next) throw new Error('No access token returned.');
                sessionStorage.setItem(sessionKeys.machine, next);
                setToken(next);
                return fetchM2mContext(next);
              })
              .then(setMachine)
              .catch((cause: unknown) => setError(cause instanceof Error ? cause.message : 'Token request failed.'))
              .finally(() => setBusy(false));
          }}
        >
          {t('Obtenir le jeton', 'Get machine token')}
        </Button>
        {token ? (
          <Button
            variant="outline"
            onClick={() => {
              sessionStorage.removeItem(sessionKeys.machine);
              setToken(null);
              setMachine(null);
            }}
          >
            {t('Effacer le jeton', 'Clear token')}
          </Button>
        ) : null}
      </div>
      <p className="muted">{t('Les services de production utilisent tisseria-iam-lib.', 'Production services use tisseria-iam-lib.')}</p>
    </Card>
  );
}

export function SettingsScreen() {
  const { t, dark, en, toggleTheme, toggleLanguage } = usePreferences();
  const config = iamConfig();
  return (
    <Card>
      <h3>{t('Préférences', 'Preferences')}</h3>
      <div className="item">
        <strong className="grow">{t('Apparence', 'Appearance')}</strong>
        <Button variant="outline" onClick={toggleTheme}>{dark ? 'Black & Olive' : 'Sand & Terracotta'}</Button>
      </div>
      <div className="item">
        <strong className="grow">{t('Langue', 'Language')}</strong>
        <Button variant="outline" onClick={toggleLanguage}>{en ? 'EN' : 'FR'}</Button>
      </div>
      <div className="item">
        <strong className="grow">{t('Passerelle', 'Gateway')}</strong>
        <span className="muted">{config.gatewayBaseUrl || '—'}</span>
      </div>
      <div className="item">
        <strong className="grow">{t('Produit', 'Product')}</strong>
        <span className="muted">{config.productCode}</span>
      </div>
      <div className="item">
        <strong className="grow">{t('Tenant', 'Tenant')}</strong>
        <span className="muted">{config.defaultTenantId}</span>
      </div>
    </Card>
  );
}

export function SignedOut({ onSignIn }: { onSignIn: () => void }) {
  const { t } = usePreferences();
  return (
    <Card>
      <h3>{t('Session absente', 'No session')}</h3>
      <p className="muted">{t('Connectez-vous pour lire le contexte d’accès.', 'Sign in to read the access context.')}</p>
      <div style={{ marginTop: 12 }}>
        <Button onClick={onSignIn}>{t('Connexion', 'Sign in')}</Button>
      </div>
    </Card>
  );
}
