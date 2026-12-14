'use client';

import * as React from 'react';
import Link from 'next/link';
import { ArrowRight, Boxes, ExternalLink, KeyRound, ShieldCheck, UserRoundCheck, Users } from 'lucide-react';
import { Badge, usePreferences } from '@/src/ui';
import { displayName, useConsole } from '@/src/console/context';
import { guides } from '@/src/console/docs';
import { canAdministerGrants } from '@/src/console/iam-journey';
import { perm } from '@/src/console/permissions';
import { listMemberships, listRoles } from '@/src/iam/client';
import { useResource } from './shared';

function ActionCard({
  href,
  icon: Icon,
  label,
  detail,
}: {
  href: string;
  icon: React.ComponentType<{ 'aria-hidden'?: boolean | 'true' }>;
  label: string;
  detail: string;
}) {
  return (
    <Link className="iam-card" href={href}>
      <span className="iam-card-icon">
        <Icon aria-hidden="true" />
      </span>
      <span className="iam-card-copy">
        <strong>{label}</strong>
        <span className="muted">{detail}</span>
      </span>
      <ArrowRight aria-hidden="true" />
    </Link>
  );
}

export function HomeScreen() {
  const { t, en } = usePreferences();
  const { token, tenant, user, access, can, productCode } = useConsole();
  const memberships = useResource(() => listMemberships(token, tenant), [token, tenant], can(perm.membershipsRead));
  const roles = useResource(() => listRoles(token, tenant), [token, tenant], can(perm.rolesRead));
  const name = displayName(user);
  const email = user?.email?.trim() || '';
  const greet = name || (email.includes('@') ? email.slice(0, email.indexOf('@')) : email);
  const docs = guides(en, 'home', 'iam', 'catalog', 'invalidation');
  const adminGrants = canAdministerGrants(can);
  const active = memberships.data?.filter((item) => item.state === 'ACTIVE').length;
  const permissions = access?.effectivePermissions.length ?? 0;
  const roleCount = roles.data?.length;
  const hasActions = can(perm.membershipsRead) || can(perm.rolesRead) || adminGrants || access;

  return (
    <section className="iam-home">
      <div className="iam-hero">
        <img className="iam-hero-art" src="/weave.jpg" alt="" />
        <div className="iam-hero-copy">
          <p className="iam-kicker">{t('ESPACE IDENTITÉS', 'IDENTITIES WORKSPACE')}</p>
          <h1>{greet ? t(`Bonjour ${greet}.`, `Hello ${greet}.`) : t('Bonjour.', 'Hello.')}</h1>
          <p className="iam-lead">
            {t(
              'Produits et services Tisseria — IAM, Payment, et les autres. Ce client : ',
              'Tisseria products and services — IAM, Payment, and more. This client: ',
            )}
            <strong>{[productCode, tenant].filter(Boolean).join(' · ') || t('non défini', 'unset')}</strong>
          </p>
        </div>
        <ul className="iam-stats">
          {access && (
            <li>
              <strong>{permissions}</strong>
              <span>{t('permissions effectives', 'effective permissions')}</span>
            </li>
          )}
          {can(perm.membershipsRead) && active !== undefined && (
            <li>
              <strong>{active}</strong>
              <span>{t('identités actives', 'active identities')}</span>
            </li>
          )}
          {can(perm.rolesRead) && roleCount !== undefined && (
            <li>
              <strong>{roleCount}</strong>
              <span>{t('rôles du produit', 'product roles')}</span>
            </li>
          )}
        </ul>
      </div>

      <div className="iam-board">
        {hasActions && (
          <section>
            <h2>{t('Continuer', 'Continue')}</h2>
            <p className="muted">{t('Les gestes du quotidien, à portée de main.', 'Everyday work, close at hand.')}</p>
            <div className="iam-cards">
              <ActionCard
                href="/access"
                icon={UserRoundCheck}
                label={t('Mon accès', 'My access')}
                detail={t(`${permissions} permissions effectives sur ce client.`, `${permissions} effective permissions on this client.`)}
              />
              {can(perm.membershipsRead) && (
                <ActionCard
                  href="/identities"
                  icon={Users}
                  label={t('Identités', 'Identities')}
                  detail={
                    active !== undefined
                      ? t(`${active} collaborateur(s) actifs sur ce client.`, `${active} active collaborator(s) on this client.`)
                      : t('Collaborateurs et états d’accès.', 'Collaborators and access states.')
                  }
                />
              )}
              {can(perm.rolesRead) && (
                <ActionCard
                  href="/roles"
                  icon={KeyRound}
                  label={t('Rôles', 'Roles')}
                  detail={
                    roleCount !== undefined
                      ? t(`${roleCount} rôles définis pour le produit.`, `${roleCount} roles defined for the product.`)
                      : t('Définitions et permissions du produit.', 'Product definitions and permissions.')
                  }
                />
              )}
              {can(perm.rolesRead) && (
                <ActionCard
                  href="/catalog"
                  icon={Boxes}
                  label={t('Catalogue de permissions', 'Permission catalog')}
                  detail={t('Le dictionnaire des permissions du produit.', 'The product’s permission dictionary.')}
                />
              )}
              {adminGrants && (
                <ActionCard
                  href="/product-access"
                  icon={ShieldCheck}
                  label={t('Accès aux produits', 'Product access')}
                  detail={t('Rôles d’un collaborateur par produit et client.', 'A collaborator’s roles per product and client.')}
                />
              )}
            </div>
            {(access?.restrictedPermissions.length ?? 0) > 0 && (
              <p className="iam-restricted">
                <Badge tone="warning">
                  {t(`${access?.restrictedPermissions.length} permission(s) restreinte(s)`, `${access?.restrictedPermissions.length} restricted permission(s)`)}
                </Badge>
              </p>
            )}
          </section>
        )}

        {docs.length > 0 && (
          <section>
            <h2>{t('Documentation', 'Documentation')}</h2>
            <p className="muted">{t('Guides et contrats pour aller plus loin.', 'Guides and contracts when you need more.')}</p>
            <div className="iam-docs">
              {docs.map((doc) => (
                <a key={doc.href} className="iam-doc" href={doc.href} target="_blank" rel="noreferrer">
                  {doc.label}
                  <ExternalLink aria-hidden="true" />
                </a>
              ))}
            </div>
          </section>
        )}
      </div>
    </section>
  );
}
