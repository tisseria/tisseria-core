'use client';

import * as React from 'react';
import { Lock } from 'lucide-react';
import { Button, Callout, EmptyState, usePreferences } from '@/src/ui';
import { useConsole } from '@/src/console/context';
import { ForbiddenError } from '@/src/iam/client';

export type Resource<T> = { data: T | undefined; error: string; forbidden: boolean; loading: boolean; reload: () => void; set: (value: T) => void };

export function useResource<T>(load: () => Promise<T>, deps: React.DependencyList, enabled = true): Resource<T> {
  const { failure, tenant, productCode } = useConsole();
  const [data, setData] = React.useState<T | undefined>(undefined);
  const [error, setError] = React.useState('');
  const [forbidden, setForbidden] = React.useState(false);
  const [loading, setLoading] = React.useState(enabled);
  const [attempt, setAttempt] = React.useState(0);

  React.useEffect(() => {
    if (!enabled) {
      setLoading(false);
      setData(undefined);
      setError('');
      setForbidden(false);
      return;
    }
    let alive = true;
    setData(undefined);
    setLoading(true);
    setError('');
    setForbidden(false);
    load()
      .then((value) => alive && setData(value))
      .catch((cause: unknown) => {
        if (!alive) return;
        if (cause instanceof ForbiddenError) setForbidden(true);
        setError(failure(cause));
      })
      .finally(() => alive && setLoading(false));
    return () => {
      alive = false;
    };
  }, [...deps, enabled, attempt, tenant, productCode]);

  return { data, error, forbidden, loading, reload: () => setAttempt((value) => value + 1), set: setData };
}

export function Restricted({ permission, children }: { permission: string; children?: React.ReactNode }) {
  const { t } = usePreferences();
  const { tenant } = useConsole();
  return (
    <div className="panel">
      <EmptyState icon={Lock} title={t('Accès restreint', 'Restricted access')}>
        {children ??
          t(
            `Votre accès effectif sur le client ${tenant} n’inclut pas la permission ${permission}. Demandez-la à un propriétaire du client.`,
            `Your effective access on client ${tenant} does not include the ${permission} permission. Ask an owner of the client.`,
          )}
      </EmptyState>
    </div>
  );
}

export function LoadError({ message, onRetry }: { message: string; onRetry: () => void }) {
  const { t } = usePreferences();
  if (!message) return null;
  return (
    <Callout
      tone="danger"
      title={t('Chargement impossible', 'Could not load')}
      actions={
        <Button size="sm" variant="outline" onClick={onRetry}>
          {t('Réessayer', 'Try again')}
        </Button>
      }
    >
      {message}
    </Callout>
  );
}

/** Explains why an action is unavailable instead of hiding it. */
export function deniedHint(allowed: boolean, permission: string, t: (fr: string, en: string) => string): string | undefined {
  return allowed ? undefined : t(`Requiert ${permission}`, `Requires ${permission}`);
}
