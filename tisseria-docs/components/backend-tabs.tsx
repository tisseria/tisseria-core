'use client';

import { localePrefix } from '@/lib/i18n';
import { useI18n } from 'fumadocs-ui/contexts/i18n';
import Link from 'next/link';

const tabs = [
  { id: 'tokens', href: '/docs/iam/backend/tokens', en: 'Tokens', fr: 'Jetons' },
  { id: 'spring', href: '/docs/iam/backend/spring', en: 'Spring integration', fr: 'Intégration Spring' },
  { id: 'playground', href: '/docs/iam/backend/playground', en: 'Playground', fr: 'Playground' },
  { id: 'invalidation', href: '/docs/iam/backend/invalidation', en: 'Invalidation', fr: 'Invalidation' },
] as const;

export function BackendTabs({ current }: { current: (typeof tabs)[number]['id'] }) {
  const { locale } = useI18n();
  const fr = locale === 'fr';
  const prefix = localePrefix(locale ?? 'en');

  return (
    <nav className="backend-tabs" aria-label={fr ? 'Intégration backend' : 'Backend integration'}>
      {tabs.map((tab) => (
        <Link
          key={tab.id}
          href={`${prefix}${tab.href}`}
          aria-current={tab.id === current ? 'page' : undefined}
        >
          {fr ? tab.fr : tab.en}
        </Link>
      ))}
    </nav>
  );
}
