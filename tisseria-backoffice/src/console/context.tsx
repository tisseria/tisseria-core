'use client';

import * as React from 'react';
import { usePathname, useRouter } from 'next/navigation';
import {
  ConsoleAccessDeniedError,
  SessionExpiredError,
  displayIamError,
  fetchMe,
  fetchMyEffectiveAccess,
  iamConfig,
  listMembershipSeats,
  logout,
  rememberProduct,
  selectedProductCode,
  sessionKeys,
  type AuthenticatedUser,
  type EffectiveAccessContext,
} from '@/src/iam/client';
import { usePreferences, useToast } from '@/src/ui';
import type { PermissionCode } from './permissions';
import { consoleHomeForPath } from './iam-journey';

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
  switchProduct: (product: string) => Promise<void>;
  switchSeat: (product: string, tenant: string) => Promise<void>;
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
  const [productCode, setProductCode] = React.useState(selectedProductCode);
  const [recentTenants, setRecentTenants] = React.useState<string[]>([]);
  const [user, setUser] = React.useState<AuthenticatedUser | null>(null);
  const [access, setAccess] = React.useState<EffectiveAccessContext | null>(null);
  const [status, setStatus] = React.useState<ConsoleStatus>('loading');
  const [error, setError] = React.useState('');
  const [attempt, setAttempt] = React.useState(0);
  const prefetched = React.useRef<EffectiveAccessContext | null>(null);
  const pathname = usePathname() || '/';
  const router = useRouter();
  const toast = useToast();
  const { t } = usePreferences();

  const resetAfterContextChange = React.useCallback(() => {
    const home = consoleHomeForPath(pathname);
    toast(
      'success',
      t(
        'Contexte d’accès mis à jour. Retour à l’accueil de l’espace ouvert.',
        'Access context updated. Returned to the open workspace home.',
      ),
    );
    if (pathname !== home) {
      router.replace(home);
    }
  }, [pathname, router, toast, t]);

  const failure = React.useCallback(
    (cause: unknown) => {
      if (cause instanceof SessionExpiredError) {
        onSignedOut('SESSION_EXPIRED');
        return '';
      }
      return displayIamError(cause, t);
    },
    [onSignedOut, t],
  );
  const failureRef = React.useRef(failure);
  failureRef.current = failure;

  React.useEffect(() => {
    setRecentTenants(readRecent());
    setUser(null);
    void fetchMe(token, tenant).then(setUser).catch(() => setUser(null));
  }, [token, tenant, productCode]);

  React.useEffect(() => {
    if (prefetched.current?.tenantId === tenant && prefetched.current?.productId === productCode) {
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
            resetAfterContextChange();
            sessionStorage.removeItem(sessionKeys.tenant);
            setTenant(iamConfig().defaultTenantId);
            return;
          }
          onSignedOut('CONSOLE_ACCESS_DENIED');
          return;
        }
        const message = failureRef.current(cause);
        if (!message) return;
        setError(message);
        setStatus('error');
      });
    return () => {
      alive = false;
    };
  }, [token, tenant, productCode, attempt, onSignedOut, resetAfterContextChange]);

  const switchSeat = React.useCallback(
    async (product: string, nextTenant: string) => {
      const code = product.trim().toLowerCase();
      const value = nextTenant.trim();
      if (!code || !value) return;
      if (code === productCode && value === tenant) return;
      const previousProduct = selectedProductCode();
      const previousTenant = sessionStorage.getItem(sessionKeys.tenant) ?? tenant;
      rememberProduct(code);
      sessionStorage.setItem(sessionKeys.tenant, value);
      try {
        const context = await fetchMyEffectiveAccess(token, value, code);
        prefetched.current = context;
        setUser(null);
        setAccess(context);
        setTenant(value);
        setProductCode(code);
        setStatus('ready');
        setError('');
        resetAfterContextChange();
      } catch (cause) {
        rememberProduct(previousProduct);
        sessionStorage.setItem(sessionKeys.tenant, previousTenant);
        throw cause;
      }
    },
    [productCode, tenant, token, resetAfterContextChange],
  );

  const switchProduct = React.useCallback(
    async (product: string) => {
      const code = product.trim().toLowerCase();
      if (!code || code === productCode) return;
      const seats = user?.membershipId
        ? await listMembershipSeats(token, tenant, user.membershipId).catch(() => null)
        : null;
      const active = (seats?.seats ?? []).filter((item) => item.productId === code && item.state === 'ACTIVE');
      const seat = active.find((item) => item.tenantId === tenant) ?? active[0];
      if (!seat) throw new ConsoleAccessDeniedError();
      await switchSeat(code, seat.tenantId);
    },
    [productCode, switchSeat, tenant, token, user],
  );

  const switchTenant = React.useCallback(
    async (next: string) => {
      const value = next.trim();
      if (!value || value === tenant) return;
      // Validated before switching so an unknown client never empties the console.
      const context = await fetchMyEffectiveAccess(token, value, productCode);
      sessionStorage.setItem(sessionKeys.tenant, value);
      prefetched.current = context;
      setUser(null);
      setAccess(context);
      setTenant(value);
      resetAfterContextChange();
    },
    [token, tenant, productCode, resetAfterContextChange],
  );

  const signOut = React.useCallback(async () => {
    await logout(token).catch(() => undefined);
    onSignedOut('');
  }, [token, onSignedOut]);

  const value = React.useMemo<ConsoleValue>(
    () => ({
      token,
      productCode,
      user,
      tenant,
      recentTenants,
      access,
      status,
      error,
      can: (code) => access?.effectivePermissions.includes(code) ?? false,
      switchTenant,
      switchProduct,
      switchSeat,
      retry: () => setAttempt((current) => current + 1),
      signOut,
      failure,
    }),
    [token, productCode, user, tenant, recentTenants, access, status, error, switchTenant, switchProduct, switchSeat, signOut, failure],
  );

  return <Context.Provider value={value}>{children}</Context.Provider>;
}

export function useConsole() {
  const value = React.useContext(Context);
  if (!value) throw new Error('useConsole must be used inside ConsoleProvider');
  return value;
}

export function displayName(user: AuthenticatedUser | null): string {
  const raw =
    [user?.firstName, user?.membershipUsername, user?.preferredUsername, user?.username, user?.email]
      .map((value) => value?.trim())
      .find((value) => value && !looksLikeId(value)) ?? '';
  if (!raw) return '';
  const local = raw.includes('@') ? raw.slice(0, raw.indexOf('@')) : raw;
  return local
    .split(/[._+\-]+/)
    .filter(Boolean)
    .map((part) => part.charAt(0).toLocaleUpperCase() + part.slice(1))
    .join(' ');
}

function looksLikeId(value: string) {
  const compact = value.replace(/-/g, '');
  return /^[0-9a-f]{24,}$/i.test(compact);
}

export function initials(name: string): string {
  const parts = name.split(/[\s@._-]+/).filter(Boolean);
  return (parts.length > 1 ? parts[0][0] + parts[1][0] : name.slice(0, 2)).toUpperCase() || '··';
}
