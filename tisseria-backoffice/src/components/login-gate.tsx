'use client';

import { useState } from 'react';
import { BookOpen, Languages, Moon, Sun } from 'lucide-react';
import { usePreferences } from '@/src/ui';
import { docUrl } from '@/src/console/docs';
import type { SignOutReason } from '@/src/console/context';
import { invalidCredentialsMessage, PasswordScreen, SignInScreen, type PendingChallenge } from '@/src/components/auth-screens';

export function LoginGate({ onAuthenticated, notice = '' }: { onAuthenticated: (token: string) => void; notice?: SignOutReason | string }) {
  const { t, dark, en, toggleTheme, toggleLanguage } = usePreferences();
  const [pending, setPending] = useState<PendingChallenge | null>(null);
  const [mode, setMode] = useState<'signin' | 'forgot' | 'recovery'>('signin');
  const [emailHint, setEmailHint] = useState('');
  const developers = docUrl('home', en);

  const noticeText =
    notice === 'CONSOLE_ACCESS_DENIED'
      ? invalidCredentialsMessage(t)
      : notice === 'SESSION_EXPIRED'
        ? t('Votre session a expiré. Reconnectez-vous.', 'Your session expired. Sign in again.')
        : notice;

  const story =
    pending != null
      ? {
          kicker: t('VÉRIFICATION', 'VERIFICATION'),
          title: t('Encore une étape.', 'One more step.'),
          lead: t('Confirmez qu’il s’agit bien de vous, puis la console s’ouvre.', 'Confirm it is you, then the console opens.'),
        }
      : mode === 'signin'
        ? {
            kicker: t('CONSOLE', 'CONSOLE'),
            title: t('Ouvrez la console.', 'Open the console.'),
            lead: t(
              'Administrez les produits et les services Tisseria (IAM, Payment, …).',
              'Administer Tisseria products and services (IAM, Payment, and more).',
            ),
          }
        : {
            kicker: t('COMPTE', 'ACCOUNT'),
            title: t('Retrouvez l’accès.', 'Find your way back.'),
            lead: t(
              'Un code arrive par e-mail. Quelques instants plus tard, vous choisissez un nouveau mot de passe.',
              'A code arrives by email. A moment later, you choose a new password.',
            ),
          };

  return (
    <div className="gate">
      <header className="masthead">
        <a className="brand-mark" href="/" aria-label="Tisseria">
          <img src="/logo-light.svg" alt="Tisseria" />
        </a>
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
      <div className="gate-stage">
        <img className="gate-art" src="/weave.jpg" alt="" />
        <div className="gate-inner">
          <section className="gate-copy">
            <p className="gate-kicker">{story.kicker}</p>
            <h1>{story.title}</h1>
            <p className="gate-lead">{story.lead}</p>
            <ul className="gate-pillars">
              <li>IAM</li>
              <li>Payment</li>
              <li>Notification</li>
              <li>Job</li>
            </ul>
          </section>
          <main className="gate-panel">
            {mode === 'signin' ? (
              <SignInScreen
                notice={noticeText}
                pending={pending}
                onPending={setPending}
                onAuthenticated={onAuthenticated}
                onForgot={() => setMode('forgot')}
                onRecoveryRequired={(username) => {
                  setEmailHint(username);
                  setMode('recovery');
                }}
              />
            ) : (
              <>
                <PasswordScreen startOnConfirm={mode === 'recovery'} prefillEmail={emailHint} requiredByLogin={mode === 'recovery'} />
                <button className="btn ghost sm gate-back" type="button" onClick={() => setMode('signin')}>
                  {t('Retour à la connexion', 'Back to sign in')}
                </button>
              </>
            )}
          </main>
        </div>
      </div>
    </div>
  );
}
