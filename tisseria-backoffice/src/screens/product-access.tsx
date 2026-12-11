'use client';

import * as React from 'react';
import Link from 'next/link';
import {
  Building2,
  Check,
  ChevronDown,
  FileText,
  Layers,
  Plus,
  ShieldCheck,
  X,
} from 'lucide-react';
import { useConsole } from '@/src/console/context';
import { canAdministerGrants } from '@/src/console/iam-journey';
import { perm } from '@/src/console/permissions';
import {
  getCollaboratorProductAccess,
  listMemberships,
  updateCollaboratorTenantAccess,
  type CollaboratorProductAccess,
  type CollaboratorProductEntry,
  type CollaboratorTenantAccess,
  type Membership,
} from '@/src/iam/client';
import {
  Badge,
  Button,
  Callout,
  EmptyState,
  Menu,
  MenuContent,
  MenuItem,
  MenuTrigger,
  PageHeader,
  SkeletonBlock,
  usePreferences,
  useToast,
} from '@/src/ui';
import { stateLabel } from '@/src/console/format';
import { LoadError, useResource } from './shared';

function collaboratorDisplayName(member: Membership): string {
  const full = [member.firstName, member.lastName].filter(Boolean).join(' ').trim();
  if (full) return full;
  if (member.username) return member.username;
  if (member.email) return member.email;
  return member.externalId;
}

function collaboratorInitials(member: Membership): string {
  const parts = [member.firstName, member.lastName].filter(Boolean).map((s) => s!.trim());
  if (parts.length >= 2) return `${parts[0][0]}${parts[1][0]}`.toUpperCase();
  const label = collaboratorDisplayName(member);
  const words = label.split(/\s+/).filter(Boolean);
  if (words.length >= 2) return `${words[0][0]}${words[1][0]}`.toUpperCase();
  return label.slice(0, 2).toUpperCase();
}

function formatTenantName(tenantId: string): string {
  return tenantId
    .split(/[-_]+/)
    .filter(Boolean)
    .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
    .join(' ');
}

function ProductIcon({ productId }: { productId: string }) {
  if (productId === 'escalia') return <Building2 size={20} strokeWidth={1.75} />;
  if (productId === 'docflow') return <FileText size={20} strokeWidth={1.75} />;
  return <Layers size={20} strokeWidth={1.75} />;
}

export function ProductAccessScreen() {
  const { t } = usePreferences();
  const { token, tenant, productCode, can } = useConsole();
  const title = t('Accès aux produits', 'Product access');

  if (!canAdministerGrants(can)) {
    return (
      <div className="panel">
        <EmptyState
          icon={ShieldCheck}
          title={title}
          actions={
            <>
              <Button asChild variant="outline">
                <Link href="/access">{t('Voir mon accès', 'View my access')}</Link>
              </Button>
              <Button asChild variant="outline">
                <Link href="/iam">{t('Accueil IAM', 'IAM home')}</Link>
              </Button>
            </>
          }
        >
          {t(
            'Cet écran requiert cross-product-tenant-grants-manage ou cross-product-global-grants-manage sur le client courant.',
            'This screen requires cross-product-tenant-grants-manage or cross-product-global-grants-manage on the current client.',
          )}
        </EmptyState>
      </div>
    );
  }

  return (
    <>
      <PageHeader
        crumbs={[
          { label: 'IAM', href: '/iam' },
          { label: t('Accès', 'Access'), href: '/access' },
          { label: title },
        ]}
        title={title}
        lead={t(
          'Administrez les accès et les rôles de vos collaborateurs.',
          'Manage your collaborators’ product access and contextual roles.',
        )}
      />
      <CollaboratorAccessWorkspace key={JSON.stringify([token, tenant, productCode])} />
    </>
  );
}

function CollaboratorAccessWorkspace() {
  const { t, en } = usePreferences();
  const { token, tenant, can, failure } = useConsole();
  const toast = useToast();
  const canReadMemberships = can(perm.membershipsRead);

  const memberships = useResource(
    () => listMemberships(token, tenant),
    [token, tenant],
    canReadMemberships,
  );

  const collaborators = React.useMemo(() => {
    const seen = new Map<string, Membership>();
    for (const member of memberships.data ?? []) {
      if (!member.externalId) continue;
      if (!seen.has(member.externalId)) seen.set(member.externalId, member);
    }
    return [...seen.values()].sort((a, b) =>
      collaboratorDisplayName(a).localeCompare(collaboratorDisplayName(b), en ? 'en' : 'fr'),
    );
  }, [memberships.data, en]);

  const [selectedSubject, setSelectedSubject] = React.useState('');

  React.useEffect(() => {
    if (collaborators.length === 0) return;
    if (!selectedSubject || !collaborators.some((c) => c.externalId === selectedSubject)) {
      setSelectedSubject(collaborators[0].externalId);
    }
  }, [collaborators, selectedSubject]);

  const selectedMember = React.useMemo(
    () => collaborators.find((c) => c.externalId === selectedSubject) ?? null,
    [collaborators, selectedSubject],
  );

  const accessResource = useResource(
    () => getCollaboratorProductAccess(token, tenant, selectedSubject),
    [token, tenant, selectedSubject],
    Boolean(selectedSubject),
  );

  const [matrix, setMatrix] = React.useState<CollaboratorProductAccess | null>(null);
  const [busyKey, setBusyKey] = React.useState<string | null>(null);
  const [expanded, setExpanded] = React.useState<Record<string, boolean>>({});

  React.useEffect(() => {
    setMatrix(accessResource.data ?? null);
  }, [accessResource.data]);

  React.useEffect(() => {
    if (!matrix) return;
    setExpanded((prev) => {
      const next = { ...prev };
      for (const product of matrix.products) {
        if (next[product.productId] === undefined) next[product.productId] = true;
      }
      return next;
    });
  }, [matrix]);

  async function applyChange(
    targetProductId: string,
    targetTenantId: string,
    enabled: boolean,
    roles: string[],
  ) {
    if (!selectedSubject) return;
    const key = `${targetProductId}:${targetTenantId}`;
    setBusyKey(key);
    try {
      const updated = await updateCollaboratorTenantAccess(
        token,
        tenant,
        selectedSubject,
        targetProductId,
        targetTenantId,
        { enabled, roles },
      );
      setMatrix(updated);
    } catch (cause) {
      toast('danger', failure(cause));
    } finally {
      setBusyKey(null);
    }
  }

  if (!canReadMemberships) {
    return (
      <Callout tone="warning" title={t('Liste des collaborateurs indisponible', 'Collaborator list unavailable')}>
        {t(
          'La permission memberships-read est nécessaire pour sélectionner un collaborateur.',
          'The memberships-read permission is required to select a collaborator.',
        )}
      </Callout>
    );
  }

  if (memberships.loading) {
    return (
      <div className="panel">
        <SkeletonBlock />
      </div>
    );
  }

  if (memberships.error) {
    return <LoadError message={memberships.error} onRetry={memberships.reload} />;
  }

  if (collaborators.length === 0) {
    return (
      <div className="panel">
        <EmptyState
          icon={ShieldCheck}
          title={t('Aucun collaborateur', 'No collaborators')}
          actions={
            <Button asChild variant="outline">
              <Link href="/identities">{t('Gérer les utilisateurs', 'Manage users')}</Link>
            </Button>
          }
        >
          {t(
            'Ajoutez un collaborateur sur ce client pour administrer ses accès aux produits.',
            'Add a collaborator on this customer to manage their product access.',
          )}
        </EmptyState>
      </div>
    );
  }

  const summary = matrix?.summary ?? {
    accessibleProducts: 0,
    authorizedTenants: 0,
    assignedRoles: 0,
  };

  return (
    <div className="pa-stack">
      <section className="panel pa-collab-card" aria-label={t('Collaborateur', 'Collaborator')}>
        <div>
          <label className="pa-collab-label" htmlFor="pa-collaborator-select">
            {t('Collaborateur', 'Collaborator')}
          </label>
          <select
            id="pa-collaborator-select"
            className="pa-collab-select"
            value={selectedSubject}
            onChange={(event) => setSelectedSubject(event.target.value)}
          >
            {collaborators.map((member) => (
              <option key={member.externalId} value={member.externalId}>
                {collaboratorDisplayName(member)}
              </option>
            ))}
          </select>
        </div>

        {selectedMember && (
          <div className="pa-collab-row">
            <span className="pa-avatar" aria-hidden="true">
              {collaboratorInitials(selectedMember)}
            </span>
            <div className="pa-collab-meta">
              <div className="pa-collab-name">{collaboratorDisplayName(selectedMember)}</div>
              <div className="pa-collab-sub">
                {selectedMember.email ?? t('Collaborateur Tisseria', 'Tisseria collaborator')}
              </div>
            </div>
            {(() => {
              const badge = stateLabel(selectedMember.state, t);
              return <Badge tone={badge.tone}>{badge.label}</Badge>;
            })()}
          </div>
        )}

        <div className="pa-kpis">
          <div>
            <div className="pa-kpi-label">{t('Produits accessibles', 'Accessible products')}</div>
            <div className="pa-kpi-value">{summary.accessibleProducts}</div>
          </div>
          <div>
            <div className="pa-kpi-label">{t('Clients autorisés', 'Authorized customers')}</div>
            <div className="pa-kpi-value">{summary.authorizedTenants}</div>
          </div>
          <div>
            <div className="pa-kpi-label">{t('Rôles attribués', 'Assigned roles')}</div>
            <div className="pa-kpi-value">{summary.assignedRoles}</div>
          </div>
        </div>
      </section>

      {accessResource.loading && !matrix ? (
        <div className="panel">
          <SkeletonBlock />
        </div>
      ) : accessResource.error && !matrix ? (
        <LoadError message={accessResource.error} onRetry={accessResource.reload} />
      ) : (
        matrix?.products.map((product) => (
          <ProductAccessCard
            key={product.productId}
            product={product}
            open={expanded[product.productId] ?? true}
            onToggleOpen={() =>
              setExpanded((prev) => ({ ...prev, [product.productId]: !(prev[product.productId] ?? true) }))
            }
            busyKey={busyKey}
            onUpdate={(tenantId, enabled, roles) => applyChange(product.productId, tenantId, enabled, roles)}
          />
        ))
      )}
    </div>
  );
}

function ProductAccessCard({
  product,
  open,
  onToggleOpen,
  busyKey,
  onUpdate,
}: {
  product: CollaboratorProductEntry;
  open: boolean;
  onToggleOpen: () => void;
  busyKey: string | null;
  onUpdate: (tenantId: string, enabled: boolean, roles: string[]) => void;
}) {
  const { t } = usePreferences();
  const roleLabelByCode = React.useMemo(
    () => new Map(product.availableRoles.map((r) => [r.code, r.name])),
    [product.availableRoles],
  );

  return (
    <section className="panel pa-product">
      <button
        type="button"
        className="pa-product-head"
        aria-expanded={open}
        onClick={onToggleOpen}
      >
        <span className="pa-product-icon" aria-hidden="true">
          <ProductIcon productId={product.productId} />
        </span>
        <div>
          <div className="pa-product-title">{product.displayName}</div>
          <div className="pa-product-sub">
            {t(
              `${product.accessibleTenantCount} sur ${product.totalTenantCount} clients autorisés`,
              `${product.accessibleTenantCount} of ${product.totalTenantCount} customers authorized`,
            )}
          </div>
        </div>
        <ChevronDown
          size={18}
          className={`pa-product-chev${open ? ' open' : ''}`}
          aria-hidden="true"
        />
      </button>

      {open && (
        <div className="pa-product-body">
          {product.tenants.length === 0 ? (
            <p className="muted" style={{ padding: '12px 8px', margin: 0 }}>
              {t('Aucun client configuré pour ce produit.', 'No customers configured for this product.')}
            </p>
          ) : (
            <div className="tablewrap">
              <table className="pa-table">
                <thead>
                  <tr>
                    <th style={{ width: '36%' }}>{t('Client / Entreprise', 'Customer / Company')}</th>
                    <th style={{ width: '16%' }}>{t('Accès', 'Access')}</th>
                    <th>{t('Rôles attribués', 'Assigned roles')}</th>
                  </tr>
                </thead>
                <tbody>
                  {product.tenants.map((row) => (
                    <TenantAccessRow
                      key={row.tenantId}
                      product={product}
                      row={row}
                      roleLabelByCode={roleLabelByCode}
                      busy={busyKey === `${product.productId}:${row.tenantId}`}
                      onUpdate={onUpdate}
                    />
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </section>
  );
}

function TenantAccessRow({
  product,
  row,
  roleLabelByCode,
  busy,
  onUpdate,
}: {
  product: CollaboratorProductEntry;
  row: CollaboratorTenantAccess;
  roleLabelByCode: Map<string, string>;
  busy: boolean;
  onUpdate: (tenantId: string, enabled: boolean, roles: string[]) => void;
}) {
  const { t } = usePreferences();
  const remainingRoles = product.availableRoles.filter((r) => !row.roles.includes(r.code));
  const tenantDisplay = formatTenantName(row.tenantId);

  return (
    <tr>
      <td>
        <span className="pa-tenant-cell">
          <Building2 size={15} className="pa-tenant-icon" aria-hidden="true" />
          <span>{tenantDisplay}</span>
        </span>
      </td>
      <td>
        <button
          type="button"
          className={`pa-toggle${row.enabled ? ' on' : ''}`}
          aria-pressed={row.enabled}
          aria-label={
            row.enabled
              ? t(`Retirer l’accès à ${tenantDisplay}`, `Revoke access to ${tenantDisplay}`)
              : t(`Autoriser l’accès à ${tenantDisplay}`, `Grant access to ${tenantDisplay}`)
          }
          disabled={busy}
          onClick={() => onUpdate(row.tenantId, !row.enabled, row.enabled ? [] : row.roles)}
        >
          {row.enabled && <Check size={14} strokeWidth={2.5} aria-hidden="true" />}
        </button>
      </td>
      <td>
        {row.enabled ? (
          <div className="pa-roles-cell">
            {row.roles.map((code) => {
              const label = roleLabelByCode.get(code) ?? code;
              return (
                <span key={code} className="pa-role-chip">
                  <span>{label}</span>
                  <button
                    type="button"
                    className="pa-role-remove"
                    disabled={busy}
                    aria-label={t(`Retirer le rôle ${label}`, `Remove role ${label}`)}
                    onClick={() =>
                      onUpdate(
                        row.tenantId,
                        true,
                        row.roles.filter((item) => item !== code),
                      )
                    }
                  >
                    <X size={12} strokeWidth={2.25} aria-hidden="true" />
                  </button>
                </span>
              );
            })}

            {remainingRoles.length > 0 && (
              <Menu>
                <MenuTrigger asChild>
                  <button
                    type="button"
                    className="pa-role-add"
                    disabled={busy}
                    aria-label={t(`Ajouter un rôle sur ${tenantDisplay}`, `Add a role on ${tenantDisplay}`)}
                  >
                    <Plus size={13} strokeWidth={2.25} aria-hidden="true" />
                    <span>{t('Rôle', 'Role')}</span>
                  </button>
                </MenuTrigger>
                <MenuContent align="start">
                  {remainingRoles.map((role) => (
                    <MenuItem
                      key={role.code}
                      onSelect={() => onUpdate(row.tenantId, true, [...row.roles, role.code])}
                    >
                      {role.name}
                    </MenuItem>
                  ))}
                </MenuContent>
              </Menu>
            )}
          </div>
        ) : (
          <span className="pa-no-access">{t('Aucun accès', 'No access')}</span>
        )}
      </td>
    </tr>
  );
}
