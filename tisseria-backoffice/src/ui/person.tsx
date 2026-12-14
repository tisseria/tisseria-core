"use client";
import * as React from 'react';
import Link from 'next/link';
import { cn } from './utils';

export function PersonCell({
  initials,
  name,
  hint,
  href,
  extra,
  size = 'md',
}: {
  initials: string;
  name: React.ReactNode;
  hint?: React.ReactNode;
  href?: string;
  extra?: React.ReactNode;
  size?: 'sm' | 'md';
}) {
  const title =
    href && typeof name === 'string' ? (
      <Link className="cell-link" href={href}>
        {name}
      </Link>
    ) : (
      <strong>{name}</strong>
    );
  return (
    <span className={cn('person', size === 'sm' && 'person-sm')}>
      <span className="person-avatar" aria-hidden="true">
        {initials}
      </span>
      <span className="person-copy">
        <span className="person-name">
          {title}
          {extra}
        </span>
        {hint ? <span className="muted">{hint}</span> : null}
      </span>
    </span>
  );
}
