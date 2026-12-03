import type { RedocRawOptions } from 'redoc';

const sans = 'var(--font-sans), Figtree, ui-sans-serif, sans-serif';
const display = 'var(--font-display), Fraunces, ui-serif, serif';
const mono = 'ui-monospace, "IBM Plex Mono", monospace';

export function redocOptions(dark: boolean, embedded = false): RedocRawOptions {
  const paper = dark ? '#161311' : '#f7f3ec';
  const ink = dark ? '#f3ece3' : '#1c1612';
  const muted = dark ? '#b7aa9e' : '#6d6258';
  const line = dark ? '#3a322c' : '#e4d9cc';
  const copper = dark ? '#e7a08a' : '#8f3d32';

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
        primary: { main: copper },
        text: { primary: ink, secondary: muted },
        border: { dark: line, light: line },
        http: {
          get: dark ? '#8fbfa8' : '#1f6b4a',
          post: copper,
          put: dark ? '#e2c48a' : '#8a5a12',
          delete: dark ? '#e7a0a0' : '#9b2c2c',
          options: muted,
          patch: copper,
          basic: muted,
          link: copper,
          head: muted,
        },
      },
      typography: {
        fontSize: '15px',
        fontFamily: sans,
        lineHeight: '1.6',
        smoothing: 'antialiased',
        headings: {
          fontFamily: display,
          fontWeight: '520',
          lineHeight: '1.25',
        },
        code: {
          fontFamily: mono,
          fontSize: '13px',
          backgroundColor: dark ? '#241e1a' : '#efe7dc',
          color: ink,
        },
        links: { color: copper, visited: copper, hover: ink },
      },
      sidebar: {
        backgroundColor: paper,
        textColor: ink,
        width: embedded ? '0px' : '240px',
      },
      rightPanel: {
        backgroundColor: dark ? paper : '#231c18',
        textColor: dark ? ink : '#f6efe8',
        width: embedded ? '48%' : '38%',
      },
      codeBlock: {
        backgroundColor: dark ? '#100e0c' : '#1a1512',
      },
      fab: { backgroundColor: copper, color: '#fffaf6' },
    },
  };
}
