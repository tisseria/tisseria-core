'use client';

import { useEffect, useMemo, useState } from 'react';
import { usePathname, useRouter } from 'next/navigation';
import {
  ChevronsLeft,
  ChevronsRight,
  KeyRound,
  LayoutDashboard,
  ShieldCheck,
  Users,
  Fingerprint,
  Settings,
} from 'lucide-react';
import { Badge, Button, Card, Input, Modal, Preferences, Table, Weave, usePreferences } from '@/src/ui';
import {
  assertConfig,
  createMembership,
  createRole,
  fetchMe,
  fetchMyEffectiveAccess,
  fetchProductCatalog,
  getRole,
  iamConfig,
  listMemberships,
  listRoles,
  logout,
  membershipAction,
  replaceMembershipRoles,
  replaceRole,
  totpEnroll,
  totpVerify,
  reportCompromise,
  type AuthenticatedUser,
  type CatalogPermission,
  type EffectiveAccessContext,
  type Membership,
  type ProductCatalog,
  type ProductRole,
  type ProductRoleSummary,
} from '@/src/iam/client';

type Screen = 'home' | 'product' | 'members' | 'roles' | 'access' | 'security' | 'settings';

const nav: { id: string; fr: string; en: string; items: [string, string, typeof LayoutDashboard, Screen, string][] }[] = [
  {
    id: 'identity',
    fr: 'Identité',
    en: 'Identity',
    items: [
      ['Accueil', 'Home', LayoutDashboard, 'home', '/'],
      ['Produit', 'Product', Fingerprint, 'product', '/product'],
    ],
  },
  {
    id: 'governance',
    fr: 'Gouvernance',
    en: 'Governance',
    items: [
      ['Membres', 'Members', Users, 'members', '/members'],
      ['Rôles', 'Roles', KeyRound, 'roles', '/roles'],
      ['Accès effectif', 'Effective access', ShieldCheck, 'access', '/access'],
    ],
  },
  {
    id: 'account',
    fr: 'Compte',
    en: 'Account',
    items: [
      ['Sécurité', 'Security', ShieldCheck, 'security', '/security'],
      ['Paramètres', 'Settings', Settings, 'settings', '/settings'],
    ],
  },
];

function screenOf(path: string): Screen {
  if (path.startsWith('/product')) return 'product';
  if (path.startsWith('/members')) return 'members';
  if (path.startsWith('/roles')) return 'roles';
  if (path.startsWith('/access') || path.startsWith('/dashboard/access')) return 'access';
  if (path.startsWith('/security') || path.startsWith('/dashboard/security')) return 'security';
  if (path.startsWith('/settings')) return 'settings';
  return 'home';
}

function displayName(user: AuthenticatedUser | null): string {
  return user?.preferredUsername || user?.email || user?.username || user?.userId || '—';
}

export function IamConsole({ token, onSignedOut }: { token: string; onSignedOut: () => void }) {
  const { t } = usePreferences();
  const path = usePathname();
  const router = useRouter();
  const screen = screenOf(path);
  const [collapsed, setCollapsed] = useState(false);
  const [tenant, setTenant] = useState(iamConfig().defaultTenantId);
  const [user, setUser] = useState<AuthenticatedUser | null>(null);
  const [signingOut, setSigningOut] = useState(false);

  useEffect(() => {
    setCollapsed(localStorage.getItem('tisseria-sidebar') === 'collapsed');
    const saved = sessionStorage.getItem('tisseria.tenant');
    if (saved) setTenant(saved);
    void fetchMe(token).then(setUser).catch(() => setUser(null));
  }, [token]);

  function chooseTenant(value: string) {
    setTenant(value);
    sessionStorage.setItem('tisseria.tenant', value);
  }

  async function signOut() {
    setSigningOut(true);
    void logout(token).catch(() => undefined);
    onSignedOut();
  }

  const current = nav.flatMap((group) => group.items).find((item) => item[3] === screen);

  return (
    <div className="shell">
      <aside className={`side${collapsed ? ' is-collapsed' : ''}`}>
        <div className="brand-row">
          <a className="brand" href="/" onClick={(event) => { event.preventDefault(); router.push('/'); }}>
            <img src="/logo-color.png" alt="Tisseria" />
            <small>CONSOLE</small>
          </a>
          <button
            className="collapse-btn"
            type="button"
            aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
            onClick={() => {
              const next = !collapsed;
              setCollapsed(next);
              localStorage.setItem('tisseria-sidebar', next ? 'collapsed' : 'open');
            }}
          >
            {collapsed ? <ChevronsRight size={16} /> : <ChevronsLeft size={16} />}
          </button>
        </div>
        <nav className="nav">
          {nav.map((group) => (
            <div key={group.id}>
              <div className="navlabel group-label">{t(group.fr, group.en)}</div>
              {group.items.map(([fr, en, Icon, id, href]) => (
                <button key={id} type="button" className={screen === id ? 'active' : ''} onClick={() => router.push(href)}>
                  <Icon size={16} />
                  <span className="navlabel">{t(fr, en)}</span>
                </button>
              ))}
            </div>
          ))}
        </nav>
        <Weave className="side-art" />
        <div className="sidefoot">
          <span className="session-dot on navlabel">{displayName(user)}</span>
        </div>
      </aside>
      <div className="main">
        <div className="toolbar">
          <label className="tenant-field">
            <span>{t('Tenant', 'Tenant')}</span>
            <Input value={tenant} onChange={(event) => chooseTenant(event.target.value)} aria-label="Tenant" />
          </label>
          <div className="grow" />
          <Button variant="outline" onClick={() => void signOut()} disabled={signingOut}>
            {t('Quitter', 'Sign out')}
          </Button>
          <Preferences />
        </div>
        <header className="console-header">
          <div className="header-copy">
            <div className="kicker">{user?.productCode ?? iamConfig().productCode}</div>
            <div className="header-title">{current ? t(current[0], current[1]) : 'Console'}</div>
            <div className="muted">{displayName(user)}</div>
          </div>
          <Weave className="header-art" />
        </header>
        <div className="content page-body">
          {screen === 'home' && <Home token={token} tenant={tenant} user={user} />}
          {screen === 'product' && <Product token={token} />}
          {screen === 'members' && <Members token={token} tenant={tenant} />}
          {screen === 'roles' && <Roles token={token} tenant={tenant} />}
          {screen === 'access' && <Access token={token} tenant={tenant} />}
          {screen === 'security' && <Security token={token} onSignedOut={onSignedOut} />}
          {screen === 'settings' && <SettingsScreen />}
        </div>
      </div>
    </div>
  );
}

function Home({ token, tenant, user }: { token: string; tenant: string; user: AuthenticatedUser | null }) {
  const { t } = usePreferences();
  const [catalog, setCatalog] = useState<ProductCatalog | null>(null);
  const [members, setMembers] = useState<Membership[] | null>(null);
  const [roles, setRoles] = useState<ProductRoleSummary[] | null>(null);
  const [access, setAccess] = useState<EffectiveAccessContext | null>(null);
  const [notes, setNotes] = useState<string[]>([]);

  useEffect(() => {
    let alive = true;
    setNotes([]);
    const note = (label: string, error: unknown) => {
      if (!alive) return;
      setNotes((current) => [...current, `${label}: ${error instanceof Error ? error.message : 'error'}`]);
    };
    void fetchProductCatalog(token).then((value) => alive && setCatalog(value)).catch((error) => note('catalog', error));
    void listMemberships(token, tenant).then((value) => alive && setMembers(value)).catch((error) => note('memberships', error));
    void listRoles(token, tenant).then((value) => alive && setRoles(value)).catch((error) => note('roles', error));
    void fetchMyEffectiveAccess(token, tenant).then((value) => alive && setAccess(value)).catch((error) => note('access', error));
    return () => {
      alive = false;
    };
  }, [token, tenant]);

  const modules = useMemo(() => {
    const map = new Map<string, number>();
    for (const permission of catalog?.permissions ?? []) map.set(permission.module, (map.get(permission.module) ?? 0) + 1);
    return [...map.entries()];
  }, [catalog]);

  return (
    <>
      <section className="home-band">
        <div>
          <div className="kicker">{t('Bonjour', 'Hello')}</div>
          <h1>{displayName(user)}</h1>
          <p>
            {t('Le produit est choisi par l’hôte. Ce tenant est celui que vous connaissez déjà.', 'The host selects the product. This tenant is one you already know.')}
          </p>
        </div>
        <Weave className="home-weave" />
      </section>
      <div className="metrics">
        <Card className="metric"><span className="muted">{t('Membres actifs', 'Active members')}</span><b>{count(members, (item) => item.state === 'ACTIVE')}</b></Card>
        <Card className="metric"><span className="muted">{t('Rôles produit', 'Product roles')}</span><b>{roles ? roles.length : '—'}</b></Card>
        <Card className="metric"><span className="muted">{t('Permissions effectives', 'Effective permissions')}</span><b>{access ? access.effectivePermissions.length : '—'}</b></Card>
        <Card className="metric"><span className="muted">{t('Catalogue', 'Catalog')}</span><b>{catalog ? catalog.permissions.length : '—'}</b></Card>
      </div>
      <div className="split">
        <Card>
          <h2>{t('Membres du tenant', 'Tenant members')}</h2>
          <MemberTable rows={members?.slice(0, 8) ?? []} empty={members ? t('Aucun membership.', 'No memberships.') : t('Lecture en cours.', 'Reading.')} />
        </Card>
        <Card>
          <h2>{catalog?.displayName || catalog?.productCode || t('Produit', 'Product')}</h2>
          <p className="muted">{catalog?.catalogVersion ? `catalog ${catalog.catalogVersion}` : t('Catalogue non lu.', 'Catalog not loaded.')}</p>
          <div className="module-list">
            {modules.map(([name, total]) => (
              <div className="item" key={name}><span className="tile">{total}</span><strong>{name}</strong></div>
            ))}
          </div>
        </Card>
      </div>
      {notes.length > 0 && <Card><p className="muted">{notes.join(' · ')}</p></Card>}
    </>
  );
}

function Product({ token }: { token: string }) {
  const { t } = usePreferences();
  const [catalog, setCatalog] = useState<ProductCatalog | null>(null);
  const [error, setError] = useState('');

  useEffect(() => {
    void fetchProductCatalog(token).then(setCatalog).catch((reason) => setError(reason instanceof Error ? reason.message : 'error'));
  }, [token]);

  const groups = useMemo(() => {
    const map = new Map<string, CatalogPermission[]>();
    for (const permission of catalog?.permissions ?? []) {
      const key = permission.module || '—';
      map.set(key, [...(map.get(key) ?? []), permission]);
    }
    return [...map.entries()];
  }, [catalog]);

  return (
    <div className="stack-lg">
      <Card>
        <div className="kicker">{t('Identité produit', 'Product identity')}</div>
        <h2>{catalog?.displayName || catalog?.productCode || '—'}</h2>
        <p className="muted">{catalog ? `${catalog.productCode} · ${catalog.catalogVersion ?? '—'} · ${catalog.schemaVersion ?? '—'}` : error || t('Lecture du catalogue.', 'Reading the catalog.')}</p>
      </Card>
      {groups.map(([module, permissions]) => (
        <Card key={module}>
          <h3>{module}</h3>
          <Table>
            <thead><tr><th>{t('Permission', 'Permission')}</th><th>{t('Ressource', 'Resource')}</th><th>{t('Action', 'Action')}</th><th>{t('Fonction', 'Feature')}</th></tr></thead>
            <tbody>
              {permissions.map((permission) => (
                <tr key={permission.code}>
                  <td><strong>{permission.code}</strong><div className="muted">{permission.label || ''}</div></td>
                  <td>{permission.subModule}</td>
                  <td>{permission.action || '—'}</td>
                  <td>{permission.commercialFeature || '—'}</td>
                </tr>
              ))}
            </tbody>
          </Table>
        </Card>
      ))}
    </div>
  );
}

function Members({ token, tenant }: { token: string; tenant: string }) {
  const { t } = usePreferences();
  const [rows, setRows] = useState<Membership[]>([]);
  const [roles, setRoles] = useState<ProductRoleSummary[]>([]);
  const [error, setError] = useState('');
  const [userId, setUserId] = useState('');
  const [picked, setPicked] = useState<string[]>([]);
  const [editing, setEditing] = useState<Membership | null>(null);
  const [busy, setBusy] = useState(false);

  async function reload() {
    setError('');
    try {
      const [memberships, productRoles] = await Promise.all([listMemberships(token, tenant), listRoles(token, tenant).catch(() => [])]);
      setRows(memberships);
      setRoles(productRoles);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : 'error');
    }
  }

  useEffect(() => { void reload(); }, [token, tenant]);

  async function run(work: () => Promise<unknown>) {
    setBusy(true);
    setError('');
    try {
      await work();
      await reload();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : 'error');
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="stack-lg">
      <Card>
        <h2>{t('Ajouter une personne', 'Add a person')}</h2>
        <p className="muted">{t('Le tenant existe déjà. Cette action ne crée pas un client.', 'The tenant already exists. This action does not open a customer.')}</p>
        <div className="form-row">
          <Input placeholder="userId" value={userId} onChange={(event) => setUserId(event.target.value)} />
          <Button
            disabled={busy || !userId.trim() || picked.length === 0}
            onClick={() => void run(async () => { await createMembership(token, tenant, userId.trim(), picked); setUserId(''); })}
          >
            {t('Accorder', 'Grant')}
          </Button>
        </div>
        <div className="checks">
          {roles.map((role) => (
            <label key={role.code}>
              <input type="checkbox" checked={picked.includes(role.code)} onChange={() => setPicked((current) => current.includes(role.code) ? current.filter((code) => code !== role.code) : [...current, role.code])} />
              {role.code}
            </label>
          ))}
        </div>
      </Card>
      {error && <Card><p className="muted">{error}</p></Card>}
      <Card>
        <MemberTable
          rows={rows}
          empty={t('Aucun membership sur ce tenant.', 'No memberships on this tenant.')}
          onEdit={setEditing}
          onAction={(row, action) => void run(() => membershipAction(token, tenant, row.userId, action))}
        />
      </Card>
      <Modal open={!!editing} onOpenChange={(open) => !open && setEditing(null)} title={t('Rôles du membre', 'Member roles')} description={editing?.userId ?? ''}>
        {editing && (
          <RoleChecks
            roles={roles}
            selected={editing.roles}
            onChange={(next) => setEditing({ ...editing, roles: next })}
            onSave={() => void run(async () => { await replaceMembershipRoles(token, tenant, editing.userId, editing.roles); setEditing(null); })}
          />
        )}
      </Modal>
    </div>
  );
}

function Roles({ token, tenant }: { token: string; tenant: string }) {
  const { t } = usePreferences();
  const [rows, setRows] = useState<ProductRoleSummary[]>([]);
  const [catalog, setCatalog] = useState<CatalogPermission[]>([]);
  const [selected, setSelected] = useState<ProductRole | null>(null);
  const [draft, setDraft] = useState({ code: '', name: '', description: '' });
  const [picked, setPicked] = useState<string[]>([]);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function reload() {
    const [roleRows, product] = await Promise.all([listRoles(token, tenant), fetchProductCatalog(token).catch(() => null)]);
    setRows(roleRows);
    setCatalog(product?.permissions ?? []);
  }

  useEffect(() => {
    void reload().catch((reason) => setError(reason instanceof Error ? reason.message : 'error'));
  }, [token, tenant]);

  async function open(code: string) {
    setError('');
    try {
      const role = await getRole(token, tenant, code);
      setSelected(role);
      setPicked(role.permissions.map((permission) => permission.code));
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : 'error');
    }
  }

  async function saveNew() {
    setBusy(true);
    setError('');
    try {
      await createRole(token, tenant, { ...draft, permissions: picked });
      setDraft({ code: '', name: '', description: '' });
      setPicked([]);
      await reload();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : 'error');
    } finally {
      setBusy(false);
    }
  }

  async function saveExisting() {
    if (!selected) return;
    setBusy(true);
    setError('');
    try {
      const updated = await replaceRole(token, tenant, selected.code, {
        name: selected.name,
        description: selected.description,
        permissions: picked,
      });
      setSelected(updated);
      await reload();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : 'error');
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="split">
      <div className="stack-lg">
        <Card>
          <h2>{t('Nouveau rôle', 'New role')}</h2>
          <p className="muted">{t('Chaque permission est copiée depuis le catalogue courant.', 'Each permission is copied from the current catalog.')}</p>
          <div className="form-grid">
            <Input placeholder="code" value={draft.code} onChange={(event) => setDraft({ ...draft, code: event.target.value })} />
            <Input placeholder={t('nom', 'name')} value={draft.name} onChange={(event) => setDraft({ ...draft, name: event.target.value })} />
            <Input placeholder={t('description', 'description')} value={draft.description} onChange={(event) => setDraft({ ...draft, description: event.target.value })} />
          </div>
          <Button disabled={busy || !draft.code.trim() || !draft.name.trim()} onClick={() => void saveNew()}>{t('Créer', 'Create')}</Button>
        </Card>
        {error && <Card><p className="muted">{error}</p></Card>}
        <Table>
          <thead><tr><th>{t('Code', 'Code')}</th><th>{t('Nom', 'Name')}</th><th>{t('Permissions', 'Permissions')}</th></tr></thead>
          <tbody>
            {rows.map((role) => (
              <tr key={role.code} onClick={() => void open(role.code)} style={{ cursor: 'pointer' }}>
                <td><strong>{role.code}</strong></td>
                <td>{role.name}<div className="muted">{role.description}</div></td>
                <td>{role.permissionCount}</td>
              </tr>
            ))}
          </tbody>
        </Table>
      </div>
      <Card>
        {selected ? (
          <>
            <div className="kicker">{selected.catalogVersion}</div>
            <h2>{selected.code}</h2>
            <Input value={selected.name} onChange={(event) => setSelected({ ...selected, name: event.target.value })} />
            <Input value={selected.description} onChange={(event) => setSelected({ ...selected, description: event.target.value })} />
            <PermissionChecks catalog={catalog} picked={picked} onChange={setPicked} />
            <Button disabled={busy} onClick={() => void saveExisting()}>{t('Remplacer', 'Replace')}</Button>
          </>
        ) : (
          <p className="muted">{t('Choisissez un rôle pour lire les permissions copiées.', 'Choose a role to read the copied permissions.')}</p>
        )}
      </Card>
    </div>
  );
}

function Access({ token, tenant }: { token: string; tenant: string }) {
  const { t } = usePreferences();
  const [access, setAccess] = useState<EffectiveAccessContext | null>(null);
  const [error, setError] = useState('');
  useEffect(() => {
    setAccess(null);
    void fetchMyEffectiveAccess(token, tenant).then(setAccess).catch((reason) => setError(reason instanceof Error ? reason.message : 'error'));
  }, [token, tenant]);
  if (!access) return <Card><p className="muted">{error || t('Calcul de l’accès effectif.', 'Resolving effective access.')}</p></Card>;
  return (
    <div className="stack-lg">
      <div className="metrics">
        <Card className="metric"><span className="muted">user</span><b className="metric-id">{access.userId}</b></Card>
        <Card className="metric"><span className="muted">tenant</span><b className="metric-id">{access.tenantId}</b></Card>
        <Card className="metric"><span className="muted">{t('Rôles', 'Roles')}</span><b>{access.roles.length}</b></Card>
        <Card className="metric"><span className="muted">{t('Valide jusqu’au', 'Valid until')}</span><b className="metric-id">{access.validUntil}</b></Card>
      </div>
      <div className="split equal">
        <Card>
          <h2>{t('Permissions effectives', 'Effective permissions')}</h2>
          <div className="checks">{access.effectivePermissions.map((code) => <Badge key={code}>{code}</Badge>)}</div>
        </Card>
        <Card>
          <h2>{t('Permissions restreintes', 'Restricted permissions')}</h2>
          {access.restrictedPermissions.length === 0 ? <p className="muted">{t('Aucune restriction.', 'No restriction.')}</p> : access.restrictedPermissions.map((item) => (
            <div className="item" key={item.permission}><strong>{item.permission}</strong><span className="muted">{item.reason}</span></div>
          ))}
        </Card>
      </div>
    </div>
  );
}

function Security({ token, onSignedOut }: { token: string; onSignedOut: () => void }) {
  const { t } = usePreferences();
  const [secret, setSecret] = useState('');
  const [code, setCode] = useState('');
  const [notice, setNotice] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function run(work: () => Promise<string>) {
    setBusy(true);
    setError('');
    try {
      setNotice(await work());
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : 'error');
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="split equal">
      <Card className="stack">
        <h2>TOTP</h2>
        <p className="muted">{t('Enrôlement volontaire sur la session courante.', 'Voluntary enrollment on the current session.')}</p>
        <Button disabled={busy} onClick={() => void run(async () => { const result = await totpEnroll(token); setSecret(result.secretCode); return t('Secret reçu.', 'Secret received.'); })}>{t('Enrôler', 'Enroll')}</Button>
        {secret && <p className="code">{secret}</p>}
        <Input placeholder={t('code', 'code')} value={code} onChange={(event) => setCode(event.target.value)} />
        <Button disabled={busy || !code.trim()} onClick={() => void run(async () => { await totpVerify(token, code.trim()); return t('TOTP confirmé.', 'TOTP confirmed.'); })}>{t('Vérifier', 'Verify')}</Button>
      </Card>
      <Card className="stack">
        <h2>{t('Compromission', 'Compromise')}</h2>
        <p className="muted">{t('Révoque les sessions Cognito du compte authentifié.', 'Revokes Cognito sessions for the authenticated account.')}</p>
        <Button
          disabled={busy}
          onClick={() => void run(async () => { await reportCompromise(token); onSignedOut(); return ''; })}
        >
          {t('Signaler et quitter', 'Report and sign out')}
        </Button>
        {notice && <p className="muted">{notice}</p>}
        {error && <p className="muted">{error}</p>}
      </Card>
    </div>
  );
}

function SettingsScreen() {
  const { t, dark, en } = usePreferences();
  let gateway = '';
  try {
    assertConfig();
    gateway = iamConfig().gatewayBaseUrl;
  } catch (reason) {
    gateway = reason instanceof Error ? reason.message : '';
  }
  return (
    <div className="metrics">
      <Card className="metric"><span className="muted">{t('Passerelle', 'Gateway')}</span><b className="metric-id">{gateway}</b></Card>
      <Card className="metric"><span className="muted">{t('Produit hôte', 'Host product')}</span><b className="metric-id">{iamConfig().productCode}</b></Card>
      <Card className="metric"><span className="muted">{t('Thème', 'Theme')}</span><b className="metric-id">{dark ? 'Black & Olive' : 'Sand & Terracotta'}</b></Card>
      <Card className="metric"><span className="muted">{t('Langue', 'Language')}</span><b className="metric-id">{en ? 'EN' : 'FR'}</b></Card>
    </div>
  );
}

function MemberTable({
  rows,
  empty,
  onEdit,
  onAction,
}: {
  rows: Membership[];
  empty: string;
  onEdit?: (row: Membership) => void;
  onAction?: (row: Membership, action: 'suspend' | 'activate' | 'remove') => void;
}) {
  const { t } = usePreferences();
  if (rows.length === 0) return <p className="muted">{empty}</p>;
  return (
    <Table>
      <thead>
        <tr>
          <th>userId</th>
          <th>{t('Rôles', 'Roles')}</th>
          <th>{t('État', 'State')}</th>
          <th>{t('Origine', 'Origin')}</th>
          {onAction && <th />}
        </tr>
      </thead>
      <tbody>
        {rows.map((row) => (
          <tr key={row.membershipId}>
            <td><strong>{row.userId}</strong></td>
            <td>{row.roles.join(', ') || '—'}</td>
            <td><Badge development={row.state !== 'ACTIVE'}>{row.state}</Badge></td>
            <td>{row.origin}</td>
            {onAction && (
              <td className="row">
                {onEdit && <button className="btn" type="button" onClick={() => onEdit(row)}>{t('Rôles', 'Roles')}</button>}
                {row.state === 'ACTIVE' && <button className="btn" type="button" onClick={() => onAction(row, 'suspend')}>{t('Suspendre', 'Suspend')}</button>}
                {row.state === 'SUSPENDED' && <button className="btn" type="button" onClick={() => onAction(row, 'activate')}>{t('Activer', 'Activate')}</button>}
                {row.state !== 'REMOVED' && <button className="btn" type="button" onClick={() => onAction(row, 'remove')}>{t('Retirer', 'Remove')}</button>}
              </td>
            )}
          </tr>
        ))}
      </tbody>
    </Table>
  );
}

function RoleChecks({ roles, selected, onChange, onSave }: { roles: ProductRoleSummary[]; selected: string[]; onChange: (roles: string[]) => void; onSave: () => void }) {
  const { t } = usePreferences();
  return (
    <>
      <div className="checks">
        {roles.map((role) => (
          <label key={role.code}>
            <input type="checkbox" checked={selected.includes(role.code)} onChange={() => onChange(selected.includes(role.code) ? selected.filter((code) => code !== role.code) : [...selected, role.code])} />
            {role.name}
          </label>
        ))}
      </div>
      <Button disabled={selected.length === 0} onClick={onSave}>{t('Remplacer', 'Replace')}</Button>
    </>
  );
}

function PermissionChecks({ catalog, picked, onChange }: { catalog: CatalogPermission[]; picked: string[]; onChange: (codes: string[]) => void }) {
  return (
    <div className="checks perm-checks">
      {catalog.map((permission) => (
        <label key={permission.code}>
          <input
            type="checkbox"
            checked={picked.includes(permission.code)}
            onChange={() => onChange(picked.includes(permission.code) ? picked.filter((code) => code !== permission.code) : [...picked, permission.code])}
          />
          <span>{permission.code}</span>
        </label>
      ))}
    </div>
  );
}

function count(rows: Membership[] | null, predicate: (row: Membership) => boolean): string | number {
  if (!rows) return '—';
  return rows.filter(predicate).length;
}
