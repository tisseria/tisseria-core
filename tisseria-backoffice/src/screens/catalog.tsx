'use client';

import * as React from 'react';
import { Fact, Facts, PageHeader, Section, SkeletonBlock, usePreferences } from '@/src/ui';
import { useConsole } from '@/src/console/context';
import { guides } from '@/src/console/docs';
import { fetchProductCatalog } from '@/src/iam/client';
import { LoadError, useResource } from './shared';
import { PermissionTree, buildTree } from './permission-tree';

export function CatalogScreen() {
  const { t, en } = usePreferences();
  const { token, productCode } = useConsole();
  const catalog = useResource(() => fetchProductCatalog(token, productCode), [token, productCode]);
  const permissions = catalog.data?.permissions ?? [];
  const all = React.useMemo(() => new Set(permissions.map((permission) => permission.code)), [permissions]);
  const tree = React.useMemo(() => buildTree(permissions), [permissions]);
  const features = new Set(permissions.map((permission) => permission.commercialFeature).filter(Boolean));

  return (
    <>
      <PageHeader
        crumbs={[{ label: t('Produit', 'Product') }, { label: t('Catalogue de permissions', 'Permission catalog') }]}
        title={t('Catalogue de permissions', 'Permission catalog')}
        lead={t(
          `Permissions déclarées par le produit ${productCode} dans le Security Catalog. Elles servent à composer les rôles ; ce catalogue se modifie dans le dépôt, pas dans la console.`,
          `Permissions declared by product ${productCode} in the Security Catalog. They are used to compose roles; the catalog is changed in the repository, not in the console.`,
        )}
        guides={guides(en, 'catalog', 'addModule', 'registerProduct')}
      />
      {catalog.loading ? (
        <div className="panel">
          <SkeletonBlock lines={5} />
        </div>
      ) : catalog.error ? (
        <LoadError message={catalog.error} onRetry={catalog.reload} />
      ) : (
        <div className="stack-md">
          <Section title={catalog.data?.displayName || productCode}>
            <Facts>
              <Fact label={t('Produit', 'Product')}>
                <span className="mono">{catalog.data?.productCode ?? productCode}</span>
              </Fact>
              <Fact label={t('Version du catalogue', 'Catalog version')}>{catalog.data?.catalogVersion ?? '—'}</Fact>
              <Fact label={t('Modules', 'Modules')}>{tree.length}</Fact>
              <Fact label={t('Permissions', 'Permissions')}>{permissions.length}</Fact>
              {features.size > 0 && <Fact label={t('Fonctions commerciales', 'Commercial features')}>{features.size}</Fact>}
            </Facts>
          </Section>
          <Section title={t('Permissions', 'Permissions')}>
            <PermissionTree permissions={permissions} selected={all} emptyLabel={t('Le catalogue ne déclare aucune permission', 'The catalog declares no permission')} />
          </Section>
        </div>
      )}
    </>
  );
}
