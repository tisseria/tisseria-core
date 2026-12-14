'use client';

import { useState } from 'react';
import { Button, Callout, Card, CopyButton, FormActions, FormField, Input, usePreferences } from '@/src/ui';
import { confirmPasswordError, emailFieldError, passwordFieldError, verificationCodeError } from '@/src/console/format';
import {
  ConsoleAccessDeniedError,
  InvalidCredentialsError,
  PasswordRecoveryRequiredError,
  displayIamError,
  fetchMyEffectiveAccess,
  forgetStoredContext,
  iamConfig,
  logout,
  passwordConfirm,
  passwordForgot,
  respondToChallenge,
  sessionKeys,
  submitLogin,
  type AuthChallenge,
  type HumanLoginResponse,
} from '@/src/iam/client';

export type PendingChallenge = { challenge: AuthChallenge; usernameHint?: string };
type T = (fr: string, en: string) => string;

type ChallengeKind = 'password' | 'code' | 'selection' | 'unsupported';
type ChallengeCopy = { title: string; lead: string };

function challengeKind(type: string): ChallengeKind {
  switch (type) {
    case 'PASSWORD_CHANGE_REQUIRED':
      return 'password';
    case 'EMAIL_OTP_REQUIRED':
    case 'TOTP_MFA_REQUIRED':
    case 'MFA_SETUP_REQUIRED':
    case 'SMS_OTP_REQUIRED':
    case 'SMS_MFA_REQUIRED':
      return 'code';
    case 'MFA_SELECTION_REQUIRED':
      return 'selection';
    default:
      return 'unsupported';
  }
}

function maskedDestination(challenge: AuthChallenge) {
  return challenge.parameters?.destination?.trim() || '';
}

function challengeCopy(challenge: AuthChallenge, t: T): ChallengeCopy {
  const destination = maskedDestination(challenge);
  switch (challenge.type) {
    case 'PASSWORD_CHANGE_REQUIRED':
      return challenge.reason?.trim() === 'SECURITY_COMPROMISE'
        ? {
            title: t('Sécurisez votre compte', 'Secure your account'),
            lead: t('Le compte a été signalé comme compromis. Choisissez un nouveau mot de passe.', 'Your account was reported as compromised. Choose a new password.'),
          }
        : {
            title: t('Définissez votre mot de passe', 'Set your password'),
            lead: t('Un nouveau mot de passe est requis avant d’accéder à la console.', 'A new password is required before you can use the console.'),
          };
    case 'EMAIL_OTP_REQUIRED':
      return {
        title: t('Vérifiez votre e-mail', 'Check your email'),
        lead: destination
          ? t(`Saisissez le code envoyé à ${destination}.`, `Enter the code sent to ${destination}.`)
          : t('Saisissez le code reçu par e-mail.', 'Enter the code you received by email.'),
      };
    case 'SMS_OTP_REQUIRED':
    case 'SMS_MFA_REQUIRED':
      return {
        title: t('Vérifiez votre téléphone', 'Check your phone'),
        lead: destination
          ? t(`Saisissez le code envoyé au ${destination}.`, `Enter the code sent to ${destination}.`)
          : t('Saisissez le code reçu par SMS.', 'Enter the code you received by SMS.'),
      };
    case 'TOTP_MFA_REQUIRED':
      return { title: t('Code d’authentification', 'Authentication code'), lead: t('Saisissez le code à 6 chiffres de votre application.', 'Enter the 6-digit code from your authenticator app.') };
    case 'MFA_SETUP_REQUIRED':
      return {
        title: t('Configurez l’authentificateur', 'Set up your authenticator'),
        lead: t('Ajoutez la clé ci-dessous à votre application, puis saisissez le code généré.', 'Add the key below to your authenticator app, then enter the generated code.'),
      };
    case 'MFA_SELECTION_REQUIRED':
      return { title: t('Méthode de vérification', 'Verification method'), lead: t('L’application d’authentification (TOTP) est la méthode disponible.', 'The authenticator app (TOTP) is the available method.') };
    default:
      return { title: t('Vérification supplémentaire', 'Additional verification'), lead: t('Cette étape n’est pas proposée dans la console.', 'This step is not offered in the console.') };
  }
}

function message(cause: unknown, t: T, fallback: string) {
  return displayIamError(cause, t, fallback);
}

export function invalidCredentialsMessage(t: T) {
  return t('Identifiants incorrects.', 'Incorrect email or password.');
}

function signInFailure(cause: unknown, t: T) {
  return displayIamError(cause, t, t('Connexion impossible.', 'Sign-in failed.'));
}

async function admitConsoleSession(token: string) {
  forgetStoredContext();
  try {
    await fetchMyEffectiveAccess(token, iamConfig().defaultTenantId, iamConfig().productCode);
  } catch (cause) {
    await logout(token).catch(() => undefined);
    if (cause instanceof ConsoleAccessDeniedError) throw new InvalidCredentialsError();
    throw cause;
  }
}

export function SignInScreen({
  notice = '',
  pending,
  onPending,
  onAuthenticated,
  onForgot,
  onRecoveryRequired,
}: {
  notice?: string;
  pending: PendingChallenge | null;
  onPending: (value: PendingChallenge | null) => void;
  onAuthenticated: (token: string) => void;
  onForgot?: () => void;
  onRecoveryRequired: (username: string) => void;
}) {
  const { t } = usePreferences();
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [emailError, setEmailError] = useState('');
  const [passwordError, setPasswordError] = useState('');
  const [challengeErrors, setChallengeErrors] = useState({ password: '', confirm: '', code: '' });

  async function apply(result: HumanLoginResponse, username?: string) {
    if (result.status === 'AUTHENTICATED') {
      const token = result.accessToken?.trim();
      if (!token) throw new Error(t('Réponse de connexion incomplète.', 'Incomplete sign-in response.'));
      await admitConsoleSession(token);
      onPending(null);
      onAuthenticated(token);
      return;
    }
    if (result.status === 'CHALLENGE_REQUIRED' && result.challenge?.id) {
      setError('');
      onPending({ challenge: result.challenge, usernameHint: username });
      return;
    }
    throw new Error(t('Réponse de connexion inattendue.', 'Unexpected sign-in response.'));
  }

  if (pending) {
    const { challenge } = pending;
    const copy = challengeCopy(challenge, t);
    const kind = challengeKind(challenge.type);
    const secret = challenge.parameters?.secretCode?.trim();
    return (
      <Card className="stack-md gate-card">
        <div>
          <h2>{copy.title}</h2>
          <p className="muted">{copy.lead}</p>
        </div>
        {secret && kind === 'code' && (
          <div className="secret">
            <span className="form-label">{t('Clé de configuration', 'Setup key')}</span>
            <div className="row">
              <code className="grow">{secret}</code>
              <CopyButton value={secret} label={t('Copier la clé', 'Copy key')} />
            </div>
          </div>
        )}
        {kind === 'unsupported' ? (
          <>
            {error && <Callout tone="danger">{error}</Callout>}
            <FormActions>
              <Button variant="outline" onClick={() => onPending(null)}>
                {t('Retour', 'Back')}
              </Button>
            </FormActions>
          </>
        ) : (
          <form
            className="stack-md"
            onSubmit={(event) => {
              event.preventDefault();
              const form = new FormData(event.currentTarget);
              setError('');
              if (kind === 'password') {
                const next = String(form.get('password') ?? '');
                const confirm = String(form.get('confirm') ?? '');
                const nextPassword = passwordFieldError(next, t);
                const nextConfirm = confirmPasswordError(next, confirm, t);
                setChallengeErrors({ password: nextPassword, confirm: nextConfirm, code: '' });
                if (nextPassword || nextConfirm) return;
              }
              if (kind === 'code') {
                const code = String(form.get('code') ?? '');
                const nextCode = verificationCodeError(code, t);
                setChallengeErrors({ password: '', confirm: '', code: nextCode });
                if (nextCode) return;
              }
              setBusy(true);
              const run = async () => {
                if (kind === 'password') {
                  return respondToChallenge(challenge.id, { newPassword: String(form.get('password') ?? '') });
                }
                if (kind === 'code') return respondToChallenge(challenge.id, { code: String(form.get('code') ?? '').trim() });
                return respondToChallenge(challenge.id, { method: 'SOFTWARE_TOKEN_MFA' });
              };
              void run()
                .then((result) => apply(result, pending.usernameHint))
                .catch((cause: unknown) => setError(message(cause, t, t('Vérification refusée.', 'Verification failed.'))))
                .finally(() => setBusy(false));
            }}
          >
            {kind === 'password' && (
              <>
                <FormField
                  label={t('Nouveau mot de passe', 'New password')}
                  htmlFor="challenge-password"
                  help={t('8 caractères minimum, avec une majuscule, une minuscule, un chiffre et un symbole.', 'At least 8 characters, with an uppercase letter, a lowercase letter, a number and a symbol.')}
                  error={challengeErrors.password || undefined}
                >
                  <Input id="challenge-password" name="password" type="password" autoComplete="new-password" required minLength={8} aria-invalid={challengeErrors.password ? true : undefined} aria-describedby="challenge-password-help" />
                </FormField>
                <FormField label={t('Confirmation', 'Confirm password')} htmlFor="challenge-confirm" error={challengeErrors.confirm || undefined}>
                  <Input id="challenge-confirm" name="confirm" type="password" autoComplete="new-password" required minLength={8} aria-invalid={challengeErrors.confirm ? true : undefined} />
                </FormField>
              </>
            )}
            {kind === 'code' && (
              <FormField label={t('Code de vérification', 'Verification code')} htmlFor="challenge-code" error={challengeErrors.code || undefined}>
                <Input
                  id="challenge-code"
                  name="code"
                  className="otp"
                  inputMode="numeric"
                  autoComplete="one-time-code"
                  required
                  minLength={6}
                  maxLength={8}
                  autoFocus
                  aria-invalid={challengeErrors.code ? true : undefined}
                />
              </FormField>
            )}
            {error && <Callout tone="danger">{error}</Callout>}
            <FormActions>
              <Button type="submit" disabled={busy}>
                {kind === 'selection' ? t('Utiliser l’authentificateur', 'Use authenticator app') : t('Continuer', 'Continue')}
              </Button>
              <Button
                variant="outline"
                onClick={() => {
                  setError('');
                  onPending(null);
                }}
              >
                {t('Retour', 'Back')}
              </Button>
            </FormActions>
          </form>
        )}
      </Card>
    );
  }

  return (
    <Card className="stack-md gate-card">
      <div>
        <h2>{t('Connexion', 'Sign in')}</h2>
        <p className="muted">
          {t(`Connexion à ${iamConfig().productCode}.`, `Sign in to ${iamConfig().productCode}.`)}
        </p>
      </div>
      <form
        className="stack-md"
        onSubmit={(event) => {
          event.preventDefault();
          const form = new FormData(event.currentTarget);
          const username = String(form.get('username') ?? '').trim();
          const password = String(form.get('password') ?? '');
          const nextEmail = emailFieldError(username, t);
          const nextPassword = password ? '' : t('Indiquez le mot de passe.', 'Enter the password.');
          setEmailError(nextEmail);
          setPasswordError(nextPassword);
          setError('');
          if (nextEmail || nextPassword) return;
          setBusy(true);
          void submitLogin(username, password)
            .then((result) => apply(result, username))
            .catch((cause: unknown) => {
              if (cause instanceof PasswordRecoveryRequiredError) {
                onRecoveryRequired(cause.username);
                return;
              }
              setError(signInFailure(cause, t));
            })
            .finally(() => setBusy(false));
        }}
      >
        <FormField label={t('E-mail', 'Email')} htmlFor="username" error={emailError || undefined}>
          <Input id="username" name="username" type="email" autoComplete="username" required autoFocus aria-invalid={emailError ? true : undefined} />
        </FormField>
        <FormField label={t('Mot de passe', 'Password')} htmlFor="password" error={passwordError || undefined}>
          <Input id="password" name="password" type="password" autoComplete="current-password" required aria-invalid={passwordError ? true : undefined} />
        </FormField>
        {(error || notice) && <Callout tone="danger">{error || notice}</Callout>}
        <FormActions className="gate-actions">
          <Button type="submit" disabled={busy}>
            {t('Se connecter', 'Sign in')}
          </Button>
          {onForgot && (
            <button className="link-action" type="button" onClick={onForgot}>
              {t('Mot de passe oublié ?', 'Forgot password?')}
            </button>
          )}
        </FormActions>
      </form>
    </Card>
  );
}

export function PasswordScreen({ startOnConfirm, prefillEmail, requiredByLogin }: { startOnConfirm: boolean; prefillEmail: string; requiredByLogin: boolean }) {
  const { t } = usePreferences();
  const [confirming, setConfirming] = useState(startOnConfirm);
  const [email, setEmail] = useState(prefillEmail);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState(
    startOnConfirm ? t('Saisissez le code reçu par e-mail, puis votre nouveau mot de passe.', 'Enter the code you received by email, then your new password.') : '',
  );
  const [done, setDone] = useState(false);
  const [busy, setBusy] = useState(false);
  const [emailError, setEmailError] = useState('');
  const [codeError, setCodeError] = useState('');
  const [passwordError, setPasswordError] = useState('');
  const [confirmError, setConfirmError] = useState('');

  return (
    <Card className="stack-md gate-card">
      <div>
        <h2>{requiredByLogin ? t('Récupération du compte requise', 'Account recovery required') : t('Réinitialiser le mot de passe', 'Reset your password')}</h2>
        <p className="muted">
          {requiredByLogin
            ? t('Le compte doit être récupéré avant la connexion.', 'Your account must be recovered before you can sign in.')
            : t('Demandez un code, puis choisissez un nouveau mot de passe.', 'Request a code, then choose a new password.')}
        </p>
      </div>
      {notice && <Callout tone="success">{notice}</Callout>}
      {confirming ? (
        <form
          className="stack-md"
          onSubmit={(event) => {
            event.preventDefault();
            const form = new FormData(event.currentTarget);
            const username = String(form.get('username') ?? '');
            const code = String(form.get('code') ?? '');
            const next = String(form.get('password') ?? '');
            const confirm = String(form.get('confirm') ?? '');
            const nextEmail = emailFieldError(username, t);
            const nextCode = verificationCodeError(code, t);
            const nextPassword = passwordFieldError(next, t);
            const nextConfirm = confirmPasswordError(next, confirm, t);
            setEmailError(nextEmail);
            setCodeError(nextCode);
            setPasswordError(nextPassword);
            setConfirmError(nextConfirm);
            setError('');
            if (nextEmail || nextCode || nextPassword || nextConfirm) return;
            setBusy(true);
            void passwordConfirm(username.trim(), code.trim(), next)
              .then(() => {
                sessionStorage.removeItem(sessionKeys.recovery);
                sessionStorage.removeItem(sessionKeys.emailHint);
                setDone(true);
                setNotice(t('Mot de passe mis à jour. Vous pouvez vous connecter.', 'Password updated. You can sign in now.'));
              })
              .catch((cause: unknown) => setError(message(cause, t, t('Réinitialisation impossible.', 'Reset failed.'))))
              .finally(() => setBusy(false));
          }}
        >
          <FormField label={t('E-mail', 'Email')} htmlFor="reset-username" error={emailError || undefined}>
            <Input id="reset-username" name="username" type="email" required defaultValue={email} disabled={done} onChange={(event) => setEmail(event.target.value)} aria-invalid={emailError ? true : undefined} />
          </FormField>
          <FormField label={t('Code de vérification', 'Verification code')} htmlFor="reset-code" error={codeError || undefined}>
            <Input
              id="reset-code"
              name="code"
              className="otp"
              inputMode="numeric"
              autoComplete="one-time-code"
              required
              disabled={done}
              aria-invalid={codeError ? true : undefined}
            />
          </FormField>
          <FormField
            label={t('Nouveau mot de passe', 'New password')}
            htmlFor="reset-password"
            help={t('8 caractères minimum, avec une majuscule, une minuscule, un chiffre et un symbole.', 'At least 8 characters, with an uppercase letter, a lowercase letter, a number and a symbol.')}
            error={passwordError || undefined}
          >
            <Input id="reset-password" name="password" type="password" autoComplete="new-password" required minLength={8} disabled={done} aria-invalid={passwordError ? true : undefined} aria-describedby="reset-password-help" />
          </FormField>
          <FormField label={t('Confirmation', 'Confirm password')} htmlFor="reset-confirm" error={confirmError || undefined}>
            <Input id="reset-confirm" name="confirm" type="password" autoComplete="new-password" required minLength={8} disabled={done} aria-invalid={confirmError ? true : undefined} />
          </FormField>
          {error && <Callout tone="danger">{error}</Callout>}
          <FormActions>
            <Button type="submit" disabled={busy || done}>
              {t('Mettre à jour', 'Update password')}
            </Button>
            <Button
              variant="outline"
              disabled={done}
              onClick={() => {
                const username = email.trim();
                const nextEmail = emailFieldError(username, t);
                setEmailError(nextEmail);
                if (nextEmail) return;
                void passwordForgot(username)
                  .then(() => setNotice(t('Un nouveau code a été envoyé.', 'A new code has been sent.')))
                  .catch((cause: unknown) => setError(message(cause, t, t('Envoi impossible.', 'Could not send the code.'))));
              }}
            >
              {t('Renvoyer le code', 'Resend code')}
            </Button>
          </FormActions>
        </form>
      ) : (
        <form
          className="stack-md"
          onSubmit={(event) => {
            event.preventDefault();
            const username = String(new FormData(event.currentTarget).get('username') ?? '').trim();
            const nextEmail = emailFieldError(username, t);
            setEmailError(nextEmail);
            setError('');
            if (nextEmail) return;
            setBusy(true);
            void passwordForgot(username)
              .then(() => {
                setEmail(username);
                setConfirming(true);
                setNotice(t('Demande acceptée. Saisissez le code reçu.', 'Request accepted. Enter the code you received.'));
              })
              .catch((cause: unknown) => setError(message(cause, t, t('Demande impossible.', 'Request failed.'))))
              .finally(() => setBusy(false));
          }}
        >
          <FormField label={t('E-mail', 'Email')} htmlFor="forgot-username" error={emailError || undefined}>
            <Input id="forgot-username" name="username" type="email" required defaultValue={email} onChange={(event) => setEmail(event.target.value)} aria-invalid={emailError ? true : undefined} />
          </FormField>
          {error && <Callout tone="danger">{error}</Callout>}
          <FormActions>
            <Button type="submit" disabled={busy}>
              {t('Envoyer le code', 'Send code')}
            </Button>
            <Button variant="outline" onClick={() => setConfirming(true)}>
              {t('J’ai déjà un code', 'I already have a code')}
            </Button>
          </FormActions>
        </form>
      )}
    </Card>
  );
}
