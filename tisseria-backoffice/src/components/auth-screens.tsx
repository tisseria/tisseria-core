'use client';

import { useState } from 'react';
import { Button, Callout, Card, CopyButton, FormActions, FormField, Input, usePreferences } from '@/src/ui';
import {
  PasswordRecoveryRequiredError,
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

function challengeCopy(challenge: AuthChallenge, t: T) {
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
      return { title: t('Vérification supplémentaire', 'Additional verification'), lead: t('Cette étape n’est pas prise en charge par la console.', 'This step is not supported by the console.') };
  }
}

function message(cause: unknown, fallback: string) {
  return cause instanceof Error ? cause.message : fallback;
}

export function SignInScreen({
  notice = '',
  pending,
  onPending,
  onAuthenticated,
  onRecoveryRequired,
}: {
  notice?: string;
  pending: PendingChallenge | null;
  onPending: (value: PendingChallenge | null) => void;
  onAuthenticated: (token: string) => void;
  onRecoveryRequired: (username: string) => void;
}) {
  const { t } = usePreferences();
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  function apply(result: HumanLoginResponse, username?: string) {
    if (result.status === 'AUTHENTICATED') {
      const token = result.accessToken?.trim();
      if (!token) throw new Error(t('Réponse de connexion incomplète.', 'Incomplete sign-in response.'));
      onPending(null);
      onAuthenticated(token);
      return;
    }
    if (result.status === 'CHALLENGE_REQUIRED' && result.challenge?.id) {
      onPending({ challenge: result.challenge, usernameHint: username });
      return;
    }
    throw new Error(t('Réponse de connexion inattendue.', 'Unexpected sign-in response.'));
  }

  if (pending) {
    const { challenge } = pending;
    const copy = challengeCopy(challenge, t);
    const secret = challenge.parameters?.secretCode?.trim();
    const isPassword = challenge.type === 'PASSWORD_CHANGE_REQUIRED';
    const isTotp = challenge.type === 'TOTP_MFA_REQUIRED' || challenge.type === 'MFA_SETUP_REQUIRED';
    const isSelection = challenge.type === 'MFA_SELECTION_REQUIRED';
    return (
      <Card className="stack-md">
        <div>
          <h2>{copy.title}</h2>
          <p className="muted">{copy.lead}</p>
        </div>
        {secret && (
          <div className="secret">
            <span className="form-label">{t('Clé de configuration', 'Setup key')}</span>
            <div className="row">
              <code className="grow">{secret}</code>
              <CopyButton value={secret} label={t('Copier la clé', 'Copy key')} />
            </div>
          </div>
        )}
        <form
          className="stack-md"
          onSubmit={(event) => {
            event.preventDefault();
            const form = new FormData(event.currentTarget);
            setError('');
            setBusy(true);
            const run = async () => {
              if (isPassword) {
                const next = String(form.get('password') ?? '');
                if (next !== String(form.get('confirm') ?? '')) throw new Error(t('Les mots de passe diffèrent.', 'Passwords do not match.'));
                return respondToChallenge(challenge.id, { newPassword: next });
              }
              if (isTotp) return respondToChallenge(challenge.id, { code: String(form.get('code') ?? '').trim() });
              if (isSelection) return respondToChallenge(challenge.id, { method: 'SOFTWARE_TOKEN_MFA' });
              throw new Error(copy.lead);
            };
            void run()
              .then((result) => apply(result, pending.usernameHint))
              .catch((cause: unknown) => setError(message(cause, t('Vérification refusée.', 'Verification failed.'))))
              .finally(() => setBusy(false));
          }}
        >
          {isPassword && (
            <>
              <FormField label={t('Nouveau mot de passe', 'New password')} htmlFor="challenge-password" help={t('8 caractères minimum.', 'At least 8 characters.')}>
                <Input id="challenge-password" name="password" type="password" autoComplete="new-password" required minLength={8} aria-describedby="challenge-password-help" />
              </FormField>
              <FormField label={t('Confirmation', 'Confirm password')} htmlFor="challenge-confirm">
                <Input id="challenge-confirm" name="confirm" type="password" autoComplete="new-password" required minLength={8} />
              </FormField>
            </>
          )}
          {isTotp && (
            <FormField label={t('Code de vérification', 'Verification code')} htmlFor="challenge-code">
              <Input id="challenge-code" name="code" inputMode="numeric" autoComplete="one-time-code" required minLength={6} maxLength={8} />
            </FormField>
          )}
          {error && <Callout tone="danger">{error}</Callout>}
          <FormActions>
            <Button type="submit" disabled={busy}>
              {isSelection ? t('Utiliser l’authentificateur', 'Use authenticator app') : t('Continuer', 'Continue')}
            </Button>
            <Button variant="outline" onClick={() => onPending(null)}>
              {t('Retour', 'Back')}
            </Button>
          </FormActions>
        </form>
      </Card>
    );
  }

  return (
    <Card className="stack-md">
      <div>
        <h2>{t('Connexion', 'Sign in')}</h2>
        <p className="muted">{t('Utilisez le compte qui administre ce produit.', 'Use the account that administers this product.')}</p>
      </div>
      <form
        className="stack-md"
        onSubmit={(event) => {
          event.preventDefault();
          const form = new FormData(event.currentTarget);
          const username = String(form.get('username') ?? '').trim();
          setError('');
          setBusy(true);
          void submitLogin(username, String(form.get('password') ?? ''))
            .then((result) => apply(result, username))
            .catch((cause: unknown) => {
              if (cause instanceof PasswordRecoveryRequiredError) {
                onRecoveryRequired(cause.username);
                return;
              }
              setError(message(cause, t('Connexion impossible.', 'Sign-in failed.')));
            })
            .finally(() => setBusy(false));
        }}
      >
        <FormField label={t('E-mail', 'Email')} htmlFor="username">
          <Input id="username" name="username" type="email" autoComplete="username" required />
        </FormField>
        <FormField label={t('Mot de passe', 'Password')} htmlFor="password">
          <Input id="password" name="password" type="password" autoComplete="current-password" required />
        </FormField>
        {(error || notice) && <Callout tone="danger">{error || notice}</Callout>}
        <FormActions>
          <Button type="submit" disabled={busy}>
            {t('Se connecter', 'Sign in')}
          </Button>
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

  return (
    <Card className="stack-md">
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
            const next = String(form.get('password') ?? '');
            setError('');
            if (next !== String(form.get('confirm') ?? '')) {
              setError(t('Les mots de passe diffèrent.', 'Passwords do not match.'));
              return;
            }
            setBusy(true);
            void passwordConfirm(String(form.get('username') ?? '').trim(), String(form.get('code') ?? '').trim(), next)
              .then(() => {
                sessionStorage.removeItem(sessionKeys.recovery);
                sessionStorage.removeItem(sessionKeys.emailHint);
                setDone(true);
                setNotice(t('Mot de passe mis à jour. Vous pouvez vous connecter.', 'Password updated. You can sign in now.'));
              })
              .catch((cause: unknown) => setError(message(cause, t('Réinitialisation impossible.', 'Reset failed.'))))
              .finally(() => setBusy(false));
          }}
        >
          <FormField label={t('E-mail', 'Email')} htmlFor="reset-username">
            <Input id="reset-username" name="username" type="email" required defaultValue={email} disabled={done} onChange={(event) => setEmail(event.target.value)} />
          </FormField>
          <FormField label={t('Code de vérification', 'Verification code')} htmlFor="reset-code">
            <Input id="reset-code" name="code" inputMode="numeric" autoComplete="one-time-code" required disabled={done} />
          </FormField>
          <FormField label={t('Nouveau mot de passe', 'New password')} htmlFor="reset-password" help={t('8 caractères minimum.', 'At least 8 characters.')}>
            <Input id="reset-password" name="password" type="password" autoComplete="new-password" required minLength={8} disabled={done} aria-describedby="reset-password-help" />
          </FormField>
          <FormField label={t('Confirmation', 'Confirm password')} htmlFor="reset-confirm">
            <Input id="reset-confirm" name="confirm" type="password" autoComplete="new-password" required minLength={8} disabled={done} />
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
                if (!username) {
                  setError(t('Saisissez d’abord l’e-mail.', 'Enter your email first.'));
                  return;
                }
                void passwordForgot(username)
                  .then(() => setNotice(t('Un nouveau code a été envoyé.', 'A new code has been sent.')))
                  .catch((cause: unknown) => setError(message(cause, t('Envoi impossible.', 'Could not send the code.'))));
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
            setError('');
            setBusy(true);
            void passwordForgot(username)
              .then(() => {
                setEmail(username);
                setConfirming(true);
                setNotice(t('Demande acceptée. Saisissez le code reçu.', 'Request accepted. Enter the code you received.'));
              })
              .catch((cause: unknown) => setError(message(cause, t('Demande impossible.', 'Request failed.'))))
              .finally(() => setBusy(false));
          }}
        >
          <FormField label={t('E-mail', 'Email')} htmlFor="forgot-username">
            <Input id="forgot-username" name="username" type="email" required defaultValue={email} onChange={(event) => setEmail(event.target.value)} />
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
