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
import { Button, Callout, Input, Menu, MenuContent, MenuItem, MenuSeparator, MenuTrigger, Tooltip, preferenceKeys, usePreferences } from '@/src/ui';
import { displayName, initials, useConsole } from '@/src/console/context';
import { perm, type PermissionCode } from '@/src/console/permissions';
import { docUrl } from '@/src/console/docs';
import { ConsoleAccessDeniedError, listMembershipSeats } from '@/src/iam/client';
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
      fr: 'Accueil',
      en: 'Home',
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
  const { user, signOut, tenant } = useConsole();
  const [navOpen, setNavOpen] = React.useState(false);
  const [collapsed, toggleCollapsed] = useCollapsed();
  const developers = docUrl('home', en);
  const name = displayName(user);
  const email = user?.email?.trim() || '';
  const accountLabel = name || email || t('Compte connecté', 'Signed-in account');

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
        <ServicePicker />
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
                {initials(accountLabel)}
              </span>
              <ChevronDown className="mast-caret" aria-hidden="true" />
            </button>
          </MenuTrigger>
          <MenuContent className="acct-panel">
            <div className="acct-head">
              <span className="avatar acct-avatar" aria-hidden="true">
                {initials(accountLabel)}
              </span>
              <div className="acct-copy">
                <strong>{accountLabel}</strong>
                {email && email !== accountLabel && <span className="muted">{email}</span>}
                {user?.productCode && (
                  <span className="muted">{[user.productCode, tenant].filter(Boolean).join(' · ')}</span>
                )}
              </div>
            </div>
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
            <MenuItem danger icon={LogOut} onSelect={() => void signOut()}>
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
  const { t } = usePreferences();
  const { token, productCode, tenant, user, switchSeat, switchProduct, failure } = useConsole();
  const [open, setOpen] = React.useState(false);
  const [value, setValue] = React.useState('');
  const [busy, setBusy] = React.useState(false);
  const [error, setError] = React.useState('');
  const membershipId = user?.membershipId?.trim() ?? '';
  const seats = useResource(
    () => listMembershipSeats(token, tenant, membershipId),
    [token, tenant, membershipId],
    open && membershipId.length > 0,
  );
  const activeSeats = (seats.data?.seats ?? []).filter((seat) => seat.state === 'ACTIVE');
  const accessible = Array.from(new Set(activeSeats.map((seat) => seat.productId)));
  const choices = accessible.length > 0 ? accessible : [productCode];
  const seatChoices = activeSeats.length > 0
    ? activeSeats
    : [{ productId: productCode, tenantId: tenant }];

  async function openSeat(product: string, nextTenant: string) {
    setError('');
    setBusy(true);
    try {
      await switchSeat(product, nextTenant);
      setValue('');
      setOpen(false);
    } catch (cause) {
      if (cause instanceof ConsoleAccessDeniedError) setError(t('Aucun accès console pour ce client.', 'No console access for this client.'));
      else setError(failure(cause));
    } finally {
      setBusy(false);
    }
  }

  async function choose(next: string) {
    const matches = activeSeats.filter((seat) => seat.tenantId === next);
    const here = matches.find((seat) => seat.productId === productCode);
    const seat = here ?? (matches.length === 1 ? matches[0] : undefined);
    if (!seat) {
      setError(
        matches.length > 1
          ? t('Plusieurs produits ont ce client. Choisissez le siège.', 'Several products have this client. Choose the seat.')
          : t('Aucun siège actif pour ce client.', 'No active seat for this client.'),
      );
      return;
    }
    await openSeat(seat.productId, seat.tenantId);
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
        <Popover.Content className="menu ctx-panel" align="start" sideOffset={8} collisionPadding={12}>
          <header className="ctx-panel-head">
            <p className="svc-kicker">{t('CONSOLE', 'CONSOLE')}</p>
            <h3>{t('Produit et client', 'Product and client')}</h3>
            <p className="svc-subtitle">
              {t(
                'Chaque ligne est un siège actif. L’ouvrir change le produit et le client ensemble.',
                'Each row is an active seat. Opening it changes the product and the client together.',
              )}
            </p>
          </header>
          <section>
            <h4>{t('Produit', 'Product')}</h4>
            <div className="ctx-clients" role="list">
              {choices.map((code) => (
                <button
                  key={code}
                  type="button"
                  role="listitem"
                  className={`ctx-card${code === productCode ? ' is-current' : ''}`}
                  disabled={busy || code === productCode}
                  onClick={() => {
                    setError('');
                    setBusy(true);
                    void switchProduct(code)
                      .then(() => setOpen(false))
                      .catch((cause: unknown) => {
                        if (cause instanceof ConsoleAccessDeniedError) {
                          setError(t('Aucun accès sur ce produit.', 'No access on this product.'));
                        } else setError(failure(cause));
                      })
                      .finally(() => setBusy(false));
                  }}
                >
                  <span className="ctx-card-icon">
                    <Boxes aria-hidden="true" />
                  </span>
                  <span className="ctx-card-copy">
                    <span className="ctx-card-title">
                      {code}
                      {code === productCode && <span className="svc-now">{t('Session', 'Session')}</span>}
                    </span>
                    <span className="ctx-card-desc">
                      {code === productCode
                        ? t('Produit ouvert', 'Open product')
                        : t('Ouvrir avec cette session', 'Open with this session')}
                    </span>
                  </span>
                  {code === productCode && <Check aria-hidden="true" />}
                </button>
              ))}
            </div>
            {seats.loading && accessible.length === 0 && (
              <p className="ctx-status" role="status">{t('Chargement des produits…', 'Loading products…')}</p>
            )}
            {(seats.error || seats.forbidden) && (
              <Callout tone="danger" actions={<Button onClick={seats.reload}>{t('Réessayer', 'Retry')}</Button>}>
                {t('Sièges indisponibles.', 'Seats unavailable.')}
              </Callout>
            )}
          </section>
          <section>
            <h4>{t('Client', 'Client')}</h4>
            <div className="ctx-clients" role="list">
              {seatChoices.map((seat) => {
                const current = seat.productId === productCode && seat.tenantId === tenant;
                return (
                  <button
                    key={`${seat.productId}:${seat.tenantId}`}
                    type="button"
                    role="listitem"
                    className={`ctx-card${current ? ' is-current' : ''}`}
                    disabled={busy || current}
                    onClick={() => void openSeat(seat.productId, seat.tenantId)}
                  >
                    <span className="ctx-card-icon">
                      <Building2 aria-hidden="true" />
                    </span>
                    <span className="ctx-card-copy">
                      <span className="ctx-card-title">{seat.tenantId}</span>
                      <span className="ctx-card-desc">
                        {current ? t(`Client ouvert · ${seat.productId}`, `Open client · ${seat.productId}`) : seat.productId}
                      </span>
                    </span>
                    {current && <Check aria-hidden="true" />}
                  </button>
                );
              })}
            </div>
            <form
              className="ctx-open"
              onSubmit={(event) => {
                event.preventDefault();
                const next = value.trim();
                if (!next) {
                  setError(t('Indiquez l’identifiant du client.', 'Enter the client identifier.'));
                  return;
                }
                void choose(next);
              }}
            >
              <Input
                className="grow"
                aria-label={t('Identifiant du client', 'Client identifier')}
                placeholder={t('Identifiant du client', 'Client identifier')}
                value={value}
                onChange={(event) => setValue(event.target.value)}
              />
              <Button type="submit" variant="outline" disabled={busy}>
                {t('Ouvrir', 'Open')}
              </Button>
            </form>
            {error && (
              <Callout tone="danger" className="ctx-error">
                {error}
              </Callout>
            )}
            <p className="form-help">
              {t('Uniquement les clients où votre accès est actif.', 'Only clients where your access is active.')}{' '}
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
