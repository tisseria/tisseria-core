import { localePrefix } from '@/lib/i18n';
import type { BaseLayoutProps } from 'fumadocs-ui/layouts/shared';

function Brand() {
  return (
    <span className="brand">
      <span className="brand-mark" aria-hidden="true" />
      Tisseria
    </span>
  );
}

export function baseOptions(lang: string): BaseLayoutProps {
  return {
    nav: {
      title: <Brand />,
      url: localePrefix(lang) || '/',
    },
    links: [
      {
        text: 'Docs',
        url: `${localePrefix(lang)}/docs`,
      },
    ],
  };
}
