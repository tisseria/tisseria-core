'use client';

import * as React from 'react';
import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { ArrowDownUp, Ban, Eye, KeyRound, Play, Plus, ShieldCheck, UserMinus, Users } from 'lucide-react';
import {
  Badge,
  Button,
  Callout,
  ConfirmDialog,
  CopyButton,
  IdCopy,
  EmptyState,
  Fact,
  Facts,
  FormActions,
  FormField,
  InfoTip,
  Input,
  Tooltip,
  MenuItem,
  MenuSeparator,
  Metric,
  Metrics,
  Modal,
  PageHeader,
  PersonCell,
  RowActions,
  SearchInput,
  Section,
  Segmented,
  Select,
  SkeletonBlock,
  SkeletonRows,
  Table,
  TablePagination,
  Tabs,
  usePagination,
  usePreferences,
  useToast,
} from '@/src/ui';
import { useConsole } from '@/src/console/context';
import { guides } from '@/src/console/docs';
import { canAdministerGrants } from '@/src/console/iam-journey';
import {
  emailVerifiedLabel,
  formatCompactDateTime,
  formatDateTime,
  formatLabel,
  emailFieldError,
  formatPhone,
  normalizePhone,
  phoneFieldError,
  phoneInputValue,
  revealError,
  phoneVerifiedLabel,
  membershipDisplayName,
  membershipInitials,
  membershipLegalName,
  membershipSortKey,
  originHelpItems,
  originLabel,
  stateHelpItems,
  roleNames,
  stateLabel,
  type MembershipState,
} from '@/src/console/format';
import { notificationsEnabled, perm } from '@/src/console/permissions';
import {
  createCollaborator,
  fetchProductCatalog,
  getMembership,
  getRole,
  listMembershipSeats,
  listMemberships,
  listRegisteredProducts,
  listRoles,
  listTargetProductRoles,
  membershipAction,
  replaceMembershipRoles,
  updateCollaboratorTenantAccess,
  updateMembershipProfile,
  type Membership,
  type PersonSeats,
  type ProductRoleSummary,
} from '@/src/iam/client';
import { LoadError, Restricted, deniedHint, useResource } from './shared';
import { PermissionTree, catalogWithUnknown } from './permission-tree';

type T = (fr: string, en: string) => string;
type Pending = { kind: 'suspend' | 'activate' | 'remove' | 'roles'; membership: Membership } | null;

function useRoleDirectory() {
  const { token, tenant, can } = useConsole();
  const allowed = can(perm.rolesRead);
  const roles = useResource(() => listRoles(token, tenant), [token, tenant], allowed);
  const names = React.useMemo(() => new Map((roles.data ?? []).map((role) => [role.code, role.name])), [roles.data]);
  return { allowed, roles: roles.data ?? [], names, loading: roles.loading };
}


function identityGuides(en: boolean) {
  return guides(en, 'iam', 'tokens', 'invalidation');
}

function FieldHint({ label, tip, children }: { label: string; tip: string; children: React.ReactNode }) {
  return (
    <span className="fact-label">
      {label}
      <InfoTip label={tip}>
        <div className="origin-help">{children}</div>
      </InfoTip>
    </span>
  );
}

function personName(membership: Membership, t: T): string {
  return membershipLegalName(membership) || membershipDisplayName(membership) || t('cette personne', 'this person');
}

function roleChangeSummary(membership: Membership, selected: string[], roles: ProductRoleSummary[], t: T): string {
  const label = (code: string) => roles.find((role) => role.code === code)?.name ?? code;
  const added = selected.filter((code) => !membership.roles.includes(code)).map(label);
  const removed = membership.roles.filter((code) => !selected.includes(code)).map(label);
  return [
    added.length ? t(`Ajoute ${added.join(', ')}.`, `Adds ${added.join(', ')}.`) : '',
    removed.length ? t(`Retire ${removed.join(', ')}.`, `Removes ${removed.join(', ')}.`) : '',
    t('Les sessions de ce siège sont invalidées.', 'Sessions for this seat are invalidated.'),
  ]
    .filter(Boolean)
    .join(' ');
}

/** Confirmations and role editing shared by the list and the detail page. */
function MembershipDialogs({
  pending,
  onClose,
  onUpdated,
  roles,
}: {
  pending: Pending;
  onClose: () => void;
  onUpdated: (membership: Membership) => void;
  roles: ProductRoleSummary[];
}) {
  const { t } = usePreferences();
  const { token, tenant, failure } = useConsole();
  const toast = useToast();
  const [busy, setBusy] = React.useState(false);
  const [selected, setSelected] = React.useState<string[]>([]);
  const [rolesAttempted, setRolesAttempted] = React.useState(false);

  React.useEffect(() => {
    if (pending?.kind === 'roles') {
      setSelected(pending.membership.roles);
      setRolesAttempted(false);
    }
  }, [pending]);

  const run = async (action: () => Promise<Membership>, success: string) => {
    setBusy(true);
    try {
      onUpdated(await action());
      toast('success', success);
      onClose();
    } catch (cause) {
      const message = failure(cause);
      if (message) toast('danger', message);
    } finally {
      setBusy(false);
    }
  };

  const membership = pending?.membership;
  const person = membership ? personName(membership, t) : '';

  return (
    <>
      <ConfirmDialog
        open={pending?.kind === 'suspend'}
        onOpenChange={(open) => !open && onClose()}
        title={t(`Suspendre l’accès de ${person} ?`, `Suspend access for ${person}?`)}
        description={t(
          `${person} ne pourra plus utiliser le produit sur ce client tant que l’accès n’est pas réactivé. Les rôles sont conservés.`,
          `${person} will no longer be able to use the product on this client until access is reactivated. Roles are kept.`,
        )}
        confirmLabel={t('Suspendre', 'Suspend')}
        danger
        busy={busy}
        onConfirm={() => membership && void run(() => membershipAction(token, tenant, membership.membershipId, 'suspend'), t('Accès suspendu.', 'Access suspended.'))}
      />
      <ConfirmDialog
        open={pending?.kind === 'activate'}
        onOpenChange={(open) => !open && onClose()}
        title={t(`Réactiver l’accès de ${person} ?`, `Reactivate access for ${person}?`)}
        description={t(`${person} retrouve l’accès avec les rôles actuels.`, `${person} regains access with the current roles.`)}
        confirmLabel={t('Réactiver', 'Reactivate')}
        busy={busy}
        onConfirm={() => membership && void run(() => membershipAction(token, tenant, membership.membershipId, 'activate'), t('Accès réactivé.', 'Access reactivated.'))}
      />
      <ConfirmDialog
        open={pending?.kind === 'remove'}
        onOpenChange={(open) => !open && onClose()}
        title={t(`Retirer ${person} de ce client ?`, `Remove ${person} from this client?`)}
        description={t(
          `Le siège de ${person} sur le client ${tenant} est retiré pour ce produit. Les autres produits ne changent pas. Cette action ne peut pas être annulée. Le dernier propriétaire actif ne peut pas être retiré.`,
          `The seat of ${person} on client ${tenant} is removed for this product. Other products stay unchanged. This cannot be undone. The last active owner cannot be removed.`,
        )}
        confirmLabel={t('Retirer', 'Remove')}
        danger
        busy={busy}
        onConfirm={() => membership && void run(() => membershipAction(token, tenant, membership.membershipId, 'remove'), t('Identité retirée du client.', 'Identity removed from the client.'))}
      />
      <Modal
        open={pending?.kind === 'roles'}
        onOpenChange={(open) => !open && onClose()}
        title={t(`Modifier les rôles de ${person}`, `Edit roles for ${person}`)}
        description={membership ? roleChangeSummary(membership, selected, roles, t) : ''}
        footer={
          <>
            <Button variant="outline" onClick={onClose}>
              {t('Annuler', 'Cancel')}
            </Button>
            <Button
              disabled={busy}
              onClick={() => {
                if (selected.length === 0) {
                  setRolesAttempted(true);
                  return;
                }
                if (membership) void run(() => replaceMembershipRoles(token, tenant, membership.membershipId, selected), t('Rôles mis à jour.', 'Roles updated.'));
              }}
            >
              {t('Enregistrer', 'Save')}
            </Button>
          </>
        }
      >
        <RoleChoices roles={roles} selected={selected} onChange={setSelected} />
        {rolesAttempted && selected.length === 0 && (
          <p className="form-error" role="alert">
            {t('Choisissez au moins un rôle.', 'Choose at least one role.')}
          </p>
        )}
      </Modal>
    </>
  );
}

function RoleChoices({ roles, selected, onChange }: { roles: ProductRoleSummary[]; selected: string[]; onChange: (next: string[]) => void }) {
  const { t } = usePreferences();
  if (roles.length === 0) return <p className="muted">{t('Aucun rôle défini pour ce produit.', 'No role is defined for this product.')}</p>;
  return (
    <fieldset className="choices" style={{ border: 0, padding: 0, margin: 0 }}>
      <legend className="sr-only">{t('Rôles', 'Roles')}</legend>
      {roles.map((role) => (
        <label className="choice" key={role.code}>
          <input
            type="checkbox"
            checked={selected.includes(role.code)}
            onChange={(event) => onChange(event.target.checked ? [...selected, role.code] : selected.filter((code) => code !== role.code))}
          />
          <span className="choice-body">
            <span className="choice-title">{role.name}</span>
            <span className="muted" style={{ fontSize: 12 }}>
              {role.description || role.code} · {t(`${role.permissionCount} permission(s)`, `${role.permissionCount} permission(s)`)}
            </span>
          </span>
        </label>
      ))}
    </fieldset>
  );
}

function ActionItems({ membership, onRequest, t }: { membership: Membership; onRequest: (pending: Pending) => void; t: T }) {
  const { can } = useConsole();
  const directory = can(perm.rolesRead);
  const canRoles = can(perm.membershipRolesEdit) && directory;
  const suspended = membership.state === 'SUSPENDED';
  const canState = can(suspended ? perm.membershipsActivate : perm.membershipsSuspend);
  return (
    <>
      <MenuItem asChild icon={Eye}>
        <Link href={`/identities/${encodeURIComponent(membership.membershipId)}`}>{t('Voir le détail', 'View details')}</Link>
      </MenuItem>
      <MenuItem
        icon={KeyRound}
        disabled={!canRoles}
        hint={deniedHint(canRoles, can(perm.membershipRolesEdit) ? perm.rolesRead : perm.membershipRolesEdit, t)}
        onSelect={() => onRequest({ kind: 'roles', membership })}
      >
        {t('Modifier les rôles', 'Edit roles')}
      </MenuItem>
      <MenuItem
        icon={suspended ? Play : Ban}
        disabled={!canState}
        hint={deniedHint(canState, suspended ? perm.membershipsActivate : perm.membershipsSuspend, t)}
        onSelect={() => onRequest({ kind: suspended ? 'activate' : 'suspend', membership })}
      >
        {suspended ? t('Réactiver', 'Reactivate') : t('Suspendre', 'Suspend')}
      </MenuItem>
      <MenuSeparator />
      <MenuItem
        icon={UserMinus}
        danger
        disabled={!can(perm.membershipsRemove)}
        hint={deniedHint(can(perm.membershipsRemove), perm.membershipsRemove, t)}
        onSelect={() => onRequest({ kind: 'remove', membership })}
      >
        {t('Retirer du client', 'Remove from client')}
      </MenuItem>
    </>
  );
}

export function IdentitiesScreen() {
  const { t, en } = usePreferences();
  const { token, tenant, productCode, user, can } = useConsole();
  const allowed = can(perm.membershipsRead);
  const memberships = useResource(() => listMemberships(token, tenant), [token, tenant, productCode], allowed);
  const directory = useRoleDirectory();
  const [query, setQuery] = React.useState('');
  const [status, setStatus] = React.useState<'all' | MembershipState>('all');
  const [role, setRole] = React.useState('');
  const [sort, setSort] = React.useState<{ key: 'identity' | 'state'; asc: boolean }>({ key: 'identity', asc: true });
  const [pending, setPending] = React.useState<Pending>(null);

  const all = React.useMemo(() => memberships.data ?? [], [memberships.data]);
  const filtered = React.useMemo(() => {
    const q = query.trim().toLowerCase();
    return all
      .filter((item) => status === 'all' || item.state === status)
      .filter((item) => !role || item.roles.includes(role))
      .filter((item) => {
        if (!q) return true;
        const haystack = [
          membershipDisplayName(item),
          item.username,
          item.firstName,
          item.lastName,
          item.email,
          item.membershipId,
          item.externalId,
          ...roleNames(item.roles, directory.names),
        ]
          .filter(Boolean)
          .join(' ')
          .toLowerCase();
        return haystack.includes(q);
      })
      .sort((a, b) => {
        const value =
          sort.key === 'identity' ? membershipSortKey(a).localeCompare(membershipSortKey(b), undefined, { sensitivity: 'base' }) : a.state.localeCompare(b.state);
        return sort.asc ? value : -value;
      });
  }, [all, query, status, role, sort, directory.names]);
  const page = usePagination(filtered, 25);
  const roleCodes = React.useMemo(() => [...new Set(all.flatMap((item) => item.roles))].sort(), [all]);
  const filtering = Boolean(query || role || status !== 'all');

  const locale = en ? 'en-CA' : 'fr-CA';
  const columnCount = 5;
  const activeCount = all.filter((item) => item.state === 'ACTIVE').length;
  const invitedCount = all.filter((item) => item.state === 'INVITED').length;
  const suspendedCount = all.filter((item) => item.state === 'SUSPENDED').length;

  const header = (
    <PageHeader
      crumbs={[{ label: t('Accès', 'Access') }, { label: t('Utilisateurs', 'Users') }]}
      title={t('Utilisateurs', 'Users')}
      lead={t(
        `Collaborateurs du client ${tenant} sur le produit ${productCode}.`,
        `Collaborators for client ${tenant} on product ${productCode}.`,
      )}
      guides={identityGuides(en)}
    />
  );

  if (!allowed) {
    return (
      <>
        {header}
        <Restricted permission={perm.membershipsRead} />
      </>
    );
  }

  const sortButton = (key: 'identity' | 'state', label: string) => (
    <button
      className="th-sort"
      type="button"
      onClick={() => setSort((current) => ({ key, asc: current.key === key ? !current.asc : true }))}
      aria-label={t(`Trier par ${label}`, `Sort by ${label}`)}
    >
      {label}
      <ArrowDownUp aria-hidden="true" />
    </button>
  );

  return (
    <>
      {header}
      {!memberships.loading && !memberships.error && all.length > 0 && (
        <div className="screen-metrics">
          <Metrics>
            <Metric label={t('Identités', 'Identities')} hint={filtering ? t(`${filtered.length} affiché(s)`, `${filtered.length} shown`) : undefined}>
              {all.length}
            </Metric>
            <Metric label={t('Actives', 'Active')}>{activeCount}</Metric>
            <Metric label={t('Invitées', 'Invited')}>{invitedCount}</Metric>
            <Metric label={t('Suspendues', 'Suspended')}>{suspendedCount}</Metric>
          </Metrics>
        </div>
      )}
      <div className="toolbar">
        {can(perm.collaboratorsCreate) ? (
          <Button asChild>
            <Link href="/identities/new">
              <Plus aria-hidden="true" />
              {t('Ajouter un collaborateur', 'Add a collaborator')}
            </Link>
          </Button>
        ) : (
          <Button disabled title={deniedHint(false, perm.collaboratorsCreate, t)}>
            <Plus aria-hidden="true" />
            {t('Ajouter un collaborateur', 'Add a collaborator')}
          </Button>
        )}
        <span className="divider" aria-hidden="true" />
        <SearchInput
          label={t('Rechercher', 'Search')}
          value={query}
          onChange={(event) => setQuery(event.target.value)}
          placeholder={t('Nom, username, code, rôle…', 'Name, username, code, role…')}
        />
        <Segmented
          label={t('Filtrer par statut', 'Filter by status')}
          value={status}
          onChange={setStatus}
          options={[
            { value: 'all', label: t('Toutes', 'All'), count: all.length },
            { value: 'INVITED', label: t('Invités', 'Invited'), count: all.filter((item) => item.state === 'INVITED').length },
            { value: 'ACTIVATION_PENDING', label: t('En activation', 'Activating'), count: all.filter((item) => item.state === 'ACTIVATION_PENDING').length },
            { value: 'ACTIVE', label: t('Actives', 'Active'), count: all.filter((item) => item.state === 'ACTIVE').length },
            { value: 'SUSPENDED', label: t('Suspendues', 'Suspended'), count: all.filter((item) => item.state === 'SUSPENDED').length },
          ]}
        />
        {roleCodes.length > 0 && (
          <Select aria-label={t('Filtrer par rôle', 'Filter by role')} value={role} onChange={(event) => setRole(event.target.value)}>
            <option value="">{t('Tous les rôles', 'All roles')}</option>
            {roleCodes.map((code) => (
              <option key={code} value={code}>
                {directory.names.get(code) ?? code}
              </option>
            ))}
          </Select>
        )}
      </div>

      <LoadError message={memberships.error} onRetry={memberships.reload} />

      {!memberships.error && (
        <div className="panel flush">
          {!memberships.loading && all.length === 0 ? (
            <EmptyState
              icon={Users}
              title={t('Aucune identité sur ce client', 'No identity on this client')}
              actions={
                can(perm.collaboratorsCreate) && (
                  <Button asChild>
                    <Link href="/identities/new">{t('Ajouter un collaborateur', 'Add a collaborator')}</Link>
                  </Button>
                )
              }
            >
              {t('Créez un collaborateur pour lui donner accès au produit sur ce client.', 'Create a collaborator to give them access to the product on this client.')}
            </EmptyState>
          ) : (
            <>
              <div className="tablewrap">
              <Table label={t('Utilisateurs', 'Users')}>
                <thead>
                  <tr>
                    <th>{sortButton('identity', t('Identité', 'Identity'))}</th>
                    <th>{t('Rôles', 'Roles')}</th>
                    <th>{sortButton('state', t('Statut', 'Status'))}</th>
                    <th>{t('Dernière connexion', 'Last sign-in')}</th>
                    <th className="actions">
                      <span className="sr-only">{t('Actions', 'Actions')}</span>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {memberships.loading ? (
                    <SkeletonRows columns={columnCount} />
                  ) : page.rows.length === 0 ? (
                    <tr>
                      <td colSpan={columnCount}>
                        <EmptyState
                          icon={Users}
                          title={t('Aucun résultat', 'No results')}
                          actions={
                            filtering && (
                              <Button
                                variant="outline"
                                size="sm"
                                onClick={() => {
                                  setQuery('');
                                  setRole('');
                                  setStatus('all');
                                }}
                              >
                                {t('Effacer les filtres', 'Clear filters')}
                              </Button>
                            )
                          }
                        >
                          {t('Aucune identité ne correspond aux filtres.', 'No identity matches the filters.')}
                        </EmptyState>
                      </td>
                    </tr>
                  ) : (
                    page.rows.map((membership) => {
                      const state = stateLabel(membership.state, t);
                      const legal = membershipLegalName(membership);
                      const display = legal || membershipDisplayName(membership) || t('Profil à compléter', 'Profile incomplete');
                      const hint = [membership.username && membership.username !== display ? membership.username : null, membership.email]
                        .filter(Boolean)
                        .join(' · ');
                      return (
                        <tr key={membership.membershipId}>
                          <td>
                            <PersonCell
                              initials={membershipInitials(membership)}
                              name={display}
                              href={`/identities/${encodeURIComponent(membership.membershipId)}`}
                              hint={hint || undefined}
                              extra={
                                membership.membershipId === user?.membershipId ? (
                                  <Badge tone="info">{t('Vous', 'You')}</Badge>
                                ) : undefined
                              }
                            />
                          </td>
                          <td>
                            {membership.roles.length ? (
                              <span className="chips">
                                {roleNames(membership.roles, directory.names).map((name) => (
                                  <span key={name} className="chip-role">
                                    {name}
                                  </span>
                                ))}
                              </span>
                            ) : (
                              <span className="muted">—</span>
                            )}
                          </td>
                          <td>
                            <Badge tone={state.tone} dot>
                              {state.label}
                            </Badge>
                          </td>
                          <td className="muted nowrap">{formatCompactDateTime(membership.lastLoginAt, locale)}</td>
                          <td className="actions">
                            <RowActions label={t(`Actions pour ${display}`, `Actions for ${display}`)}>
                              <ActionItems membership={membership} onRequest={setPending} t={t} />
                            </RowActions>
                          </td>
                        </tr>
                      );
                    })
                  )}
                </tbody>
              </Table>
              </div>
              <TablePagination {...page} />
            </>
          )}
        </div>
      )}

      <MembershipDialogs
        pending={pending}
        onClose={() => setPending(null)}
        roles={directory.roles}
        onUpdated={(updated) =>
          memberships.set(
            updated.state === 'REMOVED' ? all.filter((item) => item.membershipId !== updated.membershipId) : all.map((item) => (item.membershipId === updated.membershipId ? updated : item)),
          )
        }
      />
    </>
  );
}

export function IdentityDetailScreen({ membershipId, tab }: { membershipId: string; tab: 'overview' | 'roles' }) {
  const { t, en } = usePreferences();
  const router = useRouter();
  const { token, tenant, productCode, user, can } = useConsole();
  const allowed = can(perm.membershipsRead);
  const membership = useResource(() => getMembership(token, tenant, membershipId), [token, tenant, membershipId], allowed);
  const seats = useResource(() => listMembershipSeats(token, tenant, membershipId), [token, tenant, membershipId], allowed);
  const directory = useRoleDirectory();
  const [pending, setPending] = React.useState<Pending>(null);
  const [profileOpen, setProfileOpen] = React.useState(false);
  const base = `/identities/${encodeURIComponent(membershipId)}`;
  const data = membership.data;
  const title = data ? membershipDisplayName(data) || t('Profil à compléter', 'Profile incomplete') : t('Identité', 'Identity');

  const header = (
    <PageHeader
      crumbs={[{ label: t('Accès', 'Access') }, { label: t('Identités', 'Identities'), href: '/identities' }, { label: title }]}
      title={title}
      badges={
        data && (
          <>
            <Badge tone={stateLabel(data.state, t).tone} dot>
              {stateLabel(data.state, t).label}
            </Badge>
            {data.membershipId === user?.membershipId && <Badge tone="info">{t('Vous', 'You')}</Badge>}
          </>
        )
      }
      lead={t(`Attachement au client ${tenant} pour le produit ${productCode}.`, `Attachment to client ${tenant} for product ${productCode}.`)}
      guides={identityGuides(en)}
    />
  );

  if (!allowed) {
    return (
      <>
        {header}
        <Restricted permission={perm.membershipsRead} />
      </>
    );
  }

  const tabs = (
    <Tabs
      label={t('Sections de l’identité', 'Identity sections')}
      items={[
        { label: t('Aperçu', 'Overview'), href: base, current: tab === 'overview' },
        { label: t('Rôles et permissions', 'Roles and permissions'), href: `${base}/roles`, current: tab === 'roles', count: data?.roles.length },
      ]}
    />
  );

  return (
    <>
      {header}
      {tabs}
      {membership.loading ? (
        <div className="panel">
          <SkeletonBlock lines={4} />
        </div>
      ) : membership.error ? (
        <LoadError message={membership.error} onRetry={membership.reload} />
      ) : data ? (
        tab === 'overview' ? (
          <>
            <IdentityOverview
              membership={data}
              names={directory.names}
              roleDirectory={directory.roles}
              seats={seats.data}
              onRequest={setPending}
              onEditProfile={() => setProfileOpen(true)}
              rolesHref={`${base}/roles`}
            />
            <ProfileDialog
              membership={data}
              open={profileOpen}
              onClose={() => setProfileOpen(false)}
              onSaved={(updated) => {
                membership.set(updated);
                void seats.reload();
              }}
            />
          </>
        ) : (
          <IdentityRoles membership={data} roles={directory.roles} rolesAllowed={directory.allowed} onRequest={setPending} />
        )
      ) : null}
      <MembershipDialogs
        pending={pending}
        onClose={() => setPending(null)}
        roles={directory.roles}
        onUpdated={(updated) => {
          if (updated.state === 'REMOVED') router.push('/identities');
          else membership.set(updated);
        }}
      />
    </>
  );
}

function ProfileDialog({
  membership,
  open,
  onClose,
  onSaved,
}: {
  membership: Membership;
  open: boolean;
  onClose: () => void;
  onSaved: (membership: Membership) => void;
}) {
  const { t } = usePreferences();
  const { token, tenant, failure } = useConsole();
  const toast = useToast();
  const [firstName, setFirstName] = React.useState(membership.firstName ?? '');
  const [lastName, setLastName] = React.useState(membership.lastName ?? '');
  const [phone, setPhone] = React.useState(() => formatPhone(membership.phoneNumber));
  const [busy, setBusy] = React.useState(false);
  const [attempted, setAttempted] = React.useState(false);
  React.useEffect(() => {
    if (!open) return;
    setFirstName(membership.firstName ?? '');
    setLastName(membership.lastName ?? '');
    setPhone(formatPhone(membership.phoneNumber));
    setAttempted(false);
  }, [open, membership]);
  const firstError = firstName.trim() ? '' : t('Indiquez le prénom.', 'Enter the first name.');
  const lastError = lastName.trim() ? '' : t('Indiquez le nom.', 'Enter the last name.');
  const phoneError = phoneFieldError(phone, t);
  const ready = !firstError && !lastError && !phoneError;
  return (
    <Modal
      open={open}
      onOpenChange={(next) => !next && onClose()}
      title={t(`Profil de ${personName(membership, t)}`, `Profile of ${personName(membership, t)}`)}
      description={t(
        'Le prénom, le nom et le téléphone sont enregistrés pour tous les sièges de cette personne. Les sessions restent valides.',
        'The first name, last name and phone are saved for every seat of this person. Sessions stay valid.',
      )}
      footer={
        <>
          <Button variant="outline" onClick={onClose}>
            {t('Annuler', 'Cancel')}
          </Button>
          <Button
            disabled={busy}
            onClick={() => {
              setAttempted(true);
              if (!ready) return;
              setBusy(true);
              updateMembershipProfile(token, tenant, membership.membershipId, {
                firstName: firstName.trim(),
                lastName: lastName.trim(),
                phoneNumber: normalizePhone(phone) || '',
              })
                .then((updated) => {
                  toast('success', t('Profil enregistré.', 'Profile saved.'));
                  onSaved(updated);
                  onClose();
                })
                .catch((cause) => {
                  const message = failure(cause);
                  if (message) toast('danger', message);
                })
                .finally(() => setBusy(false));
            }}
          >
            {t('Enregistrer', 'Save')}
          </Button>
        </>
      }
    >
      <div className="stack-sm">
        <FormField label={t('Prénom', 'First name')} htmlFor="profile-first" error={revealError(attempted, firstName, firstError)}>
          <Input id="profile-first" value={firstName} onChange={(event) => setFirstName(event.target.value)} required autoComplete="given-name" aria-invalid={revealError(attempted, firstName, firstError) ? true : undefined} />
        </FormField>
        <FormField label={t('Nom', 'Last name')} htmlFor="profile-last" error={revealError(attempted, lastName, lastError)}>
          <Input id="profile-last" value={lastName} onChange={(event) => setLastName(event.target.value)} required autoComplete="family-name" aria-invalid={revealError(attempted, lastName, lastError) ? true : undefined} />
        </FormField>
        <FormField
          label={t('Téléphone', 'Phone')}
          htmlFor="profile-phone"
          optional={t('facultatif', 'optional')}
          help={t(
            'Canada et États-Unis : +1 514 555-1212, ou 514 555-1212. Autre pays : commencez par +.',
            'Canada and the United States: +1 514 555-1212, or 514 555-1212. Another country: start with +.',
          )}
          error={revealError(attempted, phone, phoneError)}
        >
          <Input
            id="profile-phone"
            type="tel"
            value={phone}
            onChange={(event) => setPhone(phoneInputValue(event.target.value))}
            onBlur={() => setPhone((current) => phoneInputValue(current.trim()))}
            autoComplete="tel"
            aria-invalid={revealError(attempted, phone, phoneError) ? true : undefined}
          />
        </FormField>
      </div>
    </Modal>
  );
}

function IdentityOverview({
  membership,
  names,
  roleDirectory,
  seats,
  onRequest,
  onEditProfile,
  rolesHref,
}: {
  membership: Membership;
  names: Map<string, string>;
  roleDirectory: ProductRoleSummary[];
  seats: PersonSeats | undefined;
  onRequest: (pending: Pending) => void;
  onEditProfile: () => void;
  rolesHref: string;
}) {
  const { t, en } = usePreferences();
  const { tenant, productCode, can } = useConsole();
  const locale = en ? 'en-CA' : 'fr-CA';
  const suspended = membership.state === 'SUSPENDED';
  const canState = can(suspended ? perm.membershipsActivate : perm.membershipsSuspend);
  const canRoles = can(perm.membershipRolesEdit) && can(perm.rolesRead);
  const canProfile = can(perm.membershipsEdit);
  const state = stateLabel(membership.state, t);

  return (
    <div className="stack-md">
      {suspended && (
        <Callout tone="warning" title={t('Accès suspendu', 'Access suspended')}>
          {t('Cette identité ne peut pas utiliser le produit sur ce client. Ses rôles sont conservés pour une réactivation.', 'This identity cannot use the product on this client. Its roles are kept for reactivation.')}
        </Callout>
      )}
      <div className="grid-2">
        <Section
          title={t('Informations générales', 'General information')}
          footer={
            <>
              <button type="button" className="link-action" disabled={!canProfile} title={deniedHint(canProfile, perm.membershipsEdit, t)} onClick={onEditProfile}>
                {t('Modifier le profil', 'Edit profile')}
              </button>
              <button type="button" className="link-action" disabled={!canState} title={deniedHint(canState, suspended ? perm.membershipsActivate : perm.membershipsSuspend, t)} onClick={() => onRequest({ kind: suspended ? 'activate' : 'suspend', membership })}>
                {suspended ? t('Réactiver l’accès', 'Reactivate access') : t('Suspendre l’accès', 'Suspend access')}
              </button>
            </>
          }
        >
          <Facts>
            {membership.username && (
              <Fact label={t('Nom d’utilisateur', 'Username')}>{membership.username}</Fact>
            )}
            {(membership.firstName || membership.lastName) && (
              <Fact label={t('Prénom · nom', 'First · last name')}>
                {[membership.firstName, membership.lastName].filter(Boolean).join(' ')}
              </Fact>
            )}
            {membership.phoneNumber && (
              <Fact label={t('Téléphone', 'Phone')}>
                {formatPhone(membership.phoneNumber)}
                {membership.phoneVerified != null && (
                  <Badge outline>{phoneVerifiedLabel(membership.phoneVerified, t)}</Badge>
                )}
              </Fact>
            )}
            <Fact label={t('Email', 'Email')}>{membership.email?.trim() || '—'}</Fact>
            <Fact label={t('Vérification email', 'Email verification')}>
              <Badge tone={emailVerifiedLabel(membership.emailVerified, t).tone} outline>
                {emailVerifiedLabel(membership.emailVerified, t).label}
              </Badge>
            </Fact>
            <Fact label={t('Date de création', 'Created')}>{formatDateTime(membership.createdAt, locale)}</Fact>
            <Fact label={t('Dernière connexion', 'Last sign-in')}>{formatDateTime(membership.lastLoginAt, locale)}</Fact>
            <Fact
              label={
                <FieldHint label={t('Identifiant externe', 'External ID')} tip={t('Signification de l’identifiant externe', 'What the external ID means')}>
                  <p>
                    <strong>{t('Identifiant externe', 'External ID')}</strong>
                    <span>
                      {t(
                        'Identifiant de la personne chez le fournisseur d’identité (Cognito sub). Il relie tous les sièges de la même personne, tous produits et tous clients. Ce n’est pas le code collaborateur.',
                        'The person’s identifier at the identity provider (Cognito sub). It links every seat of the same person, across products and clients. It is not the collaborator code.',
                      )}
                    </span>
                  </p>
                </FieldHint>
              }
            >
              <IdCopy value={membership.externalId} label={t('Copier', 'Copy')} />
            </Fact>
            <Fact
              label={
                <FieldHint label={t('Code collaborateur', 'Collaborator code')} tip={t('Signification du code collaborateur', 'What the collaborator code means')}>
                  <p>
                    <strong>{t('Code collaborateur', 'Collaborator code')}</strong>
                    <span>
                      {t(
                        'Identifiant public de ce siège (produit × client), au format MXX-X-XX. Il est porté dans les API et le jeton interne (user_id). Un nouveau siège reçoit un nouveau code. Les anciens codes plus longs restent valides.',
                        'Public identifier of this seat (product × client), in the MXX-X-XX format. It is carried in APIs and the internal token (user_id). A new seat receives a new code. Longer legacy codes remain valid.',
                      )}
                    </span>
                  </p>
                </FieldHint>
              }
            >
              <IdCopy value={membership.membershipId} label={t('Copier', 'Copy')} />
            </Fact>
            <Fact
              label={
                <FieldHint label={t('Statut', 'Status')} tip={t('Signification du statut', 'What status means')}>
                  {stateHelpItems(t).map((item) => (
                    <p key={item.label}>
                      <strong>{item.label}</strong>
                      <span>{item.meaning}</span>
                    </p>
                  ))}
                </FieldHint>
              }
            >
              <Badge tone={state.tone} dot>
                {state.label}
              </Badge>
            </Fact>
            <Fact
              label={
                <FieldHint label={t('Origine', 'Origin')} tip={t('Signification de l’origine', 'What origin means')}>
                  {originHelpItems(t).map((item) => (
                    <p key={item.label}>
                      <strong>{item.label}</strong>
                      <span>{item.meaning}</span>
                    </p>
                  ))}
                </FieldHint>
              }
            >
              {originLabel(membership.origin, t)}
            </Fact>
            <Fact
              label={
                <FieldHint
                  label={t('Produit · client', 'Product · client')}
                  tip={t('Signification de produit et client', 'What product and client mean')}
                >
                  <p>
                    <strong>{t('Produit', 'Product')}</strong>
                    <span>
                      {t(
                        'Espace applicatif de ce siège (Escalia, Tisseria, …). Les rôles et permissions sont ceux de ce produit.',
                        'Application space of this seat (Escalia, Tisseria, …). Roles and permissions belong to this product.',
                      )}
                    </span>
                  </p>
                  <p>
                    <strong>{t('Client', 'Client')}</strong>
                    <span>
                      {t(
                        'Organisation (tenant) dans laquelle ce siège existe. Le même produit peut avoir plusieurs clients ; une personne a un code collaborateur distinct par couple produit × client.',
                        'Organisation (tenant) this seat belongs to. The same product can have several clients; a person has a distinct collaborator code per product × client pair.',
                      )}
                    </span>
                  </p>
                </FieldHint>
              }
            >
              {productCode} · {tenant}
            </Fact>
          </Facts>
        </Section>
        <Section
          title={t('Rôles attribués', 'Assigned roles')}
          footer={
            <>
              <button type="button" className="link-action" disabled={!canRoles} title={deniedHint(canRoles, perm.membershipRolesEdit, t)} onClick={() => onRequest({ kind: 'roles', membership })}>
                {t('Modifier les rôles', 'Edit roles')}
              </button>
              <Link className="link-action" href={rolesHref}>
                {t('Voir les permissions', 'View permissions')}
              </Link>
            </>
          }
        >
          {membership.roles.length === 0 ? (
            <p className="muted">{t('Aucun rôle.', 'No role.')}</p>
          ) : (
            <span className="chips">
              {membership.roles.map((code) => {
                const role = roleDirectory.find((item) => item.code === code);
                const label = names.get(code) ?? code;
                const hint = role?.description?.trim() || t(`${role?.permissionCount ?? 0} permission(s)`, `${role?.permissionCount ?? 0} permission(s)`);
                return (
                  <Tooltip key={code} content={hint}>
                    <span>
                      <Badge outline>{label}</Badge>
                    </span>
                  </Tooltip>
                );
              })}
            </span>
          )}
        </Section>
      </div>
      <Section
        title={t('Accès de cette personne', 'This person’s access')}
        description={t(
          'Chaque ligne est un siège. Le produit de cette session reste celui de la passerelle.',
          'Each line is a seat. The product of this session stays the one served by the gateway.',
        )}
      >
        {seats ? (
          <ul className="stack-sm" style={{ listStyle: 'none', margin: 0, padding: 0 }}>
            {seats.seats.map((seat) => {
              const current = seat.membershipId === membership.membershipId;
              const seatState = stateLabel(seat.state, t);
              return (
                <li key={seat.membershipId} className="row" style={{ gap: 8, flexWrap: 'wrap' }}>
                  <strong>{seat.productId}</strong>
                  <span className="muted">{seat.tenantId}</span>
                  <Badge tone={seatState.tone} outline>
                    {seatState.label}
                  </Badge>
                  <Badge outline>{originLabel(seat.origin, t)}</Badge>
                  {current && <Badge tone="info">{t('Ce siège', 'This seat')}</Badge>}
                </li>
              );
            })}
          </ul>
        ) : (
          <p className="muted">{t('Les accès se chargent.', 'Access is loading.')}</p>
        )}
      </Section>
      <Section
        title={t('Retirer du client', 'Remove from client')}
        description={t(
          'Retire l’attachement de cette identité au client pour ce produit. L’identité globale et ses accès aux autres produits sont conservés. Le dernier propriétaire actif ne peut pas être retiré.',
          'Removes this identity’s attachment to the client for this product. The global identity and its access to other products are kept. The last active owner cannot be removed.',
        )}
        actions={
          <Button variant="danger" disabled={!can(perm.membershipsRemove)} title={deniedHint(can(perm.membershipsRemove), perm.membershipsRemove, t)} onClick={() => onRequest({ kind: 'remove', membership })}>
            <UserMinus aria-hidden="true" />
            {t('Retirer', 'Remove')}
          </Button>
        }
      />
    </div>
  );
}

function IdentityRoles({
  membership,
  roles,
  rolesAllowed,
  onRequest,
}: {
  membership: Membership;
  roles: ProductRoleSummary[];
  rolesAllowed: boolean;
  onRequest: (pending: Pending) => void;
}) {
  const { t, en } = usePreferences();
  const { token, tenant, productCode, can } = useConsole();
  const assigned = useResource(() => Promise.all(membership.roles.map((code) => getRole(token, tenant, code))), [token, tenant, membership.roles.join(',')], rolesAllowed);
  const catalog = useResource(() => fetchProductCatalog(token, productCode), [token, productCode]);
  const granted = React.useMemo(() => new Set((assigned.data ?? []).flatMap((role) => role.permissions.map((permission) => permission.code))), [assigned.data]);
  const canRoles = can(perm.membershipRolesEdit) && rolesAllowed;
  const summaries = new Map(roles.map((role) => [role.code, role]));

  if (!rolesAllowed) return <Restricted permission={perm.rolesRead} />;

  return (
    <div className="stack-md">
      <Section
        flush
        title={t('Rôles attribués', 'Assigned roles')}
        actions={
          <Button variant="outline" size="sm" disabled={!canRoles} title={deniedHint(canRoles, perm.membershipRolesEdit, t)} onClick={() => onRequest({ kind: 'roles', membership })}>
            {t('Modifier les rôles', 'Edit roles')}
          </Button>
        }
      >
        <Table label={t('Rôles attribués', 'Assigned roles')}>
          <thead>
            <tr>
              <th>{t('Rôle', 'Role')}</th>
              <th>{t('Description', 'Description')}</th>
              <th>{t('Permissions', 'Permissions')}</th>
            </tr>
          </thead>
          <tbody>
            {membership.roles.map((code) => {
              const role = summaries.get(code);
              return (
                <tr key={code}>
                  <td>
                    <Link className="cell-link" href={`/roles/${encodeURIComponent(code)}`}>
                      {role?.name ?? code}
                    </Link>
                    <div className="muted mono" style={{ fontSize: 12 }}>
                      {code}
                    </div>
                  </td>
                  <td className="muted">{role?.description || '—'}</td>
                  <td>{role?.permissionCount ?? '—'}</td>
                </tr>
              );
            })}
          </tbody>
        </Table>
      </Section>
      <Section
        title={t('Permissions attribuées par les rôles', 'Permissions granted by roles')}
        description={t(
          'Union des permissions des rôles ci-dessus. L’accès effectif peut être plus restreint selon l’abonnement du client ; il n’est pas encore consultable par un administrateur.',
          'Union of the permissions of the roles above. Effective access may be narrower depending on the client’s subscription; administrators cannot view it yet.',
        )}
        actions={
          guides(en, 'tokens')[0] && (
            <a className="link-action" href={guides(en, 'tokens')[0].href} target="_blank" rel="noreferrer">
              {t('Attribution et accès effectif', 'Assignment and effective access')}
            </a>
          )
        }
      >
        {assigned.loading || catalog.loading ? (
          <SkeletonBlock />
        ) : assigned.error || catalog.error ? (
          <LoadError message={assigned.error || catalog.error} onRetry={() => (assigned.error ? assigned.reload() : catalog.reload())} />
        ) : (
          <PermissionTree permissions={catalogWithUnknown(catalog.data?.permissions ?? [], granted, t('Hors catalogue', 'Not in catalog'))} selected={granted} emptyLabel={t('Aucune permission attribuée', 'No permission granted')} />
        )}
      </Section>
    </div>
  );
}

type ProductAccessDraft = { enabled: boolean; role: string; ready: boolean };

function TargetProductRoleField({
  target,
  tenant,
  draft,
  onChange,
}: {
  target: string;
  tenant: string;
  draft: ProductAccessDraft;
  onChange: (next: ProductAccessDraft) => void;
}) {
  const { t } = usePreferences();
  const { token } = useConsole();
  const loaded = useResource(() => listTargetProductRoles(token, tenant, target), [token, tenant, target]);
  React.useEffect(() => {
    if (loaded.loading) return;
    const options = loaded.data ?? [];
    const role = options.some((item) => item.code === draft.role) ? draft.role : (options[0]?.code ?? '');
    if (draft.ready && draft.role === role) return;
    onChange({ enabled: true, role, ready: true });
  }, [draft.ready, draft.role, loaded.data, loaded.loading, onChange]);
  if (loaded.loading) return <SkeletonBlock />;
  if (loaded.error) return <LoadError message={loaded.error} onRetry={loaded.reload} />;
  const roles = loaded.data ?? [];
  if (roles.length === 0) {
    return <p className="muted">{t(`Aucun rôle n’est défini pour ${target}.`, `No role is defined for ${target}.`)}</p>;
  }
  return (
    <FormField
      label={t(`Rôle ${target}`, `${target} role`)}
      htmlFor={`grant-role-${target}`}
      help={t(
        `Rôles enregistrés pour ${target}, attribués sur le client ${tenant}.`,
        `Roles stored for ${target}, assigned on client ${tenant}.`,
      )}
    >
      <Select
        id={`grant-role-${target}`}
        value={draft.role || roles[0].code}
        onChange={(event) => onChange({ enabled: true, role: event.target.value, ready: true })}
      >
        {roles.map((role) => (
          <option key={role.code} value={role.code}>
            {role.name}
          </option>
        ))}
      </Select>
    </FormField>
  );
}

function CollaboratorProductAccessPicker({
  productCode,
  tenant,
  value,
  onChange,
}: {
  productCode: string;
  tenant: string;
  value: Record<string, ProductAccessDraft>;
  onChange: (next: Record<string, ProductAccessDraft>) => void;
}) {
  const { t } = usePreferences();
  const { token } = useConsole();
  const products = useResource(() => listRegisteredProducts(token), [token]);
  const targets = React.useMemo(
    () => [...new Set(products.data ?? [])].filter((code) => code !== productCode).sort(),
    [productCode, products.data],
  );
  if (products.loading) return <SkeletonBlock />;
  if (products.error) return <LoadError message={products.error} onRetry={products.reload} />;
  if (targets.length === 0) {
    return <p className="muted">{t('Aucun autre produit enregistré pour définir un accès inter-produits.', 'No other registered product to configure cross-product access.')}</p>;
  }
  return (
    <ul className="list stack-md">
      {targets.map((target) => {
        const draft = value[target] ?? { enabled: false, role: '', ready: false };
        return (
          <li key={target}>
            <label className="row">
              <input
                type="checkbox"
                checked={draft.enabled}
                onChange={(event) =>
                  onChange({
                    ...value,
                    [target]: { enabled: event.target.checked, role: '', ready: false },
                  })
                }
              />
              <span className="mono">{target}</span>
            </label>
            {draft.enabled && (
              <div style={{ marginTop: 8, marginLeft: 24 }}>
                <TargetProductRoleField
                  target={target}
                  tenant={tenant}
                  draft={draft}
                  onChange={(next) => onChange({ ...value, [target]: next })}
                />
              </div>
            )}
          </li>
        );
      })}
    </ul>
  );
}

export function NewIdentityScreen() {
  const { t, en } = usePreferences();
  const router = useRouter();
  const { token, tenant, productCode, can, failure } = useConsole();
  const toast = useToast();
  const directory = useRoleDirectory();
  const notify = notificationsEnabled();
  const [username, setUsername] = React.useState('');
  const [firstName, setFirstName] = React.useState('');
  const [lastName, setLastName] = React.useState('');
  const [email, setEmail] = React.useState('');
  const [phone, setPhone] = React.useState('');
  const [roles, setRoles] = React.useState<string[]>([]);
  const [sendInvitation, setSendInvitation] = React.useState(false);
  const [requireEmailVerification, setRequireEmailVerification] = React.useState(true);
  const [busy, setBusy] = React.useState(false);
  const [attempted, setAttempted] = React.useState(false);
  const [error, setError] = React.useState('');
  const [provisioned, setProvisioned] = React.useState<{ password?: string; login: string } | null>(null);
  const [productAccess, setProductAccess] = React.useState<Record<string, ProductAccessDraft>>({});
  const canCreate = can(perm.collaboratorsCreate);
  const canGrants = canAdministerGrants(can);
  const grantsReady = Object.values(productAccess).every((draft) => !draft.enabled || draft.ready);
  const usernameError = username.trim() ? '' : t('Indiquez le nom d’usage.', 'Enter the display name.');
  const firstError = firstName.trim() ? '' : t('Indiquez le prénom.', 'Enter the first name.');
  const lastError = lastName.trim() ? '' : t('Indiquez le nom.', 'Enter the last name.');
  const emailError = emailFieldError(email, t);
  const phoneError = phoneFieldError(phone, t);
  const rolesError = roles.length === 0 ? t('Choisissez au moins un rôle.', 'Choose at least one role.') : '';
  const grantsError = grantsReady ? '' : t('Choisissez le rôle des produits supplémentaires cochés.', 'Choose the role on the extra products you checked.');
  const missing = [usernameError, firstError, lastError, emailError, phoneError, rolesError, grantsError].filter(Boolean);
  const profileValid = missing.length === 0;

  const header = (
    <PageHeader
      crumbs={[{ label: t('Accès', 'Access') }, { label: t('Utilisateurs', 'Users'), href: '/identities' }, { label: t('Ajouter', 'Add') }]}
      title={t('Ajouter un collaborateur', 'Add a collaborator')}
      lead={t(`Création administrative sur le client ${tenant} pour ${productCode}.`, `Administrative creation on client ${tenant} for ${productCode}.`)}
      guides={identityGuides(en)}
    />
  );

  if (!canCreate) {
    return (
      <>
        {header}
        <Restricted permission={perm.collaboratorsCreate} />
      </>
    );
  }
  if (!directory.allowed) {
    return (
      <>
        {header}
        <Restricted permission={perm.rolesRead}>
          {t('La liste des rôles est requise (roles-read).', 'The role list is required (roles-read).')}
        </Restricted>
      </>
    );
  }

  const submitLabel =
    sendInvitation && notify ? t('Créer et inviter', 'Create and invite') : t('Créer le collaborateur', 'Create collaborator');

  return (
    <>
      {header}
      <form
        className="layout-aside"
        style={{ marginTop: 16 }}
        onSubmit={(event) => {
          event.preventDefault();
          setAttempted(true);
          if (!profileValid) return;
          setBusy(true);
          setError('');
          createCollaborator(token, tenant, {
            username: username.trim(),
            firstName: firstName.trim(),
            lastName: lastName.trim(),
            email: email.trim().toLowerCase(),
            phoneNumber: normalizePhone(phone) || undefined,
            roles,
            sendInvitation: sendInvitation && notify,
          })
            .then(async (created) => {
              const subject = created.membership.externalId;
              if (canGrants && subject) {
                const assigned = Object.entries(productAccess).flatMap(([targetProductId, draft]) =>
                  draft.enabled && draft.ready && draft.role ? [[targetProductId, draft.role] as const] : [],
                );
                try {
                  for (const [targetProductId, role] of assigned) {
                    await updateCollaboratorTenantAccess(token, tenant, subject, targetProductId, tenant, {
                      enabled: true,
                      roles: [role],
                    });
                  }
                } catch (cause: unknown) {
                  const grantError =
                    t('Le collaborateur a été créé. ', 'The collaborator was created. ') +
                    t(
                      'L’accès aux autres produits n’a pas pu être attribué. ',
                      'Access to other products could not be assigned. ',
                    ) +
                    failure(cause);
                  if (created.temporaryPassword) {
                    setError(grantError);
                    setProvisioned({ password: created.temporaryPassword, login: created.loginUsername });
                    return null;
                  }
                  toast('danger', grantError);
                  return { membershipId: created.membership.membershipId };
                }
              }
              if (created.temporaryPassword) {
                setProvisioned({ password: created.temporaryPassword, login: created.loginUsername });
                return null;
              }
              return { membershipId: created.membership.membershipId };
            })
            .then((result) => {
              if (!result) return;
              toast('success', t('Collaborateur créé.', 'Collaborator created.'));
              router.push(`/identities/${encodeURIComponent(result.membershipId)}`);
            })
            .catch((cause: unknown) => setError(failure(cause)))
            .finally(() => setBusy(false));
        }}
      >
        <div className="stack-md">
          <Section
            title={t('1 — Informations personnelles', '1 — Personal information')}
            description={t(
              `Client ${formatLabel(tenant)} · produit ${formatLabel(productCode)}. Le nom d’usage, le prénom et le nom s’affichent dans la console. L’email sert à la connexion.`,
              `Customer ${formatLabel(tenant)} · product ${formatLabel(productCode)}. Display name, first name and last name appear in the console. Email is used to sign in.`,
            )}
          >
            <FormField
              label={t('Nom d’usage', 'Display name')}
              htmlFor="col-username"
              help={t(
                'Nom affiché dans la console. Ce n’est pas l’identifiant de connexion.',
                'Name shown in the console. This is not the sign-in identifier.',
              )}
              error={revealError(attempted, username, usernameError)}
            >
              <Input id="col-username" value={username} onChange={(e) => setUsername(e.target.value)} required autoComplete="username" aria-invalid={revealError(attempted, username, usernameError) ? true : undefined} />
            </FormField>
            <FormField label={t('Prénom', 'First name')} htmlFor="col-first" error={revealError(attempted, firstName, firstError)}>
              <Input id="col-first" value={firstName} onChange={(e) => setFirstName(e.target.value)} required autoComplete="given-name" aria-invalid={revealError(attempted, firstName, firstError) ? true : undefined} />
            </FormField>
            <FormField label={t('Nom', 'Last name')} htmlFor="col-last" error={revealError(attempted, lastName, lastError)}>
              <Input id="col-last" value={lastName} onChange={(e) => setLastName(e.target.value)} required autoComplete="family-name" aria-invalid={revealError(attempted, lastName, lastError) ? true : undefined} />
            </FormField>
            <FormField
              label={t('Adresse email', 'Email address')}
              htmlFor="col-email"
              help={t(
                'Utilisée pour se connecter. Une vérification de l’adresse peut être demandée.',
                'Used to sign in. Address verification may be required.',
              )}
              error={revealError(attempted, email, emailError)}
            >
              <Input id="col-email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} required autoComplete="email" aria-invalid={revealError(attempted, email, emailError) ? true : undefined} />
            </FormField>
            <FormField
              label={t('Numéro de téléphone', 'Phone number')}
              htmlFor="col-phone"
              optional={t('facultatif', 'optional')}
              help={t(
                'Canada et États-Unis : +1 514 555-1212, ou 514 555-1212. Autre pays : commencez par +.',
                'Canada and the United States: +1 514 555-1212, or 514 555-1212. Another country: start with +.',
              )}
              error={revealError(attempted, phone, phoneError)}
            >
              <Input
                id="col-phone"
                type="tel"
                value={phone}
                onChange={(e) => setPhone(phoneInputValue(e.target.value))}
                onBlur={() => setPhone((current) => phoneInputValue(current.trim()))}
                autoComplete="tel"
                aria-invalid={revealError(attempted, phone, phoneError) ? true : undefined}
              />
            </FormField>
          </Section>
          <Section
            title={t('2 — Rôles', '2 — Roles')}
            description={t('Au moins un rôle est requis sur ce client pour le produit courant.', 'At least one role is required on this client for the current product.')}
          >
            {directory.loading ? <SkeletonBlock /> : <RoleChoices roles={directory.roles} selected={roles} onChange={setRoles} />}
            {attempted && rolesError && (
              <p className="form-error" role="alert">
                {rolesError}
              </p>
            )}
          </Section>
          <Section
            title={t('3 — Options de création', '3 — Creation options')}
            description={t('Politique d’activation appliquée automatiquement à la première connexion.', 'Activation policy applied automatically on first sign-in.')}
          >
            {canGrants && (
              <div className="stack-md" style={{ marginBottom: 16 }}>
                <h3 className="section-subtitle">{t('Accès aux autres produits (optionnel)', 'Other product access (optional)')}</h3>
                <CollaboratorProductAccessPicker productCode={productCode} tenant={tenant} value={productAccess} onChange={setProductAccess} />
                {attempted && grantsError && (
                  <p className="form-error" role="alert">
                    {grantsError}
                  </p>
                )}
              </div>
            )}
              <fieldset className="option-list" style={{ border: 0, padding: 0, margin: 0 }}>
                <legend className="sr-only">{t('Politique d’activation', 'Activation policy')}</legend>
                <label className="row">
                  <input type="checkbox" checked disabled />
                  <span>
                    {t('Changement du mot de passe au premier login', 'Password change on first login')}{' '}
                    <span className="muted">({t('Obligatoire', 'Required')})</span>
                  </span>
                </label>
                <label className="row">
                  <input
                    type="checkbox"
                    checked={requireEmailVerification}
                    onChange={(event) => setRequireEmailVerification(event.target.checked)}
                  />
                  <span>
                    {t('Vérification de l’adresse email', 'Email address verification')}{' '}
                    <span className="muted">
                      ({requireEmailVerification ? t('Obligatoire', 'Required') : t('Facultatif', 'Optional')})
                    </span>
                  </span>
                </label>
                <p className="row" style={{ margin: 0 }}>
                  <ShieldCheck aria-hidden="true" />
                  <span>
                    {t('Authentification multifactor', 'Multi-factor authentication')}{' '}
                    <span className="muted">({t('Selon la politique de sécurité', 'Per security policy')})</span>
                  </span>
                </p>
              </fieldset>
              <label className="row" style={{ marginTop: 12, opacity: notify ? 1 : 0.55 }}>
                <input type="checkbox" checked={sendInvitation && notify} disabled={!notify} onChange={(e) => setSendInvitation(e.target.checked)} />
                {t('Envoyer une invitation par email', 'Send an email invitation')}
              </label>
              {!notify && (
                <Callout tone="info" className="stack-md">
                  {t('Le service de notification n’est pas encore configuré. La création du collaborateur reste disponible.', 'The notification service is not configured yet. Collaborator creation remains available.')}
                </Callout>
              )}
          </Section>
          {error && (
            <Callout tone="danger" title={t('Création impossible', 'Could not create')}>
              {error}
            </Callout>
          )}
          <FormActions>
            <Button type="submit" disabled={busy}>
              {submitLabel}
            </Button>
            <Button asChild variant="outline">
              <Link href="/identities">{t('Annuler', 'Cancel')}</Link>
            </Button>
          </FormActions>
          {!profileValid && (
            <p className="muted">
              {t('Complétez les champs indiqués pour créer le collaborateur.', 'Complete the fields shown to create the collaborator.')}
            </p>
          )}
        </div>
      </form>
      <Modal
        open={Boolean(provisioned)}
        onOpenChange={(open) => !open && router.push('/identities')}
        title={t('Informations de première connexion', 'First sign-in details')}
        description={t('Transmettez ces informations au collaborateur de façon sécurisée. Elles ne seront plus affichées.', 'Share these details with the collaborator securely. They will not be shown again.')}
        footer={<Button onClick={() => router.push('/identities')}>{t('Fermer', 'Close')}</Button>}
      >
        {provisioned && (
          <Facts>
            <Fact label={t('Identifiant de connexion', 'Sign-in')}>{provisioned.login}</Fact>
            {provisioned.password && (
              <Fact label={t('Mot de passe temporaire', 'Temporary password')}>
                <span className="mono">{provisioned.password}</span>
                <CopyButton value={provisioned.password} label={t('Copier', 'Copy')} />
              </Fact>
            )}
          </Facts>
        )}
      </Modal>
    </>
  );
}
