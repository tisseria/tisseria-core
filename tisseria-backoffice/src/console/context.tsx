'use client';

import * as React from 'react';
import {
  ConsoleAccessDeniedError,
  SessionExpiredError,
  fetchMe,
  fetchMyEffectiveAccess,
  iamConfig,
  logout,
  sessionKeys,
  type AuthenticatedUser,
  type EffectiveAccessContext,
} from '@/src/iam/client';
import type { PermissionCode } from './permissions';

export type ConsoleStatus = 'loading' | 'ready' | 'error';
export type SignOutReason = '' | 'SESSION_EXPIRED' | 'CONSOLE_ACCESS_DENIED';

type ConsoleValue = {
  token: string;
  productCode: string;
  user: AuthenticatedUser | null;
  tenant: string;
  recentTenants: string[];
  access: EffectiveAccessContext | null;
  status: ConsoleStatus;
  error: string;
  can: (code: PermissionCode) => boolean;
  switchTenant: (tenant: string) => Promise<void>;
  retry: () => void;
  signOut: () => Promise<void>;
  /** Routes 401s to the sign-in screen; returns a displayable message otherwise. */
  failure: (cause: unknown) => string;
};

const Context = React.createContext<ConsoleValue | null>(null);
const recentKey = 'tisseria.recent-tenants';

function readRecent(): string[] {
  try {
    const value = JSON.parse(localStorage.getItem(recentKey) ?? '[]');
    return Array.isArray(value) ? value.filter((item): item is string => typeof item === 'string').slice(0, 5) : [];
  } catch {
    return [];
  }
}

function remember(tenant: string): string[] {
  const next = [tenant, ...readRecent().filter((item) => item !== tenant)].slice(0, 5);
  localStorage.setItem(recentKey, JSON.stringify(next));
  return next;
}

export function ConsoleProvider({
  token,
  onSignedOut,
  children,
}: {
  token: string;
  onSignedOut: (reason: SignOutReason) => void;
  children: React.ReactNode;
}) {
  const [tenant, setTenant] = React.useState(() => sessionStorage.getItem(sessionKeys.tenant) || iamConfig().defaultTenantId);
  const [recentTenants, setRecentTenants] = React.useState<string[]>([]);
  const [user, setUser] = React.useState<AuthenticatedUser | null>(null);
  const [access, setAccess] = React.useState<EffectiveAccessContext | null>(null);
  const [status, setStatus] = React.useState<ConsoleStatus>('loading');
  const [error, setError] = React.useState('');
  const [attempt, setAttempt] = React.useState(0);
  const prefetched = React.useRef<EffectiveAccessContext | null>(null);

  const failure = React.useCallback(
    (cause: unknown) => {
      if (cause instanceof SessionExpiredError) {
        onSignedOut('SESSION_EXPIRED');
        return '';
      }
      return cause instanceof Error ? cause.message : String(cause);
    },
    [onSignedOut],
  );

  React.useEffect(() => {
    setRecentTenants(readRecent());
    void fetchMe(token).then(setUser).catch(() => setUser(null));
  }, [token]);

  React.useEffect(() => {
    if (prefetched.current?.tenantId === tenant) {
      prefetched.current = null;
      setStatus('ready');
      setRecentTenants(remember(tenant));
      return;
    }
    let alive = true;
    setStatus('loading');
    setError('');
    fetchMyEffectiveAccess(token, tenant)
      .then((value) => {
        if (!alive) return;
        setAccess(value);
        setStatus('ready');
        setRecentTenants(remember(tenant));
      })
      .catch((cause: unknown) => {
        if (!alive) return;
        if (cause instanceof ConsoleAccessDeniedError) {
          if (tenant !== iamConfig().defaultTenantId) {
            sessionStorage.removeItem(sessionKeys.tenant);
            setTenant(iamConfig().defaultTenantId);
            return;
          }
          onSignedOut('CONSOLE_ACCESS_DENIED');
          return;
        }
        const message = failure(cause);
        if (!message) return;
        setError(message);
        setStatus('error');
      });
    return () => {
      alive = false;
    };
  }, [token, tenant, attempt, failure, onSignedOut]);

  const switchTenant = React.useCallback(
    async (next: string) => {
      const value = next.trim();
      if (!value || value === tenant) return;
      // Validated before switching so an unknown client never empties the console.
      const context = await fetchMyEffectiveAccess(token, value);
      sessionStorage.setItem(sessionKeys.tenant, value);
      prefetched.current = context;
      setAccess(context);
      setTenant(value);
    },
    [token, tenant],
  );

  const signOut = React.useCallback(async () => {
    await logout(token).catch(() => undefined);
    onSignedOut('');
  }, [token, onSignedOut]);

  const value = React.useMemo<ConsoleValue>(
    () => ({
      token,
      productCode: user?.productCode ?? access?.productId ?? iamConfig().productCode,
      user,
      tenant,
      recentTenants,
      access,
      status,
      error,
      can: (code) => access?.effectivePermissions.includes(code) ?? false,
      switchTenant,
      retry: () => setAttempt((current) => current + 1),
      signOut,
      failure,
    }),
    [token, user, tenant, recentTenants, access, status, error, switchTenant, signOut, failure],
  );

  return <Context.Provider value={value}>{children}</Context.Provider>;
}

export function useConsole() {
  const value = React.useContext(Context);
  if (!value) throw new Error('useConsole must be used inside ConsoleProvider');
  return value;
}

export function displayName(user: AuthenticatedUser | null): string {
  return user?.membershipUsername?.trim() || '';
}

export function initials(name: string): string {
  const parts = name.split(/[\s@._-]+/).filter(Boolean);
  return (parts.length > 1 ? parts[0][0] + parts[1][0] : name.slice(0, 2)).toUpperCase() || '··';
}
