import type { Membership } from '@/src/iam/client';
import type { Tone } from '@/src/ui';

type T = (fr: string, en: string) => string;

export type MembershipState = Membership['state'];

export function stateLabel(state: MembershipState, t: T): { label: string; tone: Tone } {
  switch (state) {
    case 'ACTIVE':
      return { label: t('Active', 'Active'), tone: 'success' };
    case 'INVITED':
      return { label: t('Invité', 'Invited'), tone: 'info' };
    case 'ACTIVATION_PENDING':
      return { label: t('Activation en cours', 'Activation in progress'), tone: 'warning' };
    case 'SUSPENDED':
      return { label: t('Suspendue', 'Suspended'), tone: 'warning' };
    case 'REMOVED':
      return { label: t('Retirée', 'Removed'), tone: 'neutral' };
    default:
      return { label: state, tone: 'neutral' };
  }
}

export function originLabel(origin: Membership['origin'], t: T): string {
  return origin === 'ACCOUNT_OPENING' ? t('Ouverture du client', 'Client opening') : t('Attribution', 'Granted');
}

export function restrictionLabel(reason: string, t: T): string {
  switch (reason) {
    case 'SUBSCRIPTION_EXPIRED':
      return t('Abonnement expiré', 'Subscription expired');
    case 'TRIAL_EXPIRED':
      return t('Période d’essai terminée', 'Trial ended');
    case 'OPTION_EXPIRED':
      return t('Option expirée', 'Option expired');
    case 'PLAN_REQUIRED':
      return t('Offre supérieure requise', 'Higher plan required');
    case 'OPTION_REQUIRED':
      return t('Option requise', 'Option required');
    default:
      return reason;
  }
}

export function roleNames(codes: string[], names: Map<string, string>): string[] {
  return codes.map((code) => names.get(code) ?? code);
}

/** Preferred display for a membership row or header (never exposes raw Cognito sub in lists). */
export function membershipDisplayName(membership: Pick<Membership, 'username' | 'firstName' | 'lastName' | 'externalId'>): string {
  const username = membership.username?.trim();
  if (username) return username;
  const first = membership.firstName?.trim();
  const last = membership.lastName?.trim();
  const full = [first, last].filter(Boolean).join(' ');
  if (full) return full;
  return '';
}

export function membershipSortKey(membership: Pick<Membership, 'username' | 'firstName' | 'lastName' | 'externalId'>): string {
  return membershipDisplayName(membership).toLocaleLowerCase() || membership.externalId.toLowerCase();
}

export function membershipLegalName(membership: Pick<Membership, 'firstName' | 'lastName'>): string {
  return [membership.firstName, membership.lastName].filter(Boolean).join(' ').trim();
}

export function emailVerifiedLabel(verified: boolean | null | undefined, t: T): { label: string; tone: Tone } {
  if (verified === true) return { label: t('Vérifiée', 'Verified'), tone: 'success' };
  if (verified === false) return { label: t('Non vérifiée', 'Not verified'), tone: 'warning' };
  return { label: t('Inconnue', 'Unknown'), tone: 'neutral' };
}

export function formatDateTime(iso: string | null | undefined, locale: string): string {
  if (!iso) return '—';
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return '—';
  return date.toLocaleString(locale, { dateStyle: 'medium', timeStyle: 'short' });
}
