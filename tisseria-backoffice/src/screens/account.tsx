'use client';

import * as React from 'react';
import { Languages, LogOut, Moon, Sun } from 'lucide-react';
import { Button, Callout, ConfirmDialog, CopyButton, FormActions, FormField, Input, PageHeader, Section, usePreferences, useToast } from '@/src/ui';
import { useConsole } from '@/src/console/context';
import { guides } from '@/src/console/docs';
import { verificationCodeError } from '@/src/console/format';
import { reportCompromise, totpEnroll, totpVerify } from '@/src/iam/client';

export function SecurityScreen() {
  const { t, en } = usePreferences();
  const { token, signOut, failure } = useConsole();
  const toast = useToast();
  const [secret, setSecret] = React.useState('');
  const [busy, setBusy] = React.useState(false);
  const [error, setError] = React.useState('');
  const [codeError, setCodeError] = React.useState('');
  const [enabled, setEnabled] = React.useState(false);
  const [confirmCompromise, setConfirmCompromise] = React.useState(false);

  React.useEffect(() => () => setSecret(''), []);

  return (
    <>
      <PageHeader
        crumbs={[{ label: t('Compte', 'Account') }, { label: t('Sécurité', 'Security') }]}
        title={t('Sécurité du compte', 'Account security')}
        lead={t('Authentification à deux facteurs et signalement de compromission pour votre propre compte.', 'Two-factor authentication and compromise reporting for your own account.')}
        guides={guides(en, 'playgroundSignIn', 'iam')}
      />
      <div className="stack-md">
        <Section
          title={t('Application d’authentification (TOTP)', 'Authenticator app (TOTP)')}
          description={t('Ajoute un code à usage unique à la connexion.', 'Adds a one-time code at sign-in.')}
          actions={
            !secret &&
            !enabled && (
              <Button
                variant="outline"
                disabled={busy}
                onClick={() => {
                  setError('');
                  setBusy(true);
                  totpEnroll(token)
                    .then((result) => setSecret(result.secretCode))
                    .catch((cause: unknown) => setError(failure(cause)))
                    .finally(() => setBusy(false));
                }}
              >
                {t('Configurer', 'Set up')}
              </Button>
            )
          }
        >
          {enabled && <Callout tone="success">{t('L’authentification TOTP est activée.', 'TOTP authentication is enabled.')}</Callout>}
          {secret && (
            <form
              className="stack-md"
              onSubmit={(event) => {
                event.preventDefault();
                const code = String(new FormData(event.currentTarget).get('code') ?? '');
                const nextCode = verificationCodeError(code, t);
                setCodeError(nextCode);
                setError('');
                if (nextCode) return;
                setBusy(true);
                totpVerify(token, code.trim())
                  .then(() => {
                    setSecret('');
                    setEnabled(true);
                    toast('success', t('TOTP activé.', 'TOTP enabled.'));
                  })
                  .catch((cause: unknown) => setError(failure(cause)))
                  .finally(() => setBusy(false));
              }}
            >
              <div className="secret">
                <span className="form-label">{t('Clé de configuration', 'Setup key')}</span>
                <div className="row">
                  <code className="grow">{secret}</code>
                  <CopyButton value={secret} label={t('Copier la clé', 'Copy key')} />
                </div>
                <p className="form-help">{t('Affichée uniquement pendant la configuration. Ne la partagez pas.', 'Shown only during setup. Do not share it.')}</p>
              </div>
              <FormField label={t('Code de vérification', 'Verification code')} htmlFor="enroll-code" error={codeError || undefined}>
                <Input id="enroll-code" name="code" inputMode="numeric" autoComplete="one-time-code" required minLength={6} maxLength={8} style={{ maxWidth: 200 }} aria-invalid={codeError ? true : undefined} />
              </FormField>
              <FormActions>
                <Button type="submit" disabled={busy}>
                  {t('Activer', 'Enable')}
                </Button>
                <Button variant="outline" onClick={() => setSecret('')}>
                  {t('Annuler', 'Cancel')}
                </Button>
              </FormActions>
            </form>
          )}
          {error && <Callout tone="danger">{error}</Callout>}
        </Section>

        <Section
          title={t('Signaler une compromission', 'Report a compromise')}
          description={t(
            'Si vous pensez que votre compte est utilisé par quelqu’un d’autre : toutes vos sessions sont révoquées et un nouveau mot de passe sera exigé.',
            'If you think someone else is using your account: all your sessions are revoked and a new password will be required.',
          )}
          actions={
            <Button variant="danger" onClick={() => setConfirmCompromise(true)}>
              {t('Signaler', 'Report')}
            </Button>
          }
        />

        <Section
          title={t('Session', 'Session')}
          description={t('Ferme la session de cette console.', 'Ends this console session.')}
          actions={
            <Button variant="outline" onClick={() => void signOut()}>
              <LogOut aria-hidden="true" />
              {t('Se déconnecter', 'Sign out')}
            </Button>
          }
        />
      </div>
      <ConfirmDialog
        open={confirmCompromise}
        onOpenChange={setConfirmCompromise}
        title={t('Signaler une compromission ?', 'Report a compromise?')}
        description={t('Toutes vos sessions seront révoquées immédiatement. Vous devrez définir un nouveau mot de passe à la prochaine connexion.', 'All your sessions will be revoked immediately. You will have to set a new password at next sign-in.')}
        confirmLabel={t('Révoquer mes sessions', 'Revoke my sessions')}
        danger
        busy={busy}
        onConfirm={() => {
          setBusy(true);
          reportCompromise(token)
            .then(() => signOut())
            .catch((cause: unknown) => {
              setConfirmCompromise(false);
              setError(failure(cause));
            })
            .finally(() => setBusy(false));
        }}
      />
    </>
  );
}

export function SettingsScreen() {
  const { t, dark, en, toggleTheme, toggleLanguage } = usePreferences();
  return (
    <>
      <PageHeader
        crumbs={[{ label: t('Compte', 'Account') }, { label: t('Préférences', 'Preferences') }]}
        title={t('Préférences', 'Preferences')}
        lead={t('Réglages de cet appareil. Ils ne modifient pas votre compte.', 'Settings for this device. They do not change your account.')}
      />
      <div className="stack-md">
        <Section
          title={t('Thème', 'Theme')}
          description={dark ? 'Black & Olive' : 'Sand & Terracotta'}
          actions={
            <Button variant="outline" onClick={toggleTheme}>
              {dark ? <Sun aria-hidden="true" /> : <Moon aria-hidden="true" />}
              {dark ? t('Passer en clair', 'Switch to light') : t('Passer en sombre', 'Switch to dark')}
            </Button>
          }
        />
        <Section
          title={t('Langue', 'Language')}
          description={en ? 'English' : 'Français'}
          actions={
            <Button variant="outline" onClick={toggleLanguage}>
              <Languages aria-hidden="true" />
              {en ? 'Passer en français' : 'Switch to English'}
            </Button>
          }
        />
      </div>
    </>
  );
}
