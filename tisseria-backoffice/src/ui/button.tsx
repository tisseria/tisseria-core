"use client";
import * as React from 'react';
import { Slot } from '@radix-ui/react-slot';
import { cva, type VariantProps } from 'class-variance-authority';
import { cn } from './utils';

const variants = cva('btn', {
  variants: {
    variant: { default: 'primary', outline: '', ghost: 'ghost', danger: 'danger', dangerSolid: 'danger-solid' },
    size: { md: '', sm: 'sm', icon: 'icon', iconSm: 'icon sm' },
  },
  defaultVariants: { variant: 'default', size: 'md' },
});

export function Button({
  className,
  variant,
  size,
  asChild = false,
  type = 'button',
  ...props
}: React.ComponentProps<'button'> & VariantProps<typeof variants> & { asChild?: boolean }) {
  const C = asChild ? Slot : 'button';
  return <C className={cn(variants({ variant, size }), className)} type={asChild ? undefined : type} {...props} />;
}
