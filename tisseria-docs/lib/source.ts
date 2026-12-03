import { docs } from '@/.source';
import { i18n } from '@/lib/i18n';
import { loader } from 'fumadocs-core/source';

const published = docs.toFumadocsSource();
const readFiles = published.files as typeof published.files | (() => typeof published.files);
const files = typeof readFiles === 'function' ? readFiles() : readFiles;

export const source = loader({
  baseUrl: '/docs',
  i18n,
  source: { files },
});
