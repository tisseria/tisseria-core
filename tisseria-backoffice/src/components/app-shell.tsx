'use client';

import * as React from 'react';
import Link from 'next/link';
import { usePathname } from 'next/navigation';
import * as Popover from '@radix-ui/react-popover';
import {
  BookOpen,
  Boxes,
  Building2,
  ChevronDown,
  Check,
  Fingerprint,
  KeyRound,
  Languages,
  LayoutDashboard,
  LogOut,
  Menu as MenuIcon,
  Moon,
  PanelLeftClose,
  PanelLeftOpen,
  Settings,
  ShieldCheck,
  Sun,
  UserRoundCheck,
  Users,
  X,
} from 'lucide-react';
import { Button, Callout, Input, Menu, MenuContent, MenuItem, MenuLabel, MenuSeparator, MenuTrigger, Tooltip, preferenceKeys, usePreferences } from '@/src/ui';
import { displayName, initials, useConsole } from '@/src/console/context';
import { perm, type PermissionCode } from '@/src/console/permissions';
import { docUrl } from '@/src/console/docs';
import { ConsoleAccessDeniedError, listRegisteredProducts } from '@/src/iam/client';
import { useResource } from '@/src/screens/shared';
import { activeService, ServicePicker } from './services';

type NavItem = {
  href: string;
  fr: string;
  en: string;
  icon: React.ComponentType<{ 'aria-hidden'?: boolean | 'true' }>;
  match: (path: string) => boolean;
  /** Hide when the session lacks every listed effective permission. */
  requiresAny?: PermissionCode[];
};
type NavGroup = { fr: string; en: string; items: NavItem[] };

export const navigation: NavGroup[] = [
  {
    fr: 'Vue d’ensemble',
    en: 'Overview',
    items: [{
      href: '/iam',
      fr: 'Accueil IAM',
      en: 'IAM home',
      icon: LayoutDashboard,
      match: (path) => path === '/iam',
    }],
  },
  {
    fr: 'Accès',
    en: 'Access',
    items: [
      { href: '/identities', fr: 'Utilisateurs', en: 'Users', icon: Users, match: (path) => path.startsWith('/identities') || path.startsWith('/members'), requiresAny: [perm.membershipsRead] },
      { href: '/roles', fr: 'Rôles', en: 'Roles', icon: KeyRound, match: (path) => path.startsWith('/roles'), requiresAny: [perm.rolesRead] },
      {
        href: '/product-access',
        fr: 'Accès aux produits',
        en: 'Product access',
        icon: ShieldCheck,
        match: (path) => path === '/product-access' || path.startsWith('/product-access/'),
        requiresAny: [perm.grantsTenantManage, perm.grantsGlobalManage],
      },
      { href: '/access', fr: 'Mon accès', en: 'My access', icon: UserRoundCheck, match: (path) => path.startsWith('/access') },
    ],
  },
  {
    fr: 'Produit',
    en: 'Product',
    items: [{
      href: '/catalog',
      fr: 'Catalogue de permissions',
      en: 'Permission catalog',
      icon: Boxes,
      match: (path) => path.startsWith('/catalog') || path === '/product' || path.startsWith('/product/'),
      requiresAny: [perm.rolesRead],
    }],
  },
  {
    fr: 'Compte',
    en: 'Account',
    items: [
      { href: '/security', fr: 'Sécurité', en: 'Security', icon: Fingerprint, match: (path) => path.startsWith('/security') },
      { href: '/settings', fr: 'Préférences', en: 'Preferences', icon: Settings, match: (path) => path.startsWith('/settings') },
    ],
  },
];

const platformNavigation: NavGroup[] = [
  { fr: 'Plateforme', en: 'Platform', items: [{ href: '/', fr: 'Accueil', en: 'Home', icon: LayoutDashboard, match: path => path === '/' }] },
  ...navigation.slice(-1),
];

function useCollapsed() {
  const [collapsed, setCollapsed] = React.useState(() => typeof document !== 'undefined' && document.documentElement.dataset.sidebar === 'collapsed');
  const toggle = React.useCallback(() => {
    setCollapsed((current) => {
      const next = !current;
      if (next) document.documentElement.dataset.sidebar = 'collapsed';
      else delete document.documentElement.dataset.sidebar;
      localStorage.setItem(preferenceKeys.sidebar, next ? 'collapsed' : 'expanded');
      return next;
    });
  }, []);
  return [collapsed, toggle] as const;
}

export function AppShell({ children }: { children: React.ReactNode }) {
  const pathname = usePathname() || '/';
  const service = activeService(pathname);
  const { t, en, dark, toggleTheme, toggleLanguage } = usePreferences();
  const { user, signOut } = useConsole();
  const [navOpen, setNavOpen] = React.useState(false);
  const [collapsed, toggleCollapsed] = useCollapsed();
  const developers = docUrl('home', en);
  const name = displayName(user);

  React.useEffect(() => setNavOpen(false), [pathname]);
  React.useEffect(() => {
    if (!navOpen) return;
    (document.querySelector<HTMLElement>('#console-nav .nav-item[aria-current=page]') ?? document.querySelector<HTMLElement>('#console-nav .nav-item'))?.focus();
    const onKey = (event: KeyboardEvent) => event.key === 'Escape' && setNavOpen(false);
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [navOpen]);

  return (
    <div className={`shell${navOpen ? ' nav-open' : ''}`}>
      <header className="masthead">
        <button
          className="mast-btn menu-toggle"
          type="button"
          aria-expanded={navOpen}
          aria-controls="console-nav"
          aria-label={navOpen ? t('Fermer le menu', 'Close menu') : t('Ouvrir le menu', 'Open menu')}
          onClick={() => setNavOpen((open) => !open)}
        >
          {navOpen ? <X aria-hidden="true" /> : <MenuIcon aria-hidden="true" />}
        </button>
        <Link className="brand-mark" href="/" aria-label={t('Tisseria, accueil de la console', 'Tisseria, console home')}>
          <img src="/logo-light.svg" alt="Tisseria" />
        </Link>
        <span className="universe-chip">CONSOLE_</span>
        <ServicePicker active={service?.name} />
        {service && <ContextSwitcher />}
        <div className="grow" />
        {developers && (
          <a className="mast-btn mast-docs" href={developers} target="_blank" rel="noreferrer">
            <BookOpen aria-hidden="true" />
            <span className="mast-label">Developers</span>
          </a>
        )}
        <button className="mast-btn" type="button" onClick={toggleLanguage} aria-label={t('Passer en anglais', 'Switch to French')}>
          <Languages aria-hidden="true" />
          <span>{en ? 'EN' : 'FR'}</span>
        </button>
        <button className="mast-btn" type="button" onClick={toggleTheme} aria-label={dark ? t('Thème clair', 'Light theme') : t('Thème sombre', 'Dark theme')}>
          {dark ? <Sun aria-hidden="true" /> : <Moon aria-hidden="true" />}
        </button>
        <span className="mast-sep" aria-hidden="true" />
        <Menu>
          <MenuTrigger asChild>
            <button className="mast-btn" type="button" aria-label={t('Menu du compte', 'Account menu')}>
              <span className="avatar" aria-hidden="true">
                {initials(name)}
              </span>
              <ChevronDown className="mast-caret" aria-hidden="true" />
            </button>
          </MenuTrigger>
          <MenuContent>
            <div className="menu-head">
              <strong>{name || t('Compte connecté', 'Signed-in account')}</strong>
              {user?.email && user.email !== name && <span className="muted">{user.email}</span>}
            </div>
            <MenuSeparator />
            <MenuItem asChild icon={UserRoundCheck}>
              <Link href="/access">{t('Mon accès', 'My access')}</Link>
            </MenuItem>
            <MenuItem asChild icon={ShieldCheck}>
              <Link href="/security">{t('Sécurité du compte', 'Account security')}</Link>
            </MenuItem>
            <MenuItem asChild icon={Settings}>
              <Link href="/settings">{t('Préférences', 'Preferences')}</Link>
            </MenuItem>
            {developers && (
              <MenuItem asChild icon={BookOpen} className="only-compact">
                <a href={developers} target="_blank" rel="noreferrer">
                  Developers
                </a>
              </MenuItem>
            )}
            <MenuSeparator />
            <MenuItem icon={LogOut} onSelect={() => void signOut()}>
              {t('Se déconnecter', 'Sign out')}
            </MenuItem>
          </MenuContent>
        </Menu>
      </header>

      <aside className="side" id="console-nav" aria-label={t('Navigation principale', 'Main navigation')}>
        <SideNav pathname={pathname} collapsed={collapsed} groups={service ? navigation : platformNavigation} />
        <div className="side-foot">
          <button
            className="nav-item collapse-toggle"
            type="button"
            onClick={toggleCollapsed}
            aria-label={collapsed ? t('Déplier le menu', 'Expand menu') : t('Replier le menu', 'Collapse menu')}
            aria-pressed={collapsed}
          >
            {collapsed ? <PanelLeftOpen aria-hidden="true" /> : <PanelLeftClose aria-hidden="true" />}
            <span className="nav-text">{t('Replier le menu', 'Collapse menu')}</span>
          </button>
        </div>
      </aside>
      <button className="nav-overlay" type="button" tabIndex={-1} aria-hidden="true" onClick={() => setNavOpen(false)} />

      <main className="main" id="content">
        <div className="content">{children}</div>
      </main>
    </div>
  );
}

function filterNavGroups(groups: NavGroup[], can: (code: PermissionCode) => boolean): NavGroup[] {
  return groups
    .map((group) => ({
      ...group,
      items: group.items.filter((item) => !item.requiresAny?.length || item.requiresAny.some((code) => can(code))),
    }))
    .filter((group) => group.items.length > 0);
}

export function SideNav({ pathname, collapsed = false, groups = navigation }: { pathname: string; collapsed?: boolean; groups?: NavGroup[] }) {
  const { t } = usePreferences();
  const { can } = useConsole();
  const visible = React.useMemo(() => filterNavGroups(groups, can), [groups, can]);
  return (
    <nav className="nav">
      {visible.map((group) => (
        <div className="nav-group" key={group.en} role="group" aria-label={t(group.fr, group.en)}>
          <div className="nav-label" aria-hidden="true">
            {t(group.fr, group.en)}
          </div>
          {group.items.map((item) => {
            const Icon = item.icon;
            const label = t(item.fr, item.en);
            const link = (
              <Link className="nav-item" href={item.href} aria-current={item.match(pathname) ? 'page' : undefined} aria-label={collapsed ? label : undefined}>
                <Icon aria-hidden="true" />
                <span className="nav-text">{label}</span>
              </Link>
            );
            return collapsed ? (
              <Tooltip key={item.href} content={label} side="right">
                {link}
              </Tooltip>
            ) : (
              <React.Fragment key={item.href}>{link}</React.Fragment>
            );
          })}
        </div>
      ))}
    </nav>
  );
}

function ContextSwitcher() {
  const { t, en } = usePreferences();
  const { token, productCode, tenant, recentTenants, switchTenant, failure } = useConsole();
  const [open, setOpen] = React.useState(false);
  const [value, setValue] = React.useState('');
  const [busy, setBusy] = React.useState(false);
  const [error, setError] = React.useState('');
  const [query, setQuery] = React.useState('');
  const products = useResource(() => listRegisteredProducts(token), [token], open);
  const productDoc = docUrl('registerProduct', en);

  async function choose(next: string) {
    setError('');
    setBusy(true);
    try {
      await switchTenant(next);
      setValue('');
      setOpen(false);
    } catch (cause) {
      if (cause instanceof ConsoleAccessDeniedError) setError(t('Aucun accès console pour ce client.', 'No console access for this client.'));
      else setError(failure(cause));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Popover.Root
      open={open}
      onOpenChange={(next) => {
        setOpen(next);
        if (!next) setError('');
      }}
    >
      <Popover.Trigger asChild>
        <button className="ctx-trigger" type="button" aria-label={t(`Contexte : produit ${productCode}, client ${tenant}. Changer de client`, `Context: product ${productCode}, client ${tenant}. Change client`)}>
          <span className="ctx-part secondary">
            <small>{t('Produit', 'Product')}</small>
            <strong>{productCode}</strong>
          </span>
          <span className="ctx-divider" aria-hidden="true" />
          <span className="ctx-part">
            <small>{t('Client', 'Client')}</small>
            <strong>{tenant}</strong>
          </span>
          <ChevronDown aria-hidden="true" />
        </button>
      </Popover.Trigger>
      <Popover.Portal>
        <Popover.Content className="menu ctx-panel" align="start" sideOffset={6} collisionPadding={12}>
          <section>
            <h3>{t('Produit', 'Product')}</h3>
            <div className="ctx-option" aria-current="true">
              <Boxes aria-hidden="true" />
              <span className="grow">{productCode}</span>
            </div>
            <Input aria-label={t('Rechercher un produit', 'Search products')} placeholder={t('Rechercher un produit', 'Search products')} value={query} onChange={(event) => setQuery(event.target.value)} />
            {products.loading && <p role="status">{t('Chargement…', 'Loading…')}</p>}
            {(products.error || products.forbidden) && <Callout tone="danger" actions={<Button onClick={products.reload}>{t('Réessayer', 'Retry')}</Button>}>{t('Catalogue de produits indisponible.', 'Product catalog unavailable.')}</Callout>}
            {products.data && !products.loading && <>
              {!products.data.includes(productCode) && <p role="status">{t('Le produit actif ne figure plus dans le catalogue.', 'The active product is no longer listed in the catalog.')}</p>}
              {!products.data.length && <p>{t('Aucun produit enregistré.', 'No registered products.')}</p>}
              {!!products.data.length && !products.data.some(code => code.toLowerCase().includes(query.trim().toLowerCase())) && <p>{t('Aucun résultat.', 'No results.')}</p>}
              <ul className="registered-products">
                {products.data.filter(code => code !== productCode && code.toLowerCase().includes(query.trim().toLowerCase())).map(code => <li key={code} className="ctx-option"><span className="grow">{code}</span><small>{t('Non sélectionnable dans cette session', 'Not selectable in this session')}</small></li>)}
              </ul>
            </>}
            <p className="form-help">
              {t(
                'Le produit est fixé par la session (adresse de la passerelle). Pour administrer un autre produit, ouvrez sa console.',
                'The product is set by the session (gateway address). To administer another product, open its console.',
              )}{' '}
              {productDoc && (
                <a href={productDoc} target="_blank" rel="noreferrer">
                  {t('En savoir plus', 'Learn more')}
                </a>
              )}
            </p>
          </section>
          <section>
            <h3>{t('Client', 'Client')}</h3>
            <div role="list">
              {(recentTenants.length ? recentTenants : [tenant]).map((item) => (
                <button key={item} type="button" role="listitem" className="ctx-option" aria-current={item === tenant} disabled={busy} onClick={() => void choose(item)}>
                  <Building2 aria-hidden="true" />
                  <span className="grow">{item}</span>
                  {item === tenant && <Check aria-hidden="true" />}
                </button>
              ))}
            </div>
            <form
              className="row"
              style={{ marginTop: 10 }}
              onSubmit={(event) => {
                event.preventDefault();
                void choose(value);
              }}
            >
              <Input
                className="grow"
                aria-label={t('Identifiant du client', 'Client identifier')}
                placeholder={t('Identifiant du client', 'Client identifier')}
                value={value}
                onChange={(event) => setValue(event.target.value)}
              />
              <Button type="submit" variant="outline" disabled={busy || !value.trim()}>
                {t('Ouvrir', 'Open')}
              </Button>
            </form>
            {error && (
              <Callout tone="danger" className="ctx-error">
                {error}
              </Callout>
            )}
            <p className="form-help">
              {t('Seuls les clients où vous avez un accès actif peuvent être ouverts.', 'Only clients where you have active access can be opened.')}{' '}
              <Link className="link-action" href="/access">
                {t('Permissions sur ce client', 'Permissions on this client')}
              </Link>
            </p>
          </section>
        </Popover.Content>
      </Popover.Portal>
    </Popover.Root>
  );
}
