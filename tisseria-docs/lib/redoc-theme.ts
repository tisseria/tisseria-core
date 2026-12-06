import type { RedocRawOptions } from 'redoc';

const sans = 'var(--font-geist-sans), ui-sans-serif, system-ui, sans-serif';
const mono = 'var(--font-geist-mono), ui-monospace, monospace';

export function redocOptions(dark: boolean, embedded = false): RedocRawOptions {
  const paper = dark ? '#18181B' : '#F8F0E5';
  const ink = dark ? '#FAFAFA' : '#3A2A22';
  const muted = dark ? '#B4B4BD' : '#685548';
  const line = dark ? '#303036' : '#D8C6B2';
  const accent = dark ? '#A5AE79' : '#B5533C';

  return {
    nativeScrollbars: true,
    scrollYOffset: embedded ? 0 : 64,
    hideDownloadButton: true,
    disableSearch: true,
    pathInMiddlePanel: true,
    requiredPropsFirst: true,
    expandResponses: '200,204',
    jsonSampleExpandLevel: 3,
    hideHostname: false,
    hideSchemaTitles: true,
    theme: {
      colors: {
        primary: { main: accent },
        text: { primary: ink, secondary: muted },
        border: { dark: line, light: line },
        http: {
          get: dark ? '#A5AE79' : '#475331',
          post: accent,
          put: dark ? '#E9C891' : '#8A5A12',
          delete: dark ? '#E7A0A0' : '#A3370A',
          options: muted,
          patch: accent,
          basic: muted,
          link: accent,
          head: muted,
        },
      },
      typography: {
        fontSize: '14px',
        fontFamily: sans,
        lineHeight: '1.6',
        smoothing: 'antialiased',
        headings: {
          fontFamily: sans,
          fontWeight: '700',
          lineHeight: '1.25',
        },
        code: {
          fontFamily: mono,
          fontSize: '13px',
          backgroundColor: dark ? '#232326' : '#E2CEB7',
          color: ink,
        },
        links: { color: accent, visited: accent, hover: ink },
      },
      sidebar: {
        backgroundColor: paper,
        textColor: ink,
        width: embedded ? '0px' : '240px',
      },
      rightPanel: {
        backgroundColor: dark ? '#111113' : '#25201C',
        textColor: dark ? '#FAFAFA' : '#F8F0E5',
        width: embedded ? '48%' : '38%',
      },
      codeBlock: {
        backgroundColor: dark ? '#09090B' : '#1D1815',
      },
      fab: { backgroundColor: accent, color: dark ? '#14160D' : '#FFFFFF' },
    },
  };
}
