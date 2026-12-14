import { localePrefix } from '@/lib/i18n';
import { SERVICES, type ServiceId } from '@/lib/services';
import {
  ArrowRight,
  BookOpen,
  Clock,
  CodeXml,
  Layers,
  Package,
  ServerCog,
  ShieldCheck,
  Terminal,
} from 'lucide-react';
import Link from 'next/link';

const copy = {
  en: {
    kicker: 'ENGINEERING & INNOVATION',
    title: 'Build. Integrate. Connect.',
    lead: 'Tools, OpenAPI contracts, and gateway documentation to bring your products to life with Tisseria.',
    start: 'Get started',
    apiCta: 'API Reference',
    pillars: ['REST & OpenAPI', 'Gateway Internal JWT', 'Simulated Playgrounds', 'OAuth 2.0 / OIDC'],
    resourcesTitle: 'Explore our resources',
    resourcesLead: 'Everything you need to build and integrate with Tisseria.',
    servicesTitle: 'Gateway services',
    servicesLead: 'Each card opens a capability published on the Tisseria gateway.',
    bannerTitle: 'Ready to integrate Tisseria?',
    bannerLead: 'Configure your local hosts, ports, and gateway endpoints in minutes.',
    quick: 'Quickstart',
    guides: 'Concepts, local setup, and gateway integration',
    api: 'REST endpoints rendered from OpenAPI contracts',
    playground: 'Simulated requests without calling live IAM',
    sdk: 'Backend Spring & Kotlin integration guides',
  },
  fr: {
    kicker: 'ENGINEERING & INNOVATION',
    title: 'Construisez. Intégrez. Connectez.',
    lead: 'Les outils, contrats OpenAPI et guides passerelle pour donner vie à vos produits avec Tisseria.',
    start: 'Commencer',
    apiCta: 'API Reference',
    pillars: ['REST & OpenAPI', 'JWT interne passerelle', 'Playgrounds simulés', 'OAuth 2.0 / OIDC'],
    resourcesTitle: 'Explorez nos ressources',
    resourcesLead: 'Tout ce dont vous avez besoin pour développer et intégrer Tisseria.',
    servicesTitle: 'Services de la passerelle',
    servicesLead: 'Chaque carte ouvre un service exposé sur la passerelle Tisseria.',
    bannerTitle: 'Prêt à intégrer Tisseria ?',
    bannerLead: 'Configurez vos hôtes locaux, ports et routes passerelle en quelques minutes.',
    quick: 'Démarrage rapide',
    guides: 'Concepts, configuration locale et intégration',
    api: 'Endpoints REST générés depuis les contrats OpenAPI',
    playground: 'Parcours simulés sans appeler IAM ni Cognito',
    sdk: 'Guides d’intégration backend Spring et Kotlin',
  },
} as const;

function serviceIcon(id: ServiceId) {
  switch (id) {
    case 'iam':
      return ShieldCheck;
    case 'job':
      return Clock;
    case 'catalog':
      return Layers;
    case 'playground':
      return Terminal;
    case 'platform':
      return ServerCog;
    case 'products':
      return Package;
  }
}

export function DevelopersHome({ lang }: { lang: string }) {
  const isFr = lang === 'fr';
  const page = isFr ? copy.fr : copy.en;
  const prefix = localePrefix(lang);

  const resources = [
    { href: `${prefix}/docs`, name: 'Guides', text: page.guides, icon: BookOpen },
    { href: `${prefix}/docs/iam`, name: 'API Reference', text: page.api, icon: CodeXml },
    { href: `${prefix}/docs/playground/sign-in`, name: 'Playground', text: page.playground, icon: Terminal },
    { href: `${prefix}/docs/products/spring`, name: 'SDK', text: page.sdk, icon: Package },
  ];

  return (
    <div className="dev-home">
      <section className="hero">
        <img className="heroart" src="/weave.jpg" alt="" />
        <div className="hero-inner">
          <div className="herotext">
            <div className="hero-kicker">{page.kicker}</div>
            <h1>{page.title}</h1>
            <p className="hero-lead">{page.lead}</p>
            <div className="hero-actions">
              <Link className="btn primary" href={`${prefix}/docs`}>
                {page.start}
                <ArrowRight size={16} />
              </Link>
              <Link className="btn hero-outline" href={`${prefix}/docs/iam`}>
                {page.apiCta}
              </Link>
            </div>
            <div className="hero-pillars" aria-label="Platform capabilities">
              {page.pillars.map((pillar) => (
                <span key={pillar} className="hero-pillar">
                  {pillar}
                </span>
              ))}
            </div>
          </div>

          <div className="hero-code-card">
            <div className="hero-code-bar">
              <span className="hero-dots" aria-hidden="true">
                <span />
                <span />
                <span />
              </span>
              <span className="hero-filename">integration.ts</span>
            </div>
            <pre className="hero-code">{`const response = await fetch(
  'http://api.tisseria.com:8888/access/context/me/local',
  {
    headers: {
      Authorization: \`Bearer \${accessToken}\`,
      Accept: 'application/json',
    },
  }
);`}</pre>
          </div>
        </div>
      </section>

      <section className="home-section">
        <div className="home-section-head">
          <h2>{page.resourcesTitle}</h2>
          <p className="muted">{page.resourcesLead}</p>
        </div>
        <div className="resources">
          {resources.map((resource) => {
            const Icon = resource.icon;
            return (
              <Link className="resource-card" key={resource.href} href={resource.href}>
                <div className="resource-card-top">
                  <span className="tile">
                    <Icon size={20} />
                  </span>
                  <ArrowRight size={16} className="resource-arrow" aria-hidden="true" />
                </div>
                <h3>{resource.name}</h3>
                <p className="muted">{resource.text}</p>
              </Link>
            );
          })}
        </div>
      </section>

      <section className="home-section">
        <div className="home-section-head">
          <h2>{page.servicesTitle}</h2>
          <p className="muted">{page.servicesLead}</p>
        </div>
        <div className="home-svc-grid">
          {SERVICES.filter((s) => s.id !== 'playground').map((service) => {
            const Icon = serviceIcon(service.id);
            return (
              <Link className="home-svc-card" key={service.id} href={`${prefix}${service.href}`}>
                <div className="home-svc-head">
                  <span className="tile">
                    <Icon size={18} />
                  </span>
                  <h3>{isFr ? service.nameFr : service.nameEn}</h3>
                  <ArrowRight size={15} className="resource-arrow" aria-hidden="true" />
                </div>
                <p className="muted">{isFr ? service.summaryFr : service.summaryEn}</p>
              </Link>
            );
          })}
        </div>
      </section>

      <section className="home-section">
        <div className="banner">
          <div className="banner-copy">
            <h2>{page.bannerTitle}</h2>
            <p>{page.bannerLead}</p>
          </div>
          <Link className="btn primary" href={`${prefix}/docs/localhost`}>
            {page.quick}
            <ArrowRight size={16} />
          </Link>
        </div>
      </section>
    </div>
  );
}
