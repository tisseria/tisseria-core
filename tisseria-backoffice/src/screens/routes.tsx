'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';
import { Compass } from 'lucide-react';
import { consoleHomeForPath } from '@/src/console/iam-journey';
import { Button, EmptyState, usePreferences } from '@/src/ui';
import { HomeScreen } from './home';
import { IdentitiesScreen, IdentityDetailScreen, NewIdentityScreen } from './identities';
import { RoleEditorScreen, RolesScreen } from './roles';
import { AccessScreen } from './access';
import { ProductAccessScreen } from './product-access';
import { CatalogScreen } from './catalog';
import { SecurityScreen, SettingsScreen } from './account';

export function ConsoleRoutes({ pathname }: { pathname: string }) {
  const parts = pathname.replace(/\/+$/, '').split('/').filter(Boolean).map(decodeURIComponent);
  const [root, id, tab] = parts;

  switch (root) {
    case undefined:
      return <HomeScreen />;
    case 'identities':
    case 'members':
      if (!id) return <IdentitiesScreen />;
      if (id === 'new') return <NewIdentityScreen />;
      return <IdentityDetailScreen membershipId={id} tab={tab === 'roles' ? 'roles' : 'overview'} />;
    case 'roles':
      if (!id) return <RolesScreen />;
      return <RoleEditorScreen roleCode={id === 'new' ? null : id} />;
    case 'access':
      return <AccessScreen />;
    case 'product-access':
      return id ? <NotFound /> : <ProductAccessScreen />;
    case 'catalog':
    case 'product':
      return <CatalogScreen />;
    case 'security':
      return <SecurityScreen />;
    case 'settings':
      return <SettingsScreen />;
    default:
      return <NotFound />;
  }
}

function NotFound() {
  const { t } = usePreferences();
  const pathname = usePathname() || '/';
  const home = consoleHomeForPath(pathname);
  return (
    <div className="panel">
      <EmptyState
        icon={Compass}
        title={t('Page introuvable', 'Page not found')}
        actions={
          <Button asChild variant="outline">
            <Link href={home}>{home === '/iam' ? t('Retour à l’accueil IAM', 'Back to IAM home') : t('Retour à l’accueil', 'Back to home')}</Link>
          </Button>
        }
      >
        {t('Cette adresse ne correspond à aucun écran de la console.', 'This address does not match any console screen.')}
      </EmptyState>
    </div>
  );
}
