'use client';

import { ApiReference } from '@/components/api-reference';
import { useI18n } from 'fumadocs-ui/contexts/i18n';
import { parse } from 'yaml';
import { useEffect, useState } from 'react';

type OperationView = {
  id: string;
  method: string;
  path: string;
};

type ContractGroup = {
  id: string;
  label: string;
  spec: string;
};

const publicGroups: ContractGroup[] = [
  { id: 'identity', label: 'Identity', spec: '/openapi/identity.yaml' },
  { id: 'access', label: 'Effective access', spec: '/openapi/access.yaml' },
  { id: 'membership', label: 'Membership', spec: '/openapi/membership.yaml' },
  { id: 'roles', label: 'Roles', spec: '/openapi/roles.yaml' },
  { id: 'provisioning', label: 'Provisioning', spec: '/openapi/provisioning.yaml' },
];

const publicGroupsFr: ContractGroup[] = [
  { id: 'identity', label: 'Identité', spec: '/openapi/identity.yaml' },
  { id: 'access', label: 'Accès effectif', spec: '/openapi/access.yaml' },
  { id: 'membership', label: 'Membership', spec: '/openapi/membership.yaml' },
  { id: 'roles', label: 'Rôles', spec: '/openapi/roles.yaml' },
  { id: 'provisioning', label: 'Provisionnement', spec: '/openapi/provisioning.yaml' },
];

const methods = ['get', 'post', 'put', 'patch', 'delete'];

function readOperations(spec: Record<string, unknown>): OperationView[] {
  const paths = spec.paths as Record<string, Record<string, Record<string, unknown>>> | undefined;
  if (!paths) return [];
  const operations: OperationView[] = [];
  for (const [path, item] of Object.entries(paths)) {
    for (const method of methods) {
      const operation = item[method];
      if (!operation) continue;
      operations.push({
        id: String(operation.operationId ?? `${method}-${path}`),
        method: method.toUpperCase(),
        path,
      });
    }
  }
  return operations;
}

export function EndpointBrowser({ groups }: { groups?: ContractGroup[] }) {
  const { locale } = useI18n();
  const fr = locale === 'fr';
  const resolved = groups ?? (fr ? publicGroupsFr : publicGroups);
  const [tab, setTab] = useState(resolved[0]?.id ?? '');
  const [operations, setOperations] = useState<OperationView[]>([]);
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const spec = resolved.find((item) => item.id === tab)?.spec ?? resolved[0]?.spec ?? '';

  useEffect(() => {
    if (resolved.length < 2) return;
    const value = new URLSearchParams(window.location.search).get('tab');
    if (value && resolved.some((item) => item.id === value)) setTab(value);
  }, [resolved]);

  useEffect(() => {
    let cancelled = false;
    setError(null);
    setOperations([]);
    setSelectedId(null);
    fetch(spec)
      .then((response) => {
        if (!response.ok) throw new Error(fr ? `Lecture impossible : ${spec}` : `Could not read ${spec}`);
        return response.text();
      })
      .then((source) => {
        if (cancelled) return;
        const parsed = readOperations(parse(source) as Record<string, unknown>);
        setOperations(parsed);
        setSelectedId(parsed[0]?.id ?? null);
      })
      .catch((cause: Error) => {
        if (!cancelled) setError(cause.message);
      });
    return () => {
      cancelled = true;
    };
  }, [spec]);

  const selected = operations.find((item) => item.id === selectedId) ?? operations[0];

  function chooseTab(next: string) {
    setTab(next);
    const url = new URL(window.location.href);
    url.searchParams.set('tab', next);
    window.history.replaceState(null, '', url);
  }

  return (
    <div className="ops">
      {resolved.length > 1 ? (
        <div className="backend-tabs" role="tablist" aria-label={fr ? 'Contrats' : 'Contracts'}>
          {resolved.map((item) => (
            <button key={item.id} type="button" role="tab" aria-selected={item.id === tab} onClick={() => chooseTab(item.id)}>
              {item.label}
            </button>
          ))}
        </div>
      ) : null}
      {error ? <p className="ops-error">{error}</p> : null}
      <div className="ops-split">
        <div className="ops-list" role="listbox" aria-label={fr ? "Points d'accès" : 'Endpoints'}>
          {operations.map((operation) => (
            <button
              key={operation.id}
              type="button"
              role="option"
              aria-selected={operation.id === selected?.id}
              className="ops-item"
              onClick={() => setSelectedId(operation.id)}
            >
              <span className={`ops-method ops-method-${operation.method.toLowerCase()}`}>{operation.method}</span>
              <span className="ops-path">{operation.path}</span>
            </button>
          ))}
        </div>
        <div className="ops-detail">
          <ApiReference spec={spec} operationId={selected?.id} embedded />
        </div>
      </div>
    </div>
  );
}
