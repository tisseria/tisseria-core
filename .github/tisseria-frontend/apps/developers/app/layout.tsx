import './globals.css';
import {GeistSans} from 'geist/font/sans';
import {GeistMono} from 'geist/font/mono';
import {Provider} from '@tisseria/ui';
import type {ReactNode} from 'react';
export const metadata={title:'Tisseria Developers'};
export default function Layout({children}:{children:ReactNode}){return <html lang="fr" suppressHydrationWarning className={GeistSans.variable+' '+GeistMono.variable}><body><Provider>{children}</Provider></body></html>}
