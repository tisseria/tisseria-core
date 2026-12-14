"use client";
import * as React from 'react';
import { AlertTriangle, Check, CheckCircle2, Copy, Info, OctagonAlert } from 'lucide-react';
import { Button } from './button';
import { cn } from './utils';
import { usePreferences } from './preferences';

type CalloutTone = 'info' | 'warning' | 'danger' | 'success';
const calloutIcons = { info: Info, warning: AlertTriangle, danger: OctagonAlert, success: CheckCircle2 };

export function Callout({
  tone = 'info',
  title,
  children,
  actions,
  className,
}: {
  tone?: CalloutTone;
  title?: React.ReactNode;
  children?: React.ReactNode;
  actions?: React.ReactNode;
  className?: string;
}) {
  const Icon = calloutIcons[tone];
  return (
    <div className={cn('callout', `tone-${tone}`, className)} role={tone === 'danger' ? 'alert' : 'status'}>
      <Icon aria-hidden="true" />
      <div className="grow">
        {title && <strong>{title}</strong>}
        {children}
        {actions && <div className="callout-actions">{actions}</div>}
      </div>
    </div>
  );
}

export function EmptyState({
  icon: Icon,
  title,
  children,
  actions,
}: {
  icon: React.ComponentType<{ 'aria-hidden'?: boolean | 'true' }>;
  title: React.ReactNode;
  children?: React.ReactNode;
  actions?: React.ReactNode;
}) {
  return (
    <div className="empty">
      <Icon aria-hidden="true" />
      <h3>{title}</h3>
      {children && <p>{children}</p>}
      {actions && <div className="row">{actions}</div>}
    </div>
  );
}

export function Skeleton({ width = '100%', height = 12 }: { width?: number | string; height?: number }) {
  return <span className="skeleton" style={{ width, height }} aria-hidden="true" />;
}

export function SkeletonBlock({ lines = 3 }: { lines?: number }) {
  const { t } = usePreferences();
  return (
    <div className="stack-md" role="status" aria-label={t('Chargement', 'Loading')}>
      {Array.from({ length: lines }, (_, index) => (
        <Skeleton key={index} width={`${90 - index * 15}%`} />
      ))}
    </div>
  );
}

type Toast = { id: number; tone: 'success' | 'danger' | 'info'; message: string; leaving: boolean };
const ToastContext = React.createContext<(tone: Toast['tone'], message: string) => void>(() => {});

const toastIcons = { success: CheckCircle2, danger: OctagonAlert, info: Info } as const;
const toastVisibleMs: Record<Toast['tone'], number> = { success: 3500, danger: 5000, info: 4000 };
const toastFadeMs = 360;

export function ToastProvider({ children }: { children: React.ReactNode }) {
  const [toasts, setToasts] = React.useState<Toast[]>([]);
  const push = React.useCallback((tone: Toast['tone'], message: string) => {
    const id = Date.now() + Math.random();
    setToasts((current) => [...current.slice(-2), { id, tone, message, leaving: false }]);
    window.setTimeout(() => {
      setToasts((current) => current.map((toast) => (toast.id === id ? { ...toast, leaving: true } : toast)));
      window.setTimeout(
        () => setToasts((current) => current.filter((toast) => toast.id !== id)),
        toastFadeMs,
      );
    }, toastVisibleMs[tone]);
  }, []);
  return (
    <ToastContext.Provider value={push}>
      {children}
      <div className="toast-region" aria-live="polite" aria-atomic="false">
        {toasts.map((toast) => {
          const Icon = toastIcons[toast.tone];
          return (
            <div
              key={toast.id}
              className={cn('toast', `tone-${toast.tone}`, toast.leaving && 'is-leaving')}
              role={toast.tone === 'danger' ? 'alert' : 'status'}
            >
              <Icon aria-hidden="true" />
              <span>{toast.message}</span>
            </div>
          );
        })}
      </div>
    </ToastContext.Provider>
  );
}

export function useToast() {
  return React.useContext(ToastContext);
}

export function shortenId(value: string, head = 6, tail = 4): string {
  if (value.length <= head + tail + 1) return value;
  return `${value.slice(0, head)}…${value.slice(-tail)}`;
}

export function IdCopy({ value, label }: { value: string; label: string }) {
  return (
    <span className="id-copy">
      <code title={value}>{shortenId(value)}</code>
      <CopyButton value={value} label={label} />
    </span>
  );
}

export function CopyButton({ value, label }: { value: string; label: string }) {
  const { t } = usePreferences();
  const [copied, setCopied] = React.useState(false);
  return (
    <Button
      variant="ghost"
      size="iconSm"
      aria-label={copied ? t('Copié', 'Copied') : label}
      title={copied ? t('Copié', 'Copied') : label}
      onClick={() => {
        void navigator.clipboard.writeText(value).then(() => {
          setCopied(true);
          window.setTimeout(() => setCopied(false), 1500);
        });
      }}
    >
      {copied ? <Check /> : <Copy />}
    </Button>
  );
}
