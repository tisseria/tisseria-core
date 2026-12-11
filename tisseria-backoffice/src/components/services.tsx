'use client';

import Link from 'next/link';
import { useState } from 'react';
import * as Popover from '@radix-ui/react-popover';
import { Bell, ChevronDown, CreditCard, Grip, ShieldCheck, Workflow } from 'lucide-react';
import { docUrl } from '@/src/console/docs';
import { SearchInput, usePreferences } from '@/src/ui';

export const services = [
  {
    name: 'IAM',
    icon: ShieldCheck,
    href: '/iam',
    guide: 'iam',
    routes: ['/iam', '/identities', '/members', '/roles', '/access', '/product-access', '/catalog', '/product', '/security', '/settings'],
    fr: 'Identités, rôles, permissions effectives et accès inter-produits.',
    en: 'Identities, roles, effective permissions and cross-product access.',
  },
  { name: 'Notification', icon: Bell, fr: 'Notifications de la plateforme.', en: 'Platform notifications.' },
  { name: 'Payment', icon: CreditCard, fr: 'Paiements de la plateforme.', en: 'Platform payments.' },
  { name: 'Job', icon: Workflow, fr: 'Exécution de traitements en arrière-plan.', en: 'Background processing.' },
] as const;

export function activeService(pathname: string) {
  return services.find(service => 'routes' in service && service.routes.some(route => pathname === route || pathname.startsWith(`${route}/`)));
}

export function ServicePicker({ active }: { active?: string }) {
  const { t } = usePreferences();
  const [open, setOpen] = useState(false);
  const [query, setQuery] = useState('');
  const filtered = services.filter(service => service.name.toLowerCase().includes(query.trim().toLowerCase()));
  return <Popover.Root open={open} onOpenChange={next => { setOpen(next); setQuery(''); }}>
    <Popover.Trigger asChild>
      <button className="mast-btn" aria-label={t('Sélecteur de services', 'Service switcher')}>
        <Grip aria-hidden />{active || <span className="mast-label">Services</span>}<ChevronDown className="mast-caret" aria-hidden />
      </button>
    </Popover.Trigger>
    <Popover.Portal><Popover.Content className="menu ctx-panel" align="start" sideOffset={6} collisionPadding={12} aria-label={t('Services de la plateforme', 'Platform services')}>
      <h3>{t('Services de la plateforme', 'Platform services')}</h3>
      <SearchInput label={t('Filtrer les services', 'Filter services')} value={query} onChange={event => setQuery(event.target.value)} />
      {filtered.map(service => 'href' in service
        ? <Link className="ctx-option" key={service.name} href={service.href} onClick={() => setOpen(false)} aria-current={active === service.name ? 'true' : undefined}><service.icon aria-hidden />{service.name}{active === service.name ? ' ✓' : ''}</Link>
        : <div className="ctx-option" key={service.name}><service.icon aria-hidden /><span className="grow">{service.name}</span><small>{t('Non disponible', 'Unavailable')}</small></div>)}
      {!filtered.length && <p role="status">{t('Aucun service trouvé.', 'No services found.')}</p>}
    </Popover.Content></Popover.Portal>
  </Popover.Root>;
}

export function PlatformHome({ username }: { username: string }) {
  const { t, en } = usePreferences();
  const guide = docUrl('iam', en);
  return <>
    <section className="platform-intro">
      <img src="/logo-light.svg" alt="Tisseria" />
      <div><h1>Tisseria Backoffice</h1><p>{username ? t(`Bienvenue, ${username} !`, `Welcome, ${username}!`) : t('Bienvenue dans votre console.', 'Welcome to your console.')}</p><p>{t('Console d’administration de la plateforme Tisseria. Ouvrez un espace de service pour en gérer les opérations et, lorsque nécessaire, le contexte produit.', 'Administration console for the Tisseria platform. Open a service workspace to manage its operations and, where needed, its product context.')}</p></div>
    </section>
    <section aria-labelledby="platform-services" className="panel platform-services">
      <h2 id="platform-services">{t('Espaces de service', 'Service workspaces')}</h2>
      {services.map(service => <article key={service.name}>
        <service.icon aria-hidden />
        <div className="grow"><h3>{service.name}</h3><p className="muted">{t(service.fr, service.en)}</p></div>
        {'href' in service ? <div className="row">
          {guide && <a href={guide}>Documentation</a>}
          <Link className="btn primary" href={service.href} aria-label={t(`Ouvrir ${service.name}`, `Open ${service.name}`)}>{t('Ouvrir l’espace', 'Open workspace')}</Link>
        </div> : <span className="muted">{t('Non disponible', 'Unavailable')}</span>}
      </article>)}
    </section>
  </>;
}
