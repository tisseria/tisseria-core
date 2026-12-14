'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';
import { useState } from 'react';
import * as Popover from '@radix-ui/react-popover';
import { Bell, ChevronDown, CreditCard, Grip, ShieldCheck, Workflow } from 'lucide-react';
import { docUrl } from '@/src/console/docs';
import { Button, HeroWave, SearchInput, usePreferences } from '@/src/ui';

type Service = {
  id: string;
  nameFr: string;
  nameEn: string;
  icon: typeof ShieldCheck;
  fr: string;
  en: string;
  href?: string;
  guide?: string;
  routes?: readonly string[];
  shortcuts?: readonly { href: string; fr: string; en: string }[];
};

export const services: readonly Service[] = [
  {
    id: 'identities',
    nameFr: 'Identités',
    nameEn: 'Identities',
    icon: ShieldCheck,
    href: '/iam',
    guide: 'iam',
    routes: ['/iam', '/identities', '/members', '/roles', '/access', '/product-access', '/catalog', '/product', '/security', '/settings'],
    shortcuts: [
      { href: '/iam', fr: 'Accueil', en: 'Home' },
      { href: '/identities', fr: 'Utilisateurs', en: 'Users' },
      { href: '/roles', fr: 'Rôles', en: 'Roles' },
      { href: '/access', fr: 'Mon accès', en: 'My access' },
    ],
    fr: 'Personnes, rôles, permissions et accès inter-produits.',
    en: 'People, roles, permissions and cross-product access.',
  },
  {
    id: 'notification',
    nameFr: 'Notification',
    nameEn: 'Notification',
    icon: Bell,
    fr: 'Alertes et messages de la plateforme.',
    en: 'Platform alerts and messages.',
  },
  {
    id: 'payment',
    nameFr: 'Paiement',
    nameEn: 'Payment',
    icon: CreditCard,
    fr: 'Facturation et encaissements.',
    en: 'Billing and collections.',
  },
  {
    id: 'job',
    nameFr: 'Traitements',
    nameEn: 'Jobs',
    icon: Workflow,
    fr: 'Exécution de traitements en arrière-plan.',
    en: 'Background processing.',
  },
];

export function activeService(pathname: string) {
  return services.find(service => service.routes?.some(route => pathname === route || pathname.startsWith(`${route}/`)));
}

export function ServicePicker() {
  const pathname = usePathname() || '/';
  const current = activeService(pathname);
  const { t } = usePreferences();
  const [open, setOpen] = useState(false);
  const [query, setQuery] = useState('');
  const q = query.trim().toLowerCase();
  const filtered = services.filter(service => {
    if (!q) return true;
    return [t(service.nameFr, service.nameEn), service.fr, service.en].some(value => value.toLowerCase().includes(q));
  });
  const triggerLabel = current ? t(current.nameFr, current.nameEn) : t('Espaces', 'Workspaces');

  return (
    <Popover.Root
      open={open}
      onOpenChange={(next) => {
        setOpen(next);
        setQuery('');
      }}
    >
      <Popover.Trigger asChild>
        <button className="mast-btn" type="button" aria-label={t('Choisir un espace de la console', 'Choose a console workspace')}>
          <Grip aria-hidden="true" />
          <span className="mast-label">{triggerLabel}</span>
          <ChevronDown className="mast-caret" aria-hidden="true" />
        </button>
      </Popover.Trigger>
      <Popover.Portal>
        <Popover.Content className="menu svc-panel" align="start" sideOffset={8} collisionPadding={12} aria-label={t('Espaces de la console', 'Console workspaces')}>
          <header className="svc-panel-head">
            <p className="svc-kicker">{t('CONSOLE TISSERIA', 'TISSERIA CONSOLE')}</p>
            <h3>{t('Espaces de la console', 'Console workspaces')}</h3>
            <p className="svc-subtitle">{t('Ouvrez un espace pour administrer la plateforme.', 'Open a workspace to administer the platform.')}</p>
          </header>
          <SearchInput className="svc-search" label={t('Filtrer les espaces', 'Filter workspaces')} value={query} onChange={event => setQuery(event.target.value)} />
          <div className="svc-grid">
            {filtered.map((service) => {
              const name = t(service.nameFr, service.nameEn);
              const isCurrent = current?.id === service.id;
              if (service.href) {
                return (
                  <article key={service.id} className={`svc-card${isCurrent ? ' is-current' : ''}`}>
                    <Link className="svc-card-main" href={service.href} onClick={() => setOpen(false)} aria-current={isCurrent ? 'page' : undefined}>
                      <span className="svc-card-icon">
                        <service.icon aria-hidden="true" />
                      </span>
                      <span className="svc-card-copy">
                        <span className="svc-card-title">
                          {name}
                          {isCurrent && <span className="svc-now">{t('Ouvert', 'Open')}</span>}
                        </span>
                        <span className="svc-card-desc">{t(service.fr, service.en)}</span>
                      </span>
                    </Link>
                    {service.shortcuts && (
                      <div className="svc-shortcuts">
                        {service.shortcuts.map(shortcut => (
                          <Link key={shortcut.href} className="svc-shortcut" href={shortcut.href} onClick={() => setOpen(false)}>
                            {t(shortcut.fr, shortcut.en)}
                          </Link>
                        ))}
                      </div>
                    )}
                  </article>
                );
              }
              return (
                <div key={service.id} className="svc-card is-off">
                  <div className="svc-card-main">
                    <span className="svc-card-icon">
                      <service.icon aria-hidden="true" />
                    </span>
                    <span className="svc-card-copy">
                      <span className="svc-card-title">
                        {name}
                        <span className="svc-soon">{t('Prochainement', 'Coming soon')}</span>
                      </span>
                      <span className="svc-card-desc">{t(service.fr, service.en)}</span>
                    </span>
                  </div>
                </div>
              );
            })}
          </div>
          {!filtered.length && <p className="svc-empty" role="status">{t('Aucun espace trouvé.', 'No workspace found.')}</p>}
        </Popover.Content>
      </Popover.Portal>
    </Popover.Root>
  );
}

export function PlatformHome({ username }: { username: string }) {
  const { t, en } = usePreferences();
  const guide = docUrl('iam', en);
  return (
    <section className="home-split">
      <div className="home-hero">
        <HeroWave className="home-hero-wave" />
        <img src="/logo-light.svg" alt="Tisseria" />
        <div className="home-hero-copy">
          <h1>{username ? t(`Bienvenue, ${username}`, `Welcome, ${username}`) : t('Bienvenue', 'Welcome')}</h1>
          <p className="home-lead">
            {t(
              'Console d’administration de la plateforme Tisseria. Ouvrez un espace pour en gérer les opérations et, lorsque nécessaire, le contexte produit.',
              'Administration console for the Tisseria platform. Open a workspace to manage its operations and, where needed, its product context.',
            )}
          </p>
        </div>
      </div>
      <div className="home-board">
        <h2 id="platform-services">{t('Espaces de la console', 'Console workspaces')}</h2>
        <div className="home-services" aria-labelledby="platform-services">
          {services.map((service) => {
            const name = t(service.nameFr, service.nameEn);
            return (
              <article key={service.id} className={service.href ? 'home-service' : 'home-service is-off'}>
                <span className="home-service-icon">
                  <service.icon aria-hidden="true" />
                </span>
                <div className="grow">
                  <h3>{name}</h3>
                  <p className="muted">{t(service.fr, service.en)}</p>
                </div>
                {service.href ? (
                  <div className="home-service-actions">
                    {guide && (
                      <a href={guide} target="_blank" rel="noreferrer">
                        {t('Documentation', 'Documentation')}
                      </a>
                    )}
                    <Button asChild>
                      <Link href={service.href} aria-label={t(`Ouvrir ${name}`, `Open ${name}`)}>
                        {t('Ouvrir l’espace', 'Open workspace')}
                      </Link>
                    </Button>
                  </div>
                ) : (
                  <span className="home-off">{t('Prochainement', 'Coming soon')}</span>
                )}
              </article>
            );
          })}
        </div>
      </div>
    </section>
  );
}
