"use client";
import * as React from 'react';
import { cn } from './utils';

export type Tone = 'neutral' | 'success' | 'warning' | 'danger' | 'info';

export function Badge({
  tone = 'neutral',
  dot = false,
  outline = false,
  className,
  children,
}: {
  tone?: Tone;
  dot?: boolean;
  outline?: boolean;
  className?: string;
  children: React.ReactNode;
}) {
  return <span className={cn('badge', `tone-${tone}`, dot && 'dot', outline && 'badge-outline', className)}>{children}</span>;
}

export function Count({ children, label }: { children: React.ReactNode; label?: string }) {
  return (
    <span className="count" aria-label={label}>
      {children}
    </span>
  );
}
