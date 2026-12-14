'use client';

import * as React from 'react';
import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { KeyRound, Pencil, Plus } from 'lucide-react';
import {
  Badge,
  Button,
  Callout,
  EmptyState,
  Fact,
  FormActions,
  FormField,
  Input,
  MenuItem,
  Metric,
  Metrics,
  PageHeader,
  RowActions,
  SearchInput,
  Section,
  SkeletonBlock,
  SkeletonRows,
  Table,
  TablePagination,
  Textarea,
  usePagination,
  usePreferences,
  useToast,
} from '@/src/ui';
import { useConsole } from '@/src/console/context';
import { docUrl, guides } from '@/src/console/docs';
import { perm } from '@/src/console/permissions';
import { createRole, fetchProductCatalog, getRole, listRoles, replaceRole } from '@/src/iam/client';
import { revealError, roleCodeError } from '@/src/console/format';
import { LoadError, Restricted, deniedHint, useResource } from './shared';
import { PermissionTree, catalogWithUnknown } from './permission-tree';

function roleGuides(en: boolean) {
  return guides(en, 'iam', 'invalidation', 'catalog', 'playgroundRoles');
}

export function RolesScreen() {
  const { t, en } = usePreferences();
  const { token, tenant, productCode, can } = useConsole();
  const allowed = can(perm.rolesRead);
  const roles = useResource(() => listRoles(token, tenant), [token, tenant], allowed);
  const [query, setQuery] = React.useState('');
  const filtered = React.useMemo(() => {
    const q = query.trim().toLowerCase();
    return (roles.data ?? []).filter((role) => !q || [role.name, role.code, role.description].some((value) => value?.toLowerCase().includes(q)));
  }, [roles.data, query]);
  const page = usePagination(filtered, 25);

  const header = (
    <PageHeader
      crumbs={[{ label: t('Accès', 'Access') }, { label: t('Rôles', 'Roles') }]}
      title={t('Rôles', 'Roles')}
      lead={t(
        `Ensembles de permissions du catalogue ${productCode}, attribués aux identités.`,
        `Sets of ${productCode} catalog permissions, assigned to identities.`,
      )}
      guides={roleGuides(en)}
    />
  );

  if (!allowed) {
    return (
      <>
        {header}
        <Restricted permission={perm.rolesRead} />
      </>
    );
  }

  const create = can(perm.rolesCreate);
  const allRoles = roles.data ?? [];

  return (
    <>
      {header}
      {!roles.loading && !roles.error && allRoles.length > 0 && (
        <div className="screen-metrics">
          <Metrics>
            <Metric label={t('Rôles', 'Roles')} hint={query ? t(`${filtered.length} affiché(s)`, `${filtered.length} shown`) : undefined}>
              {allRoles.length}
            </Metric>
            <Metric label={t('Produit', 'Product')} text>
              {productCode}
            </Metric>
            <Metric label={t('Client', 'Client')} text>
              {tenant}
            </Metric>
          </Metrics>
        </div>
      )}
      <div className="toolbar">
        {create ? (
          <Button asChild>
            <Link href="/roles/new">
              <Plus aria-hidden="true" />
              {t('Créer un rôle', 'Create a role')}
            </Link>
          </Button>
        ) : (
          <Button disabled title={deniedHint(false, perm.rolesCreate, t)}>
            <Plus aria-hidden="true" />
            {t('Créer un rôle', 'Create a role')}
          </Button>
        )}
        <span className="divider" aria-hidden="true" />
        <SearchInput label={t('Rechercher un rôle', 'Search roles')} value={query} onChange={(event) => setQuery(event.target.value)} />
      </div>
      <LoadError message={roles.error} onRetry={roles.reload} />
      {!roles.error && (
        <div className="panel flush">
          {!roles.loading && (roles.data ?? []).length === 0 ? (
            <EmptyState
              icon={KeyRound}
              title={t('Aucun rôle', 'No roles')}
              actions={
                create && (
                  <Button asChild>
                    <Link href="/roles/new">{t('Créer un rôle', 'Create a role')}</Link>
                  </Button>
                )
              }
            >
              {t('Créez un rôle à partir des permissions du catalogue pour l’attribuer aux identités.', 'Create a role from catalog permissions to assign it to identities.')}
            </EmptyState>
          ) : (
            <>
              <Table label={t('Rôles', 'Roles')}>
                <thead>
                  <tr>
                    <th>{t('Rôle', 'Role')}</th>
                    <th>{t('Description', 'Description')}</th>
                    <th>{t('Permissions', 'Permissions')}</th>
                    <th className="actions">
                      <span className="sr-only">{t('Actions', 'Actions')}</span>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {roles.loading ? (
                    <SkeletonRows columns={4} />
                  ) : page.rows.length === 0 ? (
                    <tr>
                      <td colSpan={4}>
                        <EmptyState icon={KeyRound} title={t('Aucun résultat', 'No results')}>
                          {t('Aucun rôle ne correspond à la recherche.', 'No role matches the search.')}
                        </EmptyState>
                      </td>
                    </tr>
                  ) : (
                    page.rows.map((role) => (
                      <tr key={role.code}>
                        <td>
                          <span className="cell-stack">
                            <Link className="cell-link" href={`/roles/${encodeURIComponent(role.code)}`}>
                              {role.name}
                            </Link>
                            <span className="muted mono">{role.code}</span>
                          </span>
                        </td>
                        <td className="muted">
                          <span className="cell-clip" title={role.description || undefined}>
                            {role.description || '—'}
                          </span>
                        </td>
                        <td>
                          <span className={`count${role.permissionCount > 0 ? ' emphasis' : ''}`}>{role.permissionCount}</span>
                        </td>
                        <td className="actions">
                          <RowActions label={t(`Actions pour ${role.name}`, `Actions for ${role.name}`)}>
                            <MenuItem asChild icon={Pencil}>
                              <Link href={`/roles/${encodeURIComponent(role.code)}`}>{can(perm.rolesEdit) ? t('Modifier', 'Edit') : t('Consulter', 'View')}</Link>
                            </MenuItem>
                          </RowActions>
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </Table>
              <TablePagination {...page} />
            </>
          )}
        </div>
      )}
    </>
  );
}

export function RoleEditorScreen({ roleCode }: { roleCode: string | null }) {
  const { t, en } = usePreferences();
  const router = useRouter();
  const { token, tenant, productCode, can, failure } = useConsole();
  const toast = useToast();
  const creating = roleCode === null;
  const editable = creating ? can(perm.rolesCreate) : can(perm.rolesEdit);
  const allowed = can(perm.rolesRead);
  const role = useResource(() => getRole(token, tenant, roleCode ?? ''), [token, tenant, roleCode], allowed && !creating);
  const catalog = useResource(() => fetchProductCatalog(token, productCode), [token, productCode], allowed);
  const [code, setCode] = React.useState('');
  const [name, setName] = React.useState('');
  const [description, setDescription] = React.useState('');
  const [selected, setSelected] = React.useState<Set<string>>(new Set());
  const [busy, setBusy] = React.useState(false);
  const [attempted, setAttempted] = React.useState(false);
  const [error, setError] = React.useState('');

  React.useEffect(() => {
    if (!role.data) return;
    setName(role.data.name);
    setDescription(role.data.description ?? '');
    setSelected(new Set(role.data.permissions.map((permission) => permission.code)));
  }, [role.data]);

  const codeError = creating ? roleCodeError(code, t) : '';
  const nameError = name.trim() ? '' : t('Indiquez le nom du rôle.', 'Enter the role name.');
  const permissionError = selected.size > 0 ? '' : t('Choisissez au moins une permission.', 'Choose at least one permission.');
  const valid = !codeError && !nameError && !permissionError;
  const title = creating ? t('Créer un rôle', 'Create a role') : role.data?.name ?? roleCode ?? '';
  const invalidationDoc = docUrl('invalidation', en);

  const header = (
    <PageHeader
      crumbs={[{ label: t('Accès', 'Access') }, { label: t('Rôles', 'Roles'), href: '/roles' }, { label: creating ? t('Créer', 'Create') : title }]}
      title={title}
      lead={
        creating
          ? t(`Nouveau rôle pour le produit ${productCode}, composé de permissions du catalogue.`, `New role for product ${productCode}, made of catalog permissions.`)
          : role.data && t(`Code ${role.data.code} · catalogue ${role.data.catalogVersion}`, `Code ${role.data.code} · catalog ${role.data.catalogVersion}`)
      }
      guides={roleGuides(en)}
    />
  );

  if (!allowed || (creating && !editable)) {
    return (
      <>
        {header}
        <Restricted permission={!allowed ? perm.rolesRead : perm.rolesCreate} />
      </>
    );
  }
  if (role.loading || catalog.loading) {
    return (
      <>
        {header}
        <div className="panel">
          <SkeletonBlock lines={5} />
        </div>
      </>
    );
  }
  if (role.error || catalog.error) {
    return (
      <>
        {header}
        <LoadError message={role.error || catalog.error} onRetry={() => (role.error ? role.reload() : catalog.reload())} />
      </>
    );
  }

  const permissions = catalogWithUnknown(catalog.data?.permissions ?? [], selected, t('Hors catalogue', 'Not in catalog'));

  return (
    <>
      {header}
      <form
        className="layout-aside"
        onSubmit={(event) => {
          event.preventDefault();
          setAttempted(true);
          if (!valid || !editable) return;
          setBusy(true);
          setError('');
          const body = { name: name.trim(), description: description.trim() || undefined, permissions: [...selected] };
          const request = creating ? createRole(token, tenant, { code, ...body }) : replaceRole(token, tenant, roleCode, body);
          request
            .then((saved) => {
              toast('success', creating ? t('Rôle créé.', 'Role created.') : t('Rôle enregistré.', 'Role saved.'));
              if (creating) router.push(`/roles/${encodeURIComponent(saved.code)}`);
              else role.set(saved);
            })
            .catch((cause: unknown) => setError(failure(cause)))
            .finally(() => setBusy(false));
        }}
      >
        <div className="stack-md">
          {!editable && (
            <Callout tone="info" title={t('Lecture seule', 'Read-only')}>
              {t(`La modification requiert la permission ${perm.rolesEdit}.`, `Editing requires the ${perm.rolesEdit} permission.`)}
            </Callout>
          )}
          {!creating && editable && (
            <Callout
              tone="warning"
              actions={
                invalidationDoc && (
                  <a className="link-action" href={invalidationDoc} target="_blank" rel="noreferrer">
                    {t('Invalidation des sessions', 'Session invalidation')}
                  </a>
                )
              }
            >
              {t(
                'Enregistrer remplace la définition du rôle. Les sessions des identités qui le détiennent sont invalidées et devront se reconnecter.',
                'Saving replaces the role definition. Sessions of identities holding it are invalidated and will have to sign in again.',
              )}
            </Callout>
          )}
          <Section title={t('Informations', 'Information')}>
            <div className="stack-md">
              {creating && (
                <FormField
                  label={t('Code', 'Code')}
                  htmlFor="role-code"
                  help={t('Identifiant stable du rôle, sans espace ; il ne peut plus être modifié. Exemple : MANAGER.', 'Stable role identifier, without spaces; it cannot be changed later. Example: MANAGER.')}
                  error={revealError(attempted, code, codeError)}
                >
                  <Input id="role-code" className="mono" value={code} onChange={(event) => setCode(event.target.value)} required aria-describedby="role-code-help" aria-invalid={revealError(attempted, code, codeError) ? true : undefined} autoComplete="off" spellCheck={false} />
                </FormField>
              )}
              <FormField label={t('Nom', 'Name')} htmlFor="role-name" error={revealError(attempted, name, nameError)}>
                <Input id="role-name" value={name} onChange={(event) => setName(event.target.value)} required disabled={!editable} aria-invalid={revealError(attempted, name, nameError) ? true : undefined} />
              </FormField>
              <FormField label={t('Description', 'Description')} htmlFor="role-description" optional={t('facultatif', 'optional')}>
                <Textarea id="role-description" value={description} onChange={(event) => setDescription(event.target.value)} disabled={!editable} rows={2} />
              </FormField>
            </div>
          </Section>
          <Section
            title={t('Permissions', 'Permissions')}
            description={t(
              `Permissions du Security Catalog ${catalog.data?.displayName ?? productCode}${catalog.data?.catalogVersion ? ` ${catalog.data.catalogVersion}` : ''}, par module et sous-module.`,
              `Security Catalog permissions for ${catalog.data?.displayName ?? productCode}${catalog.data?.catalogVersion ? ` ${catalog.data.catalogVersion}` : ''}, by module and submodule.`,
            )}
          >
            <PermissionTree permissions={permissions} selected={selected} onChange={editable ? setSelected : undefined} />
            {attempted && permissionError && (
              <p className="form-error" role="alert">
                {permissionError}
              </p>
            )}
          </Section>
          {error && <Callout tone="danger">{error}</Callout>}
          {editable && (
            <FormActions>
              <Button type="submit" disabled={busy}>
                {creating ? t('Créer le rôle', 'Create role') : t('Enregistrer', 'Save')}
              </Button>
              <Button asChild variant="outline">
                <Link href="/roles">{t('Annuler', 'Cancel')}</Link>
              </Button>
            </FormActions>
          )}
        </div>
        <aside>
          <Section title={t('Récapitulatif', 'Summary')}>
            <dl className="facts" style={{ gridTemplateColumns: '1fr' }}>
              {creating && <Fact label={t('Code', 'Code')}>{code && !codeError ? <span className="mono">{code.trim()}</span> : <Badge tone="warning">{t('Incomplet', 'Incomplete')}</Badge>}</Fact>}
              <Fact label={t('Nom', 'Name')}>{name.trim() || <Badge tone="warning">{t('Incomplet', 'Incomplete')}</Badge>}</Fact>
              <Fact label={t('Description', 'Description')}>{description.trim() || <Badge>{t('Facultatif', 'Optional')}</Badge>}</Fact>
              <Fact label={t('Permissions', 'Permissions')}>
                {selected.size > 0 ? t(`${selected.size} sélectionnée(s)`, `${selected.size} selected`) : <Badge tone="warning">{t('Incomplet', 'Incomplete')}</Badge>}
              </Fact>
            </dl>
          </Section>
        </aside>
      </form>
    </>
  );
}
