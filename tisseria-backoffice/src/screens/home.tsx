'use client';

import * as React from 'react';
import Link from 'next/link';
import { ArrowRight, Boxes, ExternalLink, KeyRound, ShieldCheck, UserRoundCheck, Users } from 'lucide-react';
import { AccessTree } from '@/src/components/access-tree';
import { Badge, Card, PageHeader, usePreferences } from '@/src/ui';
import { displayName, useConsole } from '@/src/console/context';
import { guides } from '@/src/console/docs';
import { canAdministerGrants } from '@/src/console/iam-journey';
import { perm } from '@/src/console/permissions';
import { listMemberships, listRoles } from '@/src/iam/client';
import { useResource } from './shared';

function QuickLink({
  href,
  icon: Icon,
  label,
  detail,
}: {
  href: string;
  icon: React.ComponentType<{ 'aria-hidden'?: boolean | 'true' }>;
  label: string;
  detail?: string;
}) {
  return (
    <Link className="list-item" href={href}>
      <Icon aria-hidden="true" />
      <span className="grow">
        <strong>{label}</strong>
        {detail && <span className="muted block">{detail}</span>}
      </span>
      <ArrowRight aria-hidden="true" />
    </Link>
  );
}

export function HomeScreen() {
  const { t, en } = usePreferences();
  const { token, tenant, user, access, can } = useConsole();
  const memberships = useResource(() => listMemberships(token, tenant), [token, tenant], can(perm.membershipsRead));
  const roles = useResource(() => listRoles(token, tenant), [token, tenant], can(perm.rolesRead));
  const name = displayName(user);
  const docs = guides(en, 'home', 'iam', 'catalog', 'invalidation');
  const adminGrants = canAdministerGrants(can);
  const active = memberships.data?.filter((item) => item.state === 'ACTIVE').length;

  return (
    <>
      <PageHeader
        crumbs={[]}
        title={name ? t(`Bonjour ${name},`, `Hello ${name},`) : t('Bonjour,', 'Hello,')}
      />
      <AccessTree />
      {(can(perm.membershipsRead) || can(perm.rolesRead) || adminGrants || access) && (
        <Card style={{ marginTop: 16 }} className="panel">
          <h2>{t('Administration', 'Administration')}</h2>
          <div className="list" style={{ marginTop: 8 }}>
            <QuickLink href="/access" icon={UserRoundCheck} label={t('Mon accès', 'My access')} detail={`${access?.effectivePermissions.length ?? 0} ${t('permissions effectives', 'effective permissions')}`} />
            {can(perm.membershipsRead) && (
              <QuickLink
                href="/identities"
                icon={Users}
                label={t('Identités', 'Identities')}
                detail={active !== undefined ? `${active} ${t('actives sur ce client', 'active on this client')}` : undefined}
              />
            )}
            {can(perm.rolesRead) && (
              <QuickLink href="/roles" icon={KeyRound} label={t('Rôles', 'Roles')} detail={roles.data ? `${roles.data.length} ${t('rôles', 'roles')}` : undefined} />
            )}
            {can(perm.rolesRead) && <QuickLink href="/catalog" icon={Boxes} label={t('Catalogue de permissions', 'Permission catalog')} />}
            {adminGrants && <QuickLink href="/product-access" icon={ShieldCheck} label={t('Accès aux produits', 'Product access')} />}
          </div>
          {(access?.restrictedPermissions.length ?? 0) > 0 && (
            <p className="muted" style={{ marginTop: 12 }}>
              <Badge tone="warning">{t(`${access?.restrictedPermissions.length} permission(s) restreinte(s)`, `${access?.restrictedPermissions.length} restricted permission(s)`)}</Badge>
            </p>
          )}
        </Card>
      )}
      {docs.length > 0 && (
        <Card style={{ marginTop: 16 }}>
          <h2>{t('Documentation', 'Documentation')}</h2>
          <div className="list" style={{ marginTop: 6 }}>
            {docs.map((doc) => (
              <a key={doc.href} className="list-item" href={doc.href} target="_blank" rel="noreferrer">
                <span className="grow">{doc.label}</span>
                <ExternalLink aria-hidden="true" />
              </a>
            ))}
          </div>
        </Card>
      )}
    </>
  );
}