'use client';

import { localePrefix } from '@/lib/i18n';
import { SERVICES, activeServiceId, normalizePathname, stripLocale, type ServiceId } from '@/lib/services';
import {
  ArrowRight,
  Languages,
  Check,
  ChevronDown,
  Workflow,
  LibraryBig,
  Menu,
  Moon,
  Search,
  Blocks,
  Fingerprint,
  Sun,
  FlaskConical,
  X,
} from 'lucide-react';
import Link from 'next/link';
import { usePathname } from 'next/navigation';
import { useTheme } from 'next-themes';
import { useEffect, useRef, useState } from 'react';

const NAV_LINKS = [
  { label: 'Guides', href: '/docs', match: (p: string) => p === '/docs' || p === '/docs/localhost' || p === '/docs/register-a-product' || p === '/docs/terraform' || p === '/docs/add-a-module' || p === '/docs/catalog' || p === '/docs/job' },
  { label: 'API Reference', href: '/docs/iam', match: (p: string) => p === '/docs/iam' },
  { label: 'Playground', href: '/docs/playground/sign-in', match: (p: string) => p.startsWith('/docs/playground') },
  { label: 'SDK', href: '/docs/iam/backend/spring', match: (p: string) => p.startsWith('/docs/iam/backend') },
  { label: 'Changelog', href: '/docs/changelog', match: (p: string) => p === '/docs/changelog' },
] as const;

function serviceIcon(id: ServiceId) {
  switch (id) {
    case 'iam':
      return Fingerprint;
    case 'job':
      return Workflow;
    case 'catalog':
      return LibraryBig;
    case 'playground':
      return FlaskConical;
    case 'platform':
      return Blocks;
  }
}

function swapLocaleHref(lang: string, pathname: string): string {
  const clean = stripLocale(pathname);
  if (lang === 'fr') return clean;
  return clean === '/' ? '/fr' : `/fr${clean}`;
}

export function DevelopersHeader({ lang }: { lang: string }) {
  const rawPathname = usePathname();
  const pathname = normalizePathname(rawPathname);
  const cleanPath = stripLocale(pathname);
  const currentService = activeServiceId(pathname);
  const { resolvedTheme, setTheme } = useTheme();
  const [mounted, setMounted] = useState(false);
  const [servicesOpen, setServicesOpen] = useState(false);
  const [mobileNavOpen, setMobileNavOpen] = useState(false);
  const [serviceQuery, setServiceQuery] = useState('');
  const launcherRef = useRef<HTMLDivElement>(null);
  const searchInputRef = useRef<HTMLInputElement>(null);

  const prefix = localePrefix(lang);
  const isFr = lang === 'fr';
  const dark = mounted && resolvedTheme === 'dark';

  useEffect(() => {
    setMounted(true);
  }, []);

  useEffect(() => {
    setServicesOpen(false);
    setMobileNavOpen(false);
    setServiceQuery('');
  }, [pathname]);

  useEffect(() => {
    if (!servicesOpen) return;
    const id = window.setTimeout(() => searchInputRef.current?.focus(), 20);
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setServicesOpen(false);
    };
    const onPointerDown = (event: MouseEvent) => {
      if (launcherRef.current && !launcherRef.current.contains(event.target as Node)) {
        setServicesOpen(false);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    document.addEventListener('mousedown', onPointerDown);
    return () => {
      window.clearTimeout(id);
      window.removeEventListener('keydown', onKeyDown);
      document.removeEventListener('mousedown', onPointerDown);
    };
  }, [servicesOpen]);

  const query = serviceQuery.trim().toLowerCase();
  const filteredServices = SERVICES.filter((service) => {
    if (!query) return true;
    const haystack = [
      service.nameEn,
      service.nameFr,
      service.summaryEn,
      service.summaryFr,
      ...service.shortcuts.flatMap((s) => [s.en, s.fr]),
    ]
      .join(' ')
      .toLowerCase();
    return haystack.includes(query);
  });

  return (
    <header className="devhead" ref={launcherRef}>
      <div className="devhead-inner">
        <div className="devhead-left">
          <Link href={prefix || '/'} className="devhead-brand" aria-label={isFr ? 'Accueil Tisseria Developers' : 'Tisseria Developers Home'}>
            <img src="/logo.svg" alt="Tisseria" className="devhead-logo" />
            <span className="devhead-sep" aria-hidden="true" />
            <span className="devhead-product">Developers</span>
          </Link>

          <div className="devhead-services">
            <button
              type="button"
              className={`aws-launcher ${servicesOpen ? 'is-open' : ''}`}
              aria-label={isFr ? 'Services Tisseria' : 'Tisseria services'}
              aria-haspopup="dialog"
              aria-expanded={servicesOpen}
              title={isFr ? 'Services (IAM, Job, Catalogue…)' : 'Services (IAM, Job, Catalog…)'}
              onClick={() => {
                setMobileNavOpen(false);
                setServicesOpen((open) => !open);
              }}
            >
              <span className="aws-grid" aria-hidden="true">
                {Array.from({ length: 9 }, (_, i) => (
                  <span key={i} />
                ))}
              </span>
              <span className="launcher-current">{SERVICES.find(s=>s.id===currentService)?.[isFr?"nameFr":"nameEn"] ?? (isFr?"Services":"Services")}</span><ChevronDown size={12}/>
            </button>
      {servicesOpen ? (
        <div
          className="services-popover"
          role="dialog"
          aria-label={isFr ? 'Sélecteur de services' : 'Services switcher'}
        >
          <div className="services-popover-head">
            <div>
              <div className="services-kicker">{isFr ? 'SERVICES PLATEFORME' : 'PLATFORM SERVICES'}</div>
              <div className="services-subtitle">
                {isFr
                  ? 'Accès direct aux services exposés sur la passerelle Tisseria.'
                  : 'Jump directly to any service published on the Tisseria gateway.'}
              </div>
            </div>
            <button
              type="button"
              className="services-close"
              aria-label={isFr ? 'Fermer' : 'Close'}
              onClick={() => setServicesOpen(false)}
            >
              <X size={16} />
            </button>
          </div>

          <div className="services-search">
            <Search size={15} aria-hidden="true" />
            <input
              ref={searchInputRef}
              type="text"
              value={serviceQuery}
              onChange={(event) => setServiceQuery(event.target.value)}
              placeholder={isFr ? 'Filtrer un service (IAM, Job, Catalogue, Playground…)' : 'Filter services (IAM, Job, Catalog, Playground…)'}
              aria-label={isFr ? 'Filtrer les services' : 'Filter services'}
            />
            {serviceQuery ? (
              <button
                type="button"
                className="services-clear"
                aria-label={isFr ? 'Effacer' : 'Clear'}
                onClick={() => setServiceQuery('')}
              >
                <X size={14} />
              </button>
            ) : null}
          </div>

          {filteredServices.length === 0 ? (
            <div className="services-empty">
              {isFr ? 'Aucun service ne correspond à cette recherche.' : 'No services match your filter.'}
            </div>
          ) : (
            <div className="services-grid">
              {filteredServices.map((service) => {
                const Icon = serviceIcon(service.id);
                const isCurrent = currentService === service.id;
                return (
                  <div key={service.id} className={`service-card ${isCurrent ? 'is-current' : ''}`}>
                    <Link
                      href={`${prefix}${service.href}`}
                      className="service-card-main"
                      onClick={() => setServicesOpen(false)}
                    >
                      <span className="service-card-icon">
                        <Icon size={18} />
                      </span>
                      <span className="service-card-copy">
                        <span className="service-card-title">
                          <strong>{isFr ? service.nameFr : service.nameEn}</strong>
                          {isCurrent ? (
                            <span className="service-active-badge"><Check size={14} aria-label={isFr ? 'Actif' : 'Active'}/></span>
                          ) : null}
                        </span>
                        <span className="service-card-desc">
                          {isFr ? service.summaryFr : service.summaryEn}
                        </span>
                      </span>
                      <ArrowRight size={15} className="service-card-arrow" aria-hidden="true" />
                    </Link>

                    <div className="service-shortcuts">
                      {service.shortcuts.map((shortcut) => (
                        <Link
                          key={shortcut.href}
                          href={`${prefix}${shortcut.href}`}
                          className="service-shortcut"
                          onClick={() => setServicesOpen(false)}
                        >
                          {isFr ? shortcut.fr : shortcut.en}
                        </Link>
                      ))}
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      ) : null}

          </div>
        </div>

        <nav className="devhead-nav" aria-label={isFr ? 'Navigation principale' : 'Primary navigation'}>
          {NAV_LINKS.map((item) => {
            const url = `${prefix}${item.href}`;
            const active = item.match(cleanPath);
            return (
              <Link key={item.href} href={url} className={`devhead-link ${active ? 'active' : ''}`}>
                {item.label}
              </Link>
            );
          })}
        </nav>

        <div className="devhead-actions">
          <Link
            className="devhead-pill"
            href={swapLocaleHref(lang, pathname)}
            aria-label={isFr ? 'Switch to English' : 'Passer en français'}
            title={isFr ? 'Switch to English' : 'Passer en français'}
          >
            <Languages size={17}/> <span>{isFr ? 'FR' : 'EN'}</span>
          </Link>

          <button
            type="button"
            className="devhead-pill devhead-theme"
            aria-label={isFr ? 'Changer le thème' : 'Toggle theme'}
            title={dark ? 'Black & Olive' : 'Sand & Terracotta'}
            onClick={() => setTheme(dark ? 'light' : 'dark')}
          >
            {mounted ? dark ? <Moon size={16} /> : <Sun size={16} /> : <Sun size={16} />}
          </button>

          <button
            type="button"
            className="devhead-pill devhead-menu-btn"
            aria-label={isFr ? 'Ouvrir le menu' : 'Open navigation menu'}
            aria-expanded={mobileNavOpen}
            onClick={() => {
              setServicesOpen(false);
              setMobileNavOpen((open) => !open);
            }}
          >
            {mobileNavOpen ? <X size={16} /> : <Menu size={16} />}
          </button>
        </div>
      </div>

      {mobileNavOpen ? (
        <nav className="devhead-mobile" aria-label={isFr ? 'Menu mobile' : 'Mobile navigation'}>
          {NAV_LINKS.map((item) => {
            const url = `${prefix}${item.href}`;
            const active = item.match(cleanPath);
            return (
              <Link
                key={item.href}
                href={url}
                className={`devhead-mobile-link ${active ? 'active' : ''}`}
                onClick={() => setMobileNavOpen(false)}
              >
                {item.label}
              </Link>
            );
          })}
        </nav>
      ) : null}
    </header>
  );
}
