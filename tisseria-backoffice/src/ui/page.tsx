"use client";
import * as React from 'react';
import Link from 'next/link';
import { BookOpen, ExternalLink, Home } from 'lucide-react';
import { HeroWave } from './weave';
import { Button } from './button';
import { Menu, MenuContent, MenuItem, MenuLabel, MenuTrigger } from './overlay';
import { usePreferences } from './preferences';

export type Crumb = { label: string; href?: string };
export type Guide = { label: string; href: string };

export function PageHeader({
  crumbs,
  title,
  lead,
  actions,
  guides,
  badges,
}: {
  crumbs: Crumb[];
  title: React.ReactNode;
  lead?: React.ReactNode;
  actions?: React.ReactNode;
  guides?: Guide[];
  badges?: React.ReactNode;
}) {
  const { t } = usePreferences();
  return (
    <header className="page-header">
      <HeroWave className="page-header-wave" />
      {(crumbs.length > 0 || (guides && guides.length > 0)) && (
      <div className="page-header-top">
        {crumbs.length === 0 ? <span /> : (
        <nav className="breadcrumb" aria-label={t('Fil d’Ariane', 'Breadcrumb')}>
          <ol>
            <li>
              <Link href="/" className="home" aria-label={t('Accueil', 'Home')}>
                <Home aria-hidden="true" />
              </Link>
            </li>
            {crumbs.map((crumb, index) => (
              <li key={`${crumb.label}-${index}`}>
                {crumb.href && index < crumbs.length - 1 ? (
                  <Link href={crumb.href}>{crumb.label}</Link>
                ) : (
                  <span aria-current={index === crumbs.length - 1 ? 'page' : undefined}>{crumb.label}</span>
                )}
              </li>
            ))}
          </ol>
        </nav>
        )}
        {guides && guides.length > 0 && <GuidesMenu guides={guides} />}
      </div>
      )}
      <div className="page-header-body">
        <div className="grow">
          <h1>
            {title}
            {badges}
          </h1>
          {lead && <p className="lead">{lead}</p>}
        </div>
        {actions && <div className="page-header-actions">{actions}</div>}
      </div>
    </header>
  );
}

export function GuidesMenu({ guides }: { guides: Guide[] }) {
  const { t } = usePreferences();
  return (
    <Menu>
      <MenuTrigger asChild>
        <Button variant="ghost" size="sm">
          <BookOpen />
          {t('Guides', 'Guides')}
        </Button>
      </MenuTrigger>
      <MenuContent>
        <MenuLabel>{t('Documentation Tisseria', 'Tisseria documentation')}</MenuLabel>
        {guides.map((guide) => (
          <MenuItem key={guide.href} asChild icon={ExternalLink}>
            <a href={guide.href} target="_blank" rel="noreferrer">
              {guide.label}
            </a>
          </MenuItem>
        ))}
      </MenuContent>
    </Menu>
  );
}

export function Tabs({ items, label }: { items: { label: string; href: string; current: boolean; count?: number }[]; label: string }) {
  return (
    <nav className="tabs" aria-label={label}>
      {items.map((item) => (
        <Link key={item.href} href={item.href} className="tab" aria-current={item.current ? 'page' : undefined}>
          {item.label}
          {item.count !== undefined && <span className="count">{item.count}</span>}
        </Link>
      ))}
    </nav>
  );
}

export function Segmented<T extends string>({
  value,
  onChange,
  options,
  label,
}: {
  value: T;
  onChange: (value: T) => void;
  options: { value: T; label: string; count?: number }[];
  label: string;
}) {
  return (
    <div className="segmented" role="group" aria-label={label}>
      {options.map((option) => (
        <button key={option.value} type="button" aria-pressed={value === option.value} onClick={() => onChange(option.value)}>
          {option.label}
          {option.count !== undefined && <span className="count">{option.count}</span>}
        </button>
      ))}
    </div>
  );
}
