import { defineI18n } from 'fumadocs-core/i18n';

export const i18n = defineI18n({
  languages: ['en', 'fr'],
  defaultLanguage: 'en',
  hideLocale: 'default-locale',
  parser: 'dir',
  fallbackLanguage: 'en',
});

export const locales = [
  { locale: 'en', name: 'English' },
  { locale: 'fr', name: 'Français' },
] as const;

export function localePrefix(lang: string) {
  return lang === 'fr' ? '/fr' : '';
}

export const ui = {
  en: {
    search: 'Search',
    searchNoResult: 'No results found',
    toc: 'On this page',
    tocNoHeadings: 'No headings',
    lastUpdate: 'Last updated on',
    chooseLanguage: 'Choose a language',
    nextPage: 'Next page',
    previousPage: 'Previous page',
    chooseTheme: 'Theme',
    editOnGithub: 'Edit on GitHub',
  },
  fr: {
    search: 'Rechercher',
    searchNoResult: 'Aucun résultat',
    toc: 'Sur cette page',
    tocNoHeadings: 'Aucun titre',
    lastUpdate: 'Mis à jour le',
    chooseLanguage: 'Choisir la langue',
    nextPage: 'Page suivante',
    previousPage: 'Page précédente',
    chooseTheme: 'Thème',
    editOnGithub: 'Modifier sur GitHub',
  },
} as const;
