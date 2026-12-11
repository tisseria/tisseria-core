'use client';

import * as React from 'react';
import Link from 'next/link';
import { Badge, Callout, Fact, Facts, PageHeader, Section, SkeletonBlock, Table, usePreferences } from '@/src/ui';
import { useConsole } from '@/src/console/context';
import { guides } from '@/src/console/docs';
import { restrictionLabel } from '@/src/console/format';
import { canAdministerGrants } from '@/src/console/iam-journey';
import { fetchProductCatalog } from '@/src/iam/client';
import { LoadError, useResource } from './shared';
import { PermissionTree, catalogWithUnknown } from './permission-tree';

export function AccessScreen() {
  const { t, en } = usePreferences();
  const { token, tenant, productCode, access, can } = useConsole();
  const grantAdmin = canAdministerGrants(can);
  const catalog = useResource(() => fetchProductCatalog(token), [token]);
  const effective = React.useMemo(() => new Set(access?.effectivePermissions ?? []), [access]);
  const restricted = access?.restrictedPermissions ?? [];
  const labels = new Map((catalog.data?.permissions ?? []).map((permission) => [permission.code, permission.label || permission.code]));

  return (
    <>
      <PageHeader
        crumbs={[{ label: t('Accès', 'Access') }, { label: t('Mon accès', 'My access') }]}
        title={t('Mon accès', 'My access')}
        lead={t(
          `Ce que votre session peut faire sur le client ${tenant} pour le produit ${productCode}, après application des rôles et de l’abonnement.`,
          `What your session can do on client ${tenant} for product ${productCode}, after roles and subscription are applied.`,
        )}
        guides={guides(en, 'tokens', 'iam')}
      />
      <div className="stack-md">
        <Section title={t('Contexte de session', 'Session context')}>
          <Facts>
            <Fact label={t('Produit', 'Product')}>{productCode}</Fact>
            <Fact label={t('Client', 'Client')}>{tenant}</Fact>
            {access?.membershipId && <Fact label={t('Adhésion', 'Membership')}>{access.membershipId}</Fact>}
          </Facts>
          <p className="muted form-help">
            {t(
              'Les permissions listées ci-dessous sont effectives pour ce couple produit × client. Elles ne s’appliquent pas automatiquement à un autre produit.',
              'The permissions below are effective for this product × client pair. They do not automatically apply on another product.',
            )}
          </p>
          {grantAdmin && (
            <Callout tone="info">
              {t(
                'L’éligibilité inter-produits est gérée séparément : elle permet seulement d’ouvrir un autre contexte, sans conférer les permissions du produit cible.',
                'Cross-product eligibility is managed separately: it only allows opening another context, without conferring the target product’s permissions.',
              )}{' '}
              <Link className="link-action" href="/product-access">
                {t('Accès aux produits', 'Product access')}
              </Link>
            </Callout>
          )}
        </Section>
        <Section title={t('Rôles', 'Roles')} description={t('Rôles attribués à votre identité sur ce client.', 'Roles assigned to your identity on this client.')}>
          {access?.roles.length ? (
            <span className="chips">
              {access.roles.map((role) => (
                <Badge key={role} outline>
                  {role}
                </Badge>
              ))}
            </span>
          ) : (
            <p className="muted">{t('Aucun rôle.', 'No role.')}</p>
          )}
        </Section>

        {restricted.length > 0 && (
          <Section flush title={t('Permissions restreintes', 'Restricted permissions')} description={t('Attribuées par vos rôles mais bloquées par l’abonnement du client.', 'Granted by your roles but blocked by the client’s subscription.')}>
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

        <Section title={t('Permissions effectives', 'Effective permissions')} description={t('Permissions réellement utilisables, regroupées selon le Security Catalog.', 'Permissions you can actually use, grouped by the Security Catalog.')}>
          {catalog.loading ? (
            <SkeletonBlock />
          ) : catalog.error ? (
            <LoadError message={catalog.error} onRetry={catalog.reload} />
          ) : (
            <PermissionTree permissions={catalogWithUnknown(catalog.data?.permissions ?? [], effective, t('Hors catalogue', 'Not in catalog'))} selected={effective} emptyLabel={t('Aucune permission effective', 'No effective permission')} />
          )}
        </Section>
      </div>
    </>
  );
}
