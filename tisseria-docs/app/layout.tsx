import './global.css';
import type { Metadata } from 'next';
import { Figtree, Fraunces } from 'next/font/google';
import type { ReactNode } from 'react';

const sans = Figtree({
  subsets: ['latin'],
  variable: '--font-sans',
});

const display = Fraunces({
  subsets: ['latin'],
  variable: '--font-display',
});

export const metadata: Metadata = {
  title: {
    default: 'Tisseria Developers',
    template: '%s · Tisseria',
  },
  description: 'Call Tisseria through the gateway. Human login, machine tokens, and product APIs.',
  robots: { index: false, follow: false },
};

export default function Layout({ children }: { children: ReactNode }) {
  return (
    <html lang="en" className={`${sans.variable} ${display.variable}`} suppressHydrationWarning>
      <body className="flex min-h-screen flex-col">{children}</body>
    </html>
  );
}
