"use client";
import * as React from 'react';
import { cn } from './utils';

export function Card({ className, ...props }: React.ComponentProps<'div'>) {
  return <div className={cn('panel', className)} {...props} />;
}

export function Section({
  title,
  description,
  actions,
  footer,
  flush = false,
  className,
  children,
  ...props
}: Omit<React.ComponentProps<'section'>, 'title'> & {
  title?: React.ReactNode;
  description?: React.ReactNode;
  actions?: React.ReactNode;
  footer?: React.ReactNode;
  flush?: boolean;
}) {
  const id = React.useId();
  return (
    <section className={cn('panel', flush && 'flush', className)} aria-labelledby={title ? id : undefined} {...props}>
      {(title || actions) && (
        <div className="section-head" style={flush ? { padding: '16px 18px 0' } : undefined}>
          <div className="grow">
            {title && <h2 id={id}>{title}</h2>}
            {description && <p className="muted">{description}</p>}
          </div>
          {actions}
        </div>
      )}
      {children}
      {footer && <div className="section-foot">{footer}</div>}
    </section>
  );
}

export function Facts({ children }: { children: React.ReactNode }) {
  return <dl className="facts">{children}</dl>;
}

export function Fact({ label, children }: { label: React.ReactNode; children: React.ReactNode }) {
  return (
    <div className="fact">
      <dt>{label}</dt>
      <dd>{children}</dd>
    </div>
  );
}

export function Metrics({ children, className }: { children: React.ReactNode; className?: string }) {
  return <dl className={cn('metrics', className)}>{children}</dl>;
}

export function Metric({
  label,
  hint,
  text = false,
  children,
}: {
  label: React.ReactNode;
  hint?: React.ReactNode;
  text?: boolean;
  children: React.ReactNode;
}) {
  return (
    <div className="metric">
      <dt>{label}</dt>
      <dd className={text ? 'metric-text' : undefined}>{children}</dd>
      {hint ? <span className="metric-hint">{hint}</span> : null}
    </div>
  );
}
