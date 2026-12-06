'use client';

import { useState } from 'react';
import { Preferences, Weave, usePreferences } from '@/src/ui';
import { PasswordScreen, SignInScreen, type PendingChallenge } from '@/src/components/workspace';

export function LoginGate({ onAuthenticated }: { onAuthenticated: (token: string) => void }) {
  const { t } = usePreferences();
  const [pending, setPending] = useState<PendingChallenge | null>(null);
  const [recovery, setRecovery] = useState(false);
  const [forgot, setForgot] = useState(false);
  const [emailHint, setEmailHint] = useState('');

  return (
    <div className="gate">
      <aside className="gate-aside">
        <img src="/logo-color.png" alt="Tisseria" />
        <p>{t('Plateforme de solutions numériques', 'Digital solutions platform')}</p>
        <h1>{t('Administrez vos produits.', 'Administer your products.')}</h1>
        <Weave className="gate-weave" />
      </aside>
      <main className="gate-panel">
        <div className="gate-tools">
          <Preferences />
        </div>
        {recovery || forgot ? (
          <>
            <PasswordScreen startOnConfirm={recovery} prefillEmail={emailHint} requiredByLogin={recovery} />
            <button className="btn ghost" type="button" onClick={() => { setRecovery(false); setForgot(false); }}>
              {t('Retour à la connexion', 'Back to sign in')}
            </button>
          </>
        ) : (
          <>
            <SignInScreen
              recovery={false}
              emailHint=""
              pending={pending}
              onPending={setPending}
              onAuthenticated={(token) => onAuthenticated(token)}
              onRecoveryRequired={(username) => {
                setEmailHint(username);
                setRecovery(true);
              }}
              onExitRecovery={() => setRecovery(false)}
            />
            <button className="btn ghost" type="button" onClick={() => setForgot(true)}>
              {t('Mot de passe oublié', 'Forgot password')}
            </button>
          </>
        )}
      </main>
    </div>
  );
}
