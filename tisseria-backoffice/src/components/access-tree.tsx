'use client';

import * as React from 'react';
import { displayName, useConsole } from '@/src/console/context';
import { fetchProductGrantDecision, listRegisteredProducts } from '@/src/iam/client';
import { Callout, Section, SkeletonBlock, usePreferences } from '@/src/ui';
import { useResource } from '@/src/screens/shared';

type TenantNode = { id: string; active: boolean; eligible: boolean };

type ProductNode = {
  id: string;
  sessionProduct: boolean;
  tenants: TenantNode[];
  productEligible: boolean | null;
};

function productCheckState(
  tenants: TenantNode[],
  sessionProduct: boolean,
  productEligible: boolean | null,
): 'checked' | 'mixed' | 'unchecked' {
  if (!sessionProduct) return productEligible ? 'checked' : 'unchecked';
  const open = tenants.filter((item) => item.eligible);
  if (!open.length) return 'unchecked';
  const active = open.filter((item) => item.active).length;
  if (active === 0) return 'unchecked';
  if (active === open.length && open.length === 1) return 'checked';
  return active === open.length ? 'checked' : 'mixed';
}

function TreeCheck({ state }: { state: 'checked' | 'mixed' | 'unchecked' }) {
  return (
    <span className="access-tree-check" aria-hidden="true">
      <span className="access-tree-box">{state === 'checked' ? '✓' : state === 'mixed' ? '−' : ''}</span>
    </span>
  );
}

export function AccessTree() {
  const { t } = usePreferences();
  const { token, user, productCode, tenant, recentTenants, switchTenant } = useConsole();
  const products = useResource(() => listRegisteredProducts(token), [token]);
  const [busy, setBusy] = React.useState('');
  const [error, setError] = React.useState('');
  const [eligibility, setEligibility] = React.useState<Record<string, boolean>>({});

  const person = displayName(user) || t('Utilisateur', 'User');

  React.useEffect(() => {
    if (!products.data?.length) return;
    let alive = true;
    void (async () => {
      const next: Record<string, boolean> = {};
      const codes = products.data ?? [];
      await Promise.all(
        codes
          .filter((id) => id !== productCode)
          .map(async (id) => {
            try {
              next[id] = await fetchProductGrantDecision(token, id);
            } catch {
              next[id] = false;
            }
          }),
      );
      if (alive) setEligibility(next);
    })();
    return () => {
      alive = false;
    };
  }, [products.data, productCode, token]);

  const tenantIds = React.useMemo(() => [...new Set([tenant, ...recentTenants])].filter(Boolean), [tenant, recentTenants]);

  const nodes: ProductNode[] = React.useMemo(() => {
    const codes = [...new Set(products.data ?? [])].sort();
    return codes.map((id) => ({
      id,
      sessionProduct: id === productCode,
      tenants: id === productCode ? tenantIds.map((tid) => ({ id: tid, active: tid === tenant, eligible: true })) : [],
      productEligible: id === productCode ? true : eligibility[id] ?? null,
    }));
  }, [products.data, productCode, tenantIds, tenant, eligibility]);

  async function chooseTenant(next: string) {
    if (next === tenant || busy) return;
    setError('');
    setBusy(next);
    try {
      await switchTenant(next);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : String(cause));
    } finally {
      setBusy('');
    }
  }

  return (
    <Section title={t('Accéder aux produits', 'Access products')} className="access-tree-panel" flush>
      <div style={{ padding: '0 18px 16px' }}>
      {products.loading ? (
        <SkeletonBlock lines={6} />
      ) : products.error ? (
        <Callout tone="danger">{products.error}</Callout>
      ) : (
        <div className="access-tree" role="tree" aria-label={t('Produits et clients', 'Products and clients')}>
          <div className="access-tree-line root" role="treeitem" aria-expanded="true">
            <TreeCheck state="checked" />
            <span className="access-tree-label">{person}</span>
          </div>
          {nodes.map((product, index) => {
            const last = index === nodes.length - 1;
            const pState = productCheckState(product.tenants, product.sessionProduct, product.productEligible);
            const prefix = last ? '└─' : '├─';
            const guide = last ? '   ' : '│  ';
            return (
              <React.Fragment key={product.id}>
                <div className="access-tree-line" role="treeitem" aria-expanded={product.sessionProduct && product.tenants.length > 0}>
                  <span className="access-tree-guide" aria-hidden="true">
                    {prefix}
                  </span>
                  <TreeCheck state={pState} />
                  <span className="access-tree-label">{product.id}</span>
                  {!product.sessionProduct && product.productEligible === false && (
                    <span className="muted access-tree-hint">{t('non éligible', 'not eligible')}</span>
                  )}
                  {!product.sessionProduct && product.productEligible === null && (
                    <span className="muted access-tree-hint">…</span>
                  )}
                </div>
                {product.sessionProduct &&
                  product.tenants.map((row, ti) => {
                    const tenantLast = ti === product.tenants.length - 1;
                    const branch = tenantLast ? '└─' : '├─';
                    return (
                      <div className="access-tree-line tenant" key={row.id} role="treeitem" aria-selected={row.active}>
                        <span className="access-tree-guide" aria-hidden="true">
                          {guide}
                          {branch}
                        </span>
                        <button
                          type="button"
                          className="access-tree-tenant"
                          disabled={busy === row.id}
                          aria-current={row.active ? 'true' : undefined}
                          onClick={() => void chooseTenant(row.id)}
                        >
                          <TreeCheck state={row.active ? 'checked' : 'unchecked'} />
                          <span className="access-tree-label">{row.id}</span>
                        </button>
                      </div>
                    );
                  })}
              </React.Fragment>
            );
          })}
        </div>
      )}
      {error && (
        <Callout tone="danger" className="access-tree-error">
          {error}
        </Callout>
      )}
      <p className="muted form-help">
        {t(
          'Le produit actif est fixé par la passerelle. Choisissez un client du produit courant pour changer de contexte.',
          'The active product is set by the gateway. Pick a client under the current product to change context.',
        )}
      </p>
      </div>
    </Section>
  );
}