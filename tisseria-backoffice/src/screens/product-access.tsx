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
import { formatLabel, membershipInitials, stateLabel } from '@/src/console/format';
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
  MenuLabel,
  MenuTrigger,
  Metric,
  Metrics,
  PageHeader,
  PersonCell,
  SkeletonBlock,
  usePreferences,
  useToast,
} from '@/src/ui';
import { LoadError, useResource } from './shared';

function collaboratorDisplayName(member: Membership): string {
  const full = [member.firstName, member.lastName].filter(Boolean).join(' ').trim();
  if (full) return full;
  if (member.username) return member.username;
  if (member.email) return member.email;
  return member.externalId;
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
                <Link href="/iam">{t('Accueil', 'Home')}</Link>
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
          { label: t('Accueil', 'Home'), href: '/iam' },
          { label: t('Accès', 'Access'), href: '/access' },
          { label: title },
        ]}
        title={title}
        lead={t(
          'Accès et rôles de vos collaborateurs, produit par produit.',
          'Collaborator access and roles, product by product.',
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
        <div className="pa-collab-head">
          {selectedMember ? (
            <div className="pa-collab-row">
              {collaborators.length > 1 ? (
                <Menu>
                  <MenuTrigger asChild>
                    <button type="button" className="pa-collab-switch" aria-label={t('Changer de collaborateur', 'Change collaborator')}>
                      <PersonCell
                        initials={membershipInitials(selectedMember)}
                        name={collaboratorDisplayName(selectedMember)}
                        hint={selectedMember.email ?? t('Changer de collaborateur', 'Change collaborator')}
                      />
                      <ChevronDown size={16} aria-hidden="true" />
                    </button>
                  </MenuTrigger>
                  <MenuContent align="start" className="pa-collab-menu">
                    <MenuLabel>{t('Collaborateur', 'Collaborator')}</MenuLabel>
                    {collaborators.map((member) => (
                      <MenuItem
                        key={member.externalId}
                        hint={member.email ?? stateLabel(member.state, t).label}
                        onSelect={() => setSelectedSubject(member.externalId)}
                      >
                        {collaboratorDisplayName(member)}
                        {member.externalId === selectedSubject ? <Check size={14} aria-hidden="true" /> : null}
                      </MenuItem>
                    ))}
                  </MenuContent>
                </Menu>
              ) : (
                <PersonCell
                  initials={membershipInitials(selectedMember)}
                  name={collaboratorDisplayName(selectedMember)}
                  hint={selectedMember.email ?? t('Collaborateur de ce client', 'Collaborator on this customer')}
                />
              )}
              <Badge tone={stateLabel(selectedMember.state, t).tone} dot>
                {stateLabel(selectedMember.state, t).label}
              </Badge>
            </div>
          ) : (
            <span />
          )}
        </div>

        <Metrics>
          <Metric label={t('Produits accessibles', 'Accessible products')}>{summary.accessibleProducts}</Metric>
          <Metric label={t('Clients autorisés', 'Authorized customers')}>{summary.authorizedTenants}</Metric>
          <Metric label={t('Rôles attribués', 'Assigned roles')}>{summary.assignedRoles}</Metric>
        </Metrics>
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
        <div className="pa-product-copy">
          <div className="pa-product-title">{product.displayName}</div>
          <div className="pa-product-sub">
            {product.totalTenantCount === 0
              ? t('Aucun client configuré', 'No customer configured')
              : t(
                  `${product.accessibleTenantCount} sur ${product.totalTenantCount} clients autorisés`,
                  `${product.accessibleTenantCount} of ${product.totalTenantCount} customers authorized`,
                )}
          </div>
        </div>
        <span className={`count${product.accessibleTenantCount > 0 ? ' emphasis' : ''}`}>
          {product.accessibleTenantCount}/{product.totalTenantCount}
        </span>
        <ChevronDown
          size={18}
          className={`pa-product-chev${open ? ' open' : ''}`}
          aria-hidden="true"
        />
      </button>

      {open && (
        <div className="pa-product-body">
          {product.tenants.length === 0 ? (
            <div className="empty-inline">
              <FileText aria-hidden="true" />
              <p className="muted" style={{ margin: 0 }}>
                {t('Aucun client configuré pour ce produit.', 'No customers configured for this product.')}
              </p>
            </div>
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
  const savedRoles = row.roles.join('\u0000');
  const [draftEnabled, setDraftEnabled] = React.useState(row.enabled);
  const [draftRoles, setDraftRoles] = React.useState(row.roles);
  React.useEffect(() => {
    setDraftEnabled(row.enabled);
    setDraftRoles(savedRoles ? savedRoles.split('\u0000') : []);
  }, [row.enabled, savedRoles]);

  const remainingRoles = product.availableRoles.filter((role) => !draftRoles.includes(role.code));
  const tenantDisplay = formatLabel(row.tenantId);
  const sameRoles = draftRoles.length === row.roles.length && draftRoles.every((code) => row.roles.includes(code));
  const dirty = draftEnabled !== row.enabled || !sameRoles;
  const missingRole = draftEnabled && draftRoles.length === 0;
  const canCommit = dirty && !missingRole;
  const commitLabel = !draftEnabled ? t('Retirer', 'Remove') : row.enabled ? t('Valider', 'Confirm') : t('Ajouter', 'Add');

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
          className={`pa-toggle${draftEnabled ? ' on' : ''}`}
          aria-pressed={draftEnabled}
          aria-label={
            draftEnabled
              ? t(`Retirer l’accès à ${tenantDisplay}`, `Revoke access to ${tenantDisplay}`)
              : t(`Préparer l’accès à ${tenantDisplay}`, `Prepare access to ${tenantDisplay}`)
          }
          disabled={busy}
          onClick={() => setDraftEnabled((current) => !current)}
        >
          {draftEnabled && <Check size={14} strokeWidth={2.5} aria-hidden="true" />}
        </button>
      </td>
      <td>
        {draftEnabled ? (
          <div className="pa-roles-cell">
            {draftRoles.map((code) => {
              const label = roleLabelByCode.get(code) ?? code;
              return (
                <span key={code} className="pa-role-chip">
                  <span>{label}</span>
                  <button
                    type="button"
                    className="pa-role-remove"
                    disabled={busy}
                    aria-label={t(`Retirer le rôle ${label}`, `Remove role ${label}`)}
                    onClick={() => setDraftRoles((current) => current.filter((item) => item !== code))}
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
                      onSelect={() => setDraftRoles((current) => [...current, role.code])}
                    >
                      {role.name}
                    </MenuItem>
                  ))}
                </MenuContent>
              </Menu>
            )}
            {(dirty || missingRole) && (
              <button
                type="button"
                className="pa-commit"
                disabled={busy || !canCommit}
                onClick={() => onUpdate(row.tenantId, true, draftRoles)}
              >
                {commitLabel}
              </button>
            )}
            {missingRole && <span className="pa-no-access">{t('Au moins un rôle.', 'At least one role.')}</span>}
          </div>
        ) : (
          <div className="pa-roles-cell">
            <span className="pa-no-access">{t('Aucun accès', 'No access')}</span>
            {row.enabled && (
              <button
                type="button"
                className="pa-commit"
                disabled={busy || !canCommit}
                onClick={() => onUpdate(row.tenantId, false, [])}
              >
                {commitLabel}
              </button>
            )}
          </div>
        )}
      </td>
    </tr>
  );
}
