"use client";
import * as React from 'react';
import { Search } from 'lucide-react';
import { cn } from './utils';

export function Input({ className, ...props }: React.ComponentProps<'input'>) {
  return <input className={cn('field', className)} {...props} />;
}

export function Textarea({ className, ...props }: React.ComponentProps<'textarea'>) {
  return <textarea className={cn('field', className)} {...props} />;
}

export type SelectProps = React.ComponentProps<'select'> & {
  /** `auto`: intrinsic width (default). `block`: fills the parent form-field. */
  layout?: 'auto' | 'block';
};

export function Select({ className, layout = 'auto', ...props }: SelectProps) {
  return (
    <select
      className={cn('field', 'select-field', layout === 'block' && 'select-field--block', className)}
      {...props}
    />
  );
}

export function FormField({
  label,
  htmlFor,
  help,
  error,
  optional,
  hint,
  children,
}: {
  label: React.ReactNode;
  htmlFor: string;
  help?: React.ReactNode;
  error?: React.ReactNode;
  optional?: string;
  hint?: React.ReactNode;
  children: React.ReactNode;
}) {
  return (
    <div className="form-field">
      <label className="form-label" htmlFor={htmlFor}>
        {label}
        {optional && <span className="optional">({optional})</span>}
        {hint}
      </label>
      {children}
      {help && (
        <p className="form-help" id={`${htmlFor}-help`}>
          {help}
        </p>
      )}
      {error && (
        <p className="form-error" role="alert" style={{ marginTop: 0 }}>
          {error}
        </p>
      )}
    </div>
  );
}

export function FormActions({ className, ...props }: React.ComponentProps<'div'>) {
  return <div className={cn('form-actions', className)} {...props} />;
}

export function SearchInput({ label, className, ...props }: React.ComponentProps<'input'> & { label: string }) {
  return (
    <div className={cn('search', className)}>
      <Search aria-hidden="true" />
      <input type="search" className="field" aria-label={label} placeholder={label} {...props} />
    </div>
  );
}
