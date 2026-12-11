'use client';

import { useState } from 'react';
import { BookOpen, Languages, Moon, Sun } from 'lucide-react';
import { HeroWave, usePreferences } from '@/src/ui';
import { docUrl } from '@/src/console/docs';
import type { SignOutReason } from '@/src/console/context';
import { PasswordScreen, SignInScreen, type PendingChallenge } from '@/src/components/auth-screens';

export function LoginGate({ onAuthenticated, notice = '' }: { onAuthenticated: (token: string) => void; notice?: SignOutReason | string }) {
  const { t, dark, en, toggleTheme, toggleLanguage } = usePreferences();
  const [pending, setPending] = useState<PendingChallenge | null>(null);
  const [mode, setMode] = useState<'signin' | 'forgot' | 'recovery'>('signin');
  const [emailHint, setEmailHint] = useState('');
  const developers = docUrl('home', en);

  const noticeText =
    notice === 'CONSOLE_ACCESS_DENIED'
      ? t('Ce compte n’a pas accès à la console pour ce client.', 'This account has no console access for this client.')
      : notice === 'SESSION_EXPIRED'
        ? t('Votre session a expiré. Reconnectez-vous.', 'Your session expired. Sign in again.')
        : notice;

  return (
    <div className="gate">
      <header className="masthead">
        <a className="brand-mark" href="/" aria-label="Tisseria">
          <img src="/logo-light.svg" alt="Tisseria" />
        </a>
        <span className="universe-chip">CONSOLE_</span>
        <div className="grow" />
        {developers && (
          <a className="mast-btn" href={developers} target="_blank" rel="noreferrer">
            <BookOpen aria-hidden="true" />
            <span className="mast-label">Developers</span>
          </a>
        )}
        <button className="mast-btn" type="button" onClick={toggleLanguage} aria-label={t('Passer en anglais', 'Switch to French')}>
          <Languages aria-hidden="true" />
          <span>{en ? 'EN' : 'FR'}</span>
        </button>
        <button className="mast-btn" type="button" onClick={toggleTheme} aria-label={dark ? t('Thème clair', 'Light theme') : t('Thème sombre', 'Dark theme')}>
          {dark ? <Sun aria-hidden="true" /> : <Moon aria-hidden="true" />}
        </button>
      </header>
      <div className="gate-body">
        <header className="page-header">
          <HeroWave className="page-header-wave" />
          <div className="page-header-body" style={{ marginTop: 0 }}>
            <div>
              <h1>{t('Console d’administration', 'Administration console')}</h1>
              <p className="lead">{t('Identités, rôles et accès de vos produits Tisseria.', 'Identities, roles and access for your Tisseria products.')}</p>
            </div>
          </div>
        </header>
        <main className="gate-panel">
          {mode === 'signin' ? (
            <>
              <SignInScreen
                notice={noticeText}
                pending={pending}
                onPending={setPending}
                onAuthenticated={onAuthenticated}
                onRecoveryRequired={(username) => {
                  setEmailHint(username);
                  setMode('recovery');
                }}
              />
              {!pending && (
                <button className="btn ghost sm" type="button" onClick={() => setMode('forgot')}>
                  {t('Mot de passe oublié ?', 'Forgot password?')}
                </button>
              )}
            </>
          ) : (
            <>
              <PasswordScreen startOnConfirm={mode === 'recovery'} prefillEmail={emailHint} requiredByLogin={mode === 'recovery'} />
              <button className="btn ghost sm" type="button" onClick={() => setMode('signin')}>
                {t('Retour à la connexion', 'Back to sign in')}
              </button>
            </>
          )}
        </main>
      </div>
    </div>
  );
}
