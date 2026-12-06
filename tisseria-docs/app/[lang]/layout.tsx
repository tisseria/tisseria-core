import { DevelopersHeader } from '@/components/developers-header';
import { SetLang } from '@/components/set-lang';
import { i18n, locales, ui } from '@/lib/i18n';
import { RootProvider } from 'fumadocs-ui/provider';
import type { Metadata } from 'next';
import type { ReactNode } from 'react';

export function generateStaticParams() {
  return i18n.languages.map((lang) => ({ lang }));
}

export async function generateMetadata(props: {
  params: Promise<{ lang: string }>;
}): Promise<Metadata> {
  const { lang } = await props.params;
  if (lang !== 'fr') return {};
  return {
    title: {
      default: 'Développeurs Tisseria',
      template: '%s · Tisseria',
    },
    description:
      'Appelez Tisseria par la passerelle. Connexion humaine, jetons machine et API produit.',
  };
}

export default async function LangLayout({
  children,
  params,
}: {
  children: ReactNode;
  params: Promise<{ lang: string }>;
}) {
  const { lang } = await params;
  const copy = lang === 'fr' ? ui.fr : ui.en;

  return (
    <RootProvider
      i18n={{
        locale: lang,
        locales: [...locales],
        translations: copy,
      }}
      theme={{
        attribute: 'class',
        defaultTheme: 'light',
        enableSystem: false,
        storageKey: 'tisseria-theme',
      }}
    >
      <SetLang lang={lang} />
      <DevelopersHeader lang={lang} />
      {children}
    </RootProvider>
  );
}
