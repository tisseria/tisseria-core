'use client';

import * as React from 'react';
import { usePathname } from 'next/navigation';
import { forgetStoredContext, sessionKeys } from '@/src/iam/client';
import { Button, Callout, Skeleton, ToastProvider, TooltipProvider, usePreferences } from '@/src/ui';
import { ConsoleProvider, displayName, useConsole, type SignOutReason } from '@/src/console/context';
import { AppShell } from '@/src/components/app-shell';
import { LoginGate } from '@/src/components/login-gate';
import { ConsoleRoutes } from '@/src/screens/routes';
import { PlatformHome } from '@/src/components/services';

type Session = { state: 'boot' } | { state: 'signed-out'; notice: SignOutReason } | { state: 'signed-in'; token: string };

export function ConsoleApp() {
  const [session, setSession] = React.useState<Session>({ state: 'boot' });

  React.useEffect(() => {
    const token = sessionStorage.getItem(sessionKeys.human);
    setSession(token ? { state: 'signed-in', token } : { state: 'signed-out', notice: '' });
  }, []);

  const signedOut = React.useCallback((reason: SignOutReason) => {
    sessionStorage.removeItem(sessionKeys.human);
    forgetStoredContext();
    delete document.documentElement.dataset.session;
    setSession({ state: 'signed-out', notice: reason });
  }, []);

  if (session.state === 'boot') return <BootShell />;

  return (
    <TooltipProvider>
      <ToastProvider>
        {session.state === 'signed-out' ? (
          <LoginGate
            notice={session.notice}
            onAuthenticated={(token) => {
              sessionStorage.setItem(sessionKeys.human, token);
              sessionStorage.removeItem(sessionKeys.recovery);
              sessionStorage.removeItem(sessionKeys.emailHint);
              document.documentElement.dataset.session = '';
              setSession({ state: 'signed-in', token });
            }}
          />
        ) : (
          <ConsoleProvider token={session.token} onSignedOut={signedOut}>
            <Workspace />
          </ConsoleProvider>
        )}
      </ToastProvider>
    </TooltipProvider>
  );
}

function Workspace() {
  const { tenant, productCode } = useConsole();
  return (
    <AppShell key={`${tenant}:${productCode}`}>
      <ConsoleBody />
    </AppShell>
  );
}

function ConsoleBody() {
  const { status, error, retry, user, tenant, productCode } = useConsole();
  const { t } = usePreferences();
  const pathname = usePathname() || '/';
  const workspaceKey = `${tenant}:${productCode}`;
  if (status === 'loading') return <ContentSkeleton />;
  if (status === 'error') {
    return (
      <Callout
        tone="danger"
        title={t('Contexte d’accès indisponible', 'Access context unavailable')}
        actions={
          <Button size="sm" variant="outline" onClick={retry}>
            {t('Réessayer', 'Try again')}
          </Button>
        }
      >
        {error}
      </Callout>
    );
  }
  if (pathname === '/') return <PlatformHome key={workspaceKey} username={displayName(user)} />;
  return <ConsoleRoutes key={workspaceKey} pathname={pathname === '/iam' ? '/' : pathname} />;
}

export function ContentSkeleton() {
  return (
    <div className="stack-md" aria-busy="true">
      <div className="page-header">
        <Skeleton width={140} height={10} />
        <div style={{ marginTop: 14 }}>
          <Skeleton width={260} height={24} />
        </div>
        <div style={{ marginTop: 10 }}>
          <Skeleton width="50%" />
        </div>
      </div>
      <div className="panel stack-md">
        <Skeleton width="30%" height={14} />
        <Skeleton />
        <Skeleton width="85%" />
        <Skeleton width="70%" />
      </div>
    </div>
  );
}

/** Rendered on the server and until the session is read: same grid as the shell, so nothing moves on hydration. */
function BootShell() {
  return (
    <div className="shell booting" aria-busy="true">
      <header className="masthead">
        <span className="brand-mark">
          <img src="/logo-light.svg" alt="Tisseria" />
        </span>
      </header>
      <aside className="side" aria-hidden="true">
        <div className="nav">
          {[1, 3, 1, 2].map((count, group) => (
            <div className="nav-group" key={group}>
              <span className="nav-label">
                <span className="skeleton boot-line" style={{ width: 70 }} />
              </span>
              {Array.from({ length: count }, (_, index) => (
                <span className="nav-item" key={index}>
                  <span className="skeleton boot-line" style={{ width: 18, height: 18 }} />
                  <span className="skeleton boot-line nav-text" style={{ width: 110 }} />
                </span>
              ))}
            </div>
          ))}
        </div>
      </aside>
      <main className="main">
        <div className="content">
          <ContentSkeleton />
        </div>
      </main>
    </div>
  );
}
