'use client';

import { useEffect, useState } from 'react';
import { sessionKeys } from '@/src/iam/client';
import { IamConsole } from '@/src/components/iam-console';
import { LoginGate } from '@/src/components/login-gate';

export function ConsoleApp() {
  const [ready, setReady] = useState(false);
  const [token, setToken] = useState<string | null>(null);

  useEffect(() => {
    setToken(sessionStorage.getItem(sessionKeys.human));
    setReady(true);
  }, []);

  if (!ready) return null;

  if (!token) {
    return (
      <LoginGate
        onAuthenticated={(next) => {
          sessionStorage.setItem(sessionKeys.human, next);
          sessionStorage.removeItem(sessionKeys.recovery);
          sessionStorage.removeItem(sessionKeys.emailHint);
          setToken(next);
        }}
      />
    );
  }

  return (
    <IamConsole
      token={token}
      onSignedOut={() => {
        sessionStorage.removeItem(sessionKeys.human);
        setToken(null);
      }}
    />
  );
}
