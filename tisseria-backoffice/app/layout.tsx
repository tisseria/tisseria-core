import './globals.css';
import { GeistSans } from 'geist/font/sans';
import { GeistMono } from 'geist/font/mono';
import { Provider, preferenceBootScript } from '@/src/ui/preferences';
import { ConsoleApp } from '@/src/components/console-app';
import type { ReactNode } from 'react';

export const metadata = { title: 'Tisseria Console' };

export default function Layout({ children }: { children: ReactNode }) {
  return (
    <html lang="fr" suppressHydrationWarning className={`${GeistSans.variable} ${GeistMono.variable}`}>
      <head>
        <script dangerouslySetInnerHTML={{ __html: preferenceBootScript }} />
      </head>
      <body>
        <Provider>
          <ConsoleApp />
          {children}
        </Provider>
      </body>
    </html>
  );
}
