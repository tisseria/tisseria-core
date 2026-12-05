import { baseOptions } from '@/app/layout.config';
import { localePrefix } from '@/lib/i18n';
import { HomeLayout } from 'fumadocs-ui/layouts/home';
import Link from 'next/link';

const copy = {
  en: {
    kicker: 'Tisseria',
    title: 'Services',
    span: 'Each card is an entry into the gateway.',
    servicesLabel: 'Services',
    services: [
      {
        href: '/docs/iam',
        name: 'IAM',
        text: 'Public sign-in and access, then how a backend trusts the gateway token.',
      },
      {
        href: '/docs/job',
        name: 'Job',
        text: 'A scheduler per configuration line. It sends an outbox payload to the topic written on that line.',
      },
      {
        href: '/docs/catalog',
        name: 'Catalog',
        text: 'The ACL published for the product selected by the host.',
      },
      {
        href: '/docs/localhost',
        name: 'LocalHost Config',
        text: 'Hosts, ports, and local variables. Each developer sets them on their machine.',
      },
    ],
  },
  fr: {
    kicker: 'Tisseria',
    title: 'Services',
    span: 'Chaque carte est une entrée vers la passerelle.',
    servicesLabel: 'Services',
    services: [
      {
        href: '/docs/iam',
        name: 'IAM',
        text: 'Connexion et accès publics, puis la façon dont un backend fait confiance au jeton de la passerelle.',
      },
      {
        href: '/docs/job',
        name: 'Job',
        text: 'Un scheduler par ligne de configuration. Il envoie le payload d’une outbox sur le topic écrit dans cette ligne.',
      },
      {
        href: '/docs/catalog',
        name: 'Catalogue',
        text: "L'ACL publiée pour le produit choisi par l'hôte.",
      },
      {
        href: '/docs/localhost',
        name: 'LocalHost Config',
        text: 'Hôtes, ports et variables locales. Chaque développeur les règle sur sa machine.',
      },
    ],
  },
} as const;

export default async function HomePage(props: { params: Promise<{ lang: string }> }) {
  const { lang } = await props.params;
  const page = lang === 'fr' ? copy.fr : copy.en;
  const prefix = localePrefix(lang);

  return (
    <HomeLayout {...baseOptions(lang)} i18n>
      <main className="home">
        <p className="home-kicker">{page.kicker}</p>
        <h1>
          {page.title}
          <span>{page.span}</span>
        </h1>
        <section className="home-services" aria-label={page.servicesLabel}>
          {page.services.map((service) => (
            <Link key={service.href} href={`${prefix}${service.href}`} className="home-path">
              <h2 className="home-path-title">{service.name}</h2>
              <p>{service.text}</p>
            </Link>
          ))}
        </section>
      </main>
    </HomeLayout>
  );
}
