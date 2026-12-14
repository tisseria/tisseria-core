'use client';

import * as React from 'react';
import Link from 'next/link';
import {
  Badge,
  Callout,
  IdCopy,
  Metric,
  Metrics,
  PageHeader,
  Section,
  SkeletonBlock,
  Table,
  usePreferences,
} from '@/src/ui';
import { useConsole } from '@/src/console/context';
import { guides } from '@/src/console/docs';
import { formatLabel, restrictionLabel } from '@/src/console/format';
import { canAdministerGrants } from '@/src/console/iam-journey';
import { fetchProductCatalog } from '@/src/iam/client';
import { LoadError, useResource } from './shared';
import { PermissionTree, catalogWithUnknown } from './permission-tree';

export function AccessScreen() {
  const { t, en } = usePreferences();
  const { token, tenant, productCode, access, can } = useConsole();
  const grantAdmin = canAdministerGrants(can);
  const catalog = useResource(() => fetchProductCatalog(token, productCode), [token, productCode]);
  const effective = React.useMemo(() => new Set(access?.effectivePermissions ?? []), [access]);
  const restricted = access?.restrictedPermissions ?? [];
  const labels = new Map((catalog.data?.permissions ?? []).map((permission) => [permission.code, permission.label || permission.code]));
  const roles = access?.roles ?? [];

  return (
    <>
      <PageHeader
        crumbs={[{ label: t('Accès', 'Access') }, { label: t('Mon accès', 'My access') }]}
        title={t('Mon accès', 'My access')}
        lead={t(
          `Ce que votre session peut faire sur ${formatLabel(tenant)} pour ${formatLabel(productCode)}, après rôles et abonnement.`,
          `What your session can do on ${formatLabel(tenant)} for ${formatLabel(productCode)}, after roles and subscription.`,
        )}
        guides={guides(en, 'tokens', 'iam')}
      />
      <div className="stack-md">
        <Metrics>
          <Metric label={t('Produit', 'Product')} text>
            {formatLabel(productCode)}
          </Metric>
          <Metric
            label={t('Client', 'Client')}
            text
            hint={
              access?.membershipId ? (
                <IdCopy value={access.membershipId} label={t('Copier l’adhésion', 'Copy membership')} />
              ) : undefined
            }
          >
            {formatLabel(tenant)}
          </Metric>
          <Metric label={t('Rôles', 'Roles')}>{roles.length}</Metric>
          <Metric
            label={t('Permissions', 'Permissions')}
            hint={
              restricted.length > 0
                ? t(`${restricted.length} restreinte(s)`, `${restricted.length} restricted`)
                : t('Effectives sur ce couple', 'Effective on this pair')
            }
          >
            {effective.size}
          </Metric>
        </Metrics>

        {grantAdmin && (
          <Callout tone="info">
            {t(
              'L’éligibilité inter-produits ouvre un autre contexte, sans transférer les permissions du produit cible.',
              'Cross-product eligibility opens another context, without transferring the target product’s permissions.',
            )}{' '}
            <Link className="link-action" href="/product-access">
              {t('Accès aux produits', 'Product access')}
            </Link>
          </Callout>
        )}

        <section className="panel panel-compact" aria-labelledby="access-roles">
          <div className="section-inline">
            <h2 id="access-roles">{t('Rôles attribués', 'Assigned roles')}</h2>
            {roles.length ? (
              <span className="chips">
                {roles.map((role) => (
                  <span key={role} className="chip-role">
                    {role}
                  </span>
                ))}
              </span>
            ) : (
              <p className="muted" style={{ margin: 0 }}>
                {t('Aucun rôle sur ce client.', 'No role on this client.')}
              </p>
            )}
          </div>
        </section>

        {restricted.length > 0 && (
          <Section
            flush
            title={t('Permissions restreintes', 'Restricted permissions')}
            description={t('Attribuées par vos rôles mais bloquées par l’abonnement du client.', 'Granted by your roles but blocked by the client’s subscription.')}
          >
            <Table label={t('Permissions restreintes', 'Restricted permissions')}>
              <thead>
                <tr>
                  <th>{t('Permission', 'Permission')}</th>
                  <th>{t('Raison', 'Reason')}</th>
                </tr>
              </thead>
              <tbody>
                {restricted.map((item) => (
                  <tr key={item.permission}>
                    <td>
                      <span className="cell-stack">
                        <span>{labels.get(item.permission) ?? item.permission}</span>
                        <code className="muted">{item.permission}</code>
                      </span>
                    </td>
                    <td>
                      <Badge tone="warning">{restrictionLabel(item.reason, t)}</Badge>
                    </td>
                  </tr>
                ))}
              </tbody>
            </Table>
          </Section>
        )}

        <Section
          title={t('Permissions effectives', 'Effective permissions')}
          description={t('Utilisables sur ce couple produit × client, regroupées selon le Security Catalog.', 'Usable on this product × client pair, grouped by the Security Catalog.')}
        >
          {catalog.loading ? (
            <SkeletonBlock />
          ) : catalog.error ? (
            <LoadError message={catalog.error} onRetry={catalog.reload} />
          ) : (
            <PermissionTree
              permissions={catalogWithUnknown(catalog.data?.permissions ?? [], effective, t('Hors catalogue', 'Not in catalog'))}
              selected={effective}
              emptyLabel={t('Aucune permission effective', 'No effective permission')}
            />
          )}
        </Section>
      </div>
    </>
  );
}
