"use client";
import * as React from 'react';

type Preferences = { dark: boolean; en: boolean; toggleTheme: () => void; toggleLanguage: () => void };
const Context = React.createContext<Preferences>({ dark: false, en: false, toggleTheme: () => {}, toggleLanguage: () => {} });

export const preferenceKeys = { theme: 'tisseria-theme', lang: 'tisseria-lang', sidebar: 'tisseria-sidebar' } as const;

// Runs before first paint so the theme, language and sidebar width never flash or shift.
export const preferenceBootScript = `(function(){try{var d=document.documentElement;var s=localStorage;if(s.getItem('${preferenceKeys.theme}')==='dark')d.classList.add('dark');d.lang=s.getItem('${preferenceKeys.lang}')==='en'?'en':'fr';if(s.getItem('${preferenceKeys.sidebar}')==='collapsed')d.setAttribute('data-sidebar','collapsed');if(sessionStorage.getItem('access_token'))d.setAttribute('data-session','');}catch(e){}})();`;

export function Provider({ children }: { children: React.ReactNode }) {
  // The boot shell renders no translated text, so reading the DOM during hydration cannot mismatch.
  const [state, setState] = React.useState<{ dark: boolean; en: boolean } | null>(() =>
    typeof document === 'undefined'
      ? null
      : { dark: document.documentElement.classList.contains('dark'), en: document.documentElement.lang === 'en' },
  );

  const value = React.useMemo<Preferences>(
    () => ({
      dark: state?.dark ?? false,
      en: state?.en ?? false,
      toggleTheme: () =>
        setState((current) => {
          const dark = !(current?.dark ?? false);
          document.documentElement.classList.toggle('dark', dark);
          localStorage.setItem(preferenceKeys.theme, dark ? 'dark' : 'light');
          return { dark, en: current?.en ?? false };
        }),
      toggleLanguage: () =>
        setState((current) => {
          const en = !(current?.en ?? false);
          document.documentElement.lang = en ? 'en' : 'fr';
          localStorage.setItem(preferenceKeys.lang, en ? 'en' : 'fr');
          return { dark: current?.dark ?? false, en };
        }),
    }),
    [state],
  );

  return <Context.Provider value={value}>{children}</Context.Provider>;
}

export function usePreferences() {
  const context = React.useContext(Context);
  const t = React.useCallback((fr: string, en: string) => (context.en ? en : fr), [context.en]);
  return React.useMemo(() => ({ ...context, t }), [context, t]);
}
