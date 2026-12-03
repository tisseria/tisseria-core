'use client';

import { redocOptions } from '@/lib/redoc-theme';
import { useI18n } from 'fumadocs-ui/contexts/i18n';
import dynamic from 'next/dynamic';
import { useEffect, useRef, useState } from 'react';

const RedocStandalone = dynamic(() => import('redoc').then((mod) => mod.RedocStandalone), {
  ssr: false,
});

type ApiReferenceProps = {
  spec: string;
  operationId?: string;
  embedded?: boolean;
};

export function ApiReference({ spec, operationId, embedded = false }: ApiReferenceProps) {
  const { locale } = useI18n();
  const frame = useRef<HTMLDivElement>(null);
  const [dark, setDark] = useState<boolean | null>(null);

  useEffect(() => {
    const root = document.documentElement;
    const sync = () => setDark(root.classList.contains('dark'));
    sync();
    const observer = new MutationObserver(sync);
    observer.observe(root, { attributes: true, attributeFilter: ['class'] });
    return () => observer.disconnect();
  }, []);

  useEffect(() => {
    const root = frame.current;
    if (!embedded || !operationId || !root) return;
    const selector = `[id="operation/${operationId}"], [id$="/operation/${operationId}"]`;
    const reveal = () => {
      const target = root.querySelector<HTMLElement>(selector);
      const scroller = root.querySelector<HTMLElement>('.redoc-wrap');
      if (!target || !scroller) return false;
      const delta = target.getBoundingClientRect().top - scroller.getBoundingClientRect().top;
      scroller.scrollTop += delta - 8;
      return true;
    };
    if (reveal()) return;
    const observer = new MutationObserver(() => {
      if (reveal()) observer.disconnect();
    });
    observer.observe(root, { childList: true, subtree: true });
    return () => observer.disconnect();
  }, [embedded, operationId, dark]);

  if (dark === null) {
    return (
      <p className="redoc-pending">{locale === 'fr' ? 'Chargement de la référence…' : 'Loading the reference…'}</p>
    );
  }

  return (
    <div ref={frame} className="redoc-frame not-prose" data-embedded={embedded ? '' : undefined}>
      <RedocStandalone key={`${spec}-${dark ? 'dark' : 'light'}`} specUrl={spec} options={redocOptions(dark, embedded)} />
    </div>
  );
}
