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

export function phoneVerifiedLabel(verified: boolean | null | undefined, t: T): string {
  if (verified === true) return t('Confirmé', 'Confirmed');
  if (verified === false) return t('Non confirmé', 'Unconfirmed');
  return t('Non renseigné', 'Not recorded');
}

export function originLabel(origin: Membership['origin'], t: T): string {
  if (origin === 'ACCOUNT_OPENING') return t('Ouverture du client', 'Client opening');
  if (origin === 'PLATFORM_GRANT') return t('Accès plateforme', 'Platform access');
  return t('Attribution', 'Granted');
}

export function stateHelpItems(t: T): { label: string; meaning: string }[] {
  return [
    {
      label: t('Invité', 'Invited'),
      meaning: t(
        'Le siège a été créé. La personne n’a pas encore terminé sa première connexion.',
        'The seat was created. The person has not finished their first sign-in yet.',
      ),
    },
    {
      label: t('Activation en cours', 'Activation in progress'),
      meaning: t(
        'Une connexion a commencé ; mot de passe, e-mail ou MFA restent à confirmer.',
        'A sign-in has started; password, email or MFA still need to be confirmed.',
      ),
    },
    {
      label: t('Active', 'Active'),
      meaning: t(
        'La personne peut utiliser le produit sur ce client.',
        'The person can use the product on this client.',
      ),
    },
    {
      label: t('Suspendue', 'Suspended'),
      meaning: t(
        'L’accès est bloqué. Les rôles sont conservés pour une réactivation.',
        'Access is blocked. Roles are kept for reactivation.',
      ),
    },
    {
      label: t('Retirée', 'Removed'),
      meaning: t(
        'Le siège n’existe plus sur ce client.',
        'The seat no longer exists on this client.',
      ),
    },
  ];
}

export function originHelpItems(t: T): { label: string; meaning: string }[] {
  return [
    {
      label: t('Ouverture du client', 'Client opening'),
      meaning: t(
        'Cette personne a créé le client sur ce produit.',
        'This person created the client on this product.',
      ),
    },
    {
      label: t('Attribution', 'Granted'),
      meaning: t(
        'Un administrateur a ajouté ce siège sur le produit.',
        'An administrator added this seat on the product.',
      ),
    },
    {
      label: t('Accès plateforme', 'Platform access'),
      meaning: t(
        'Siège posé par la console Tisseria, hors de l’annuaire du produit.',
        'Seat created by the Tisseria console, outside the product directory.',
      ),
    },
  ];
}

const EMAIL = /^[a-z0-9._%+-]+@[a-z0-9.-]+\.[a-z]{2,}$/;

export function isValidEmail(value: string): boolean {
  return EMAIL.test(value.trim().toLowerCase());
}

/** Show a format error as soon as the field has text, and a required error after submit. */
export function revealError(attempted: boolean, value: string, message: string): string | undefined {
  if (!message) return undefined;
  if (attempted || value.trim().length > 0) return message;
  return undefined;
}

export function emailFieldError(value: string, t: T, required = true): string {
  const trimmed = value.trim();
  const invalid = t(
    'Indiquez une adresse email complète, par exemple andre@exemple.com.',
    'Enter a full email address, for example andre@exemple.com.',
  );
  if (!trimmed) return required ? invalid : '';
  return isValidEmail(trimmed) ? '' : invalid;
}

export function phoneFieldError(value: string, t: T): string {
  if (!value.trim()) return '';
  return normalizePhone(value)
    ? ''
    : t(
        'Indiquez un numéro valide, par exemple +1 514 555-1212 ou 514 555-1212.',
        'Enter a valid number, for example +1 514 555-1212 or 514 555-1212.',
      );
}

export function passwordFieldError(value: string, t: T): string {
  if (!value) return t('Indiquez un mot de passe.', 'Enter a password.');
  const strong = value.length >= 8 && /[a-z]/.test(value) && /[A-Z]/.test(value) && /\d/.test(value) && /[^A-Za-z0-9]/.test(value);
  return strong
    ? ''
    : t(
        '8 caractères minimum, avec une majuscule, une minuscule, un chiffre et un symbole.',
        'At least 8 characters, with an uppercase letter, a lowercase letter, a number and a symbol.',
      );
}

export function confirmPasswordError(password: string, confirm: string, t: T): string {
  if (!confirm) return t('Confirmez le mot de passe.', 'Confirm the password.');
  return password === confirm ? '' : t('Les mots de passe diffèrent.', 'Passwords do not match.');
}

export function verificationCodeError(value: string, t: T): string {
  return /^\d{6,8}$/.test(value.trim())
    ? ''
    : t('Indiquez le code numérique reçu, de 6 à 8 chiffres.', 'Enter the numeric code you received, 6 to 8 digits.');
}

export function roleCodeError(value: string, t: T): string {
  const code = value.trim();
  if (!code || /\s/.test(value)) {
    return t('Indiquez un code sans espace, par exemple MANAGER.', 'Enter a code without spaces, for example MANAGER.');
  }
  return '';
}

/**
 * Empty stays empty. Canada/US: 10 digits, 1 + 10 digits, or + and 10 digits (area code
 * written as a country code) become +1. Other values must already be E.164.
 */
export function normalizePhone(value: string): string | null {
  const raw = value.trim();
  if (!raw) return null;
  const compact = raw.replace(/[^\d+]/g, '');
  if ((compact.match(/\+/g) ?? []).length > 1 || (compact.includes('+') && !compact.startsWith('+'))) return null;
  const digits = compact.replace(/\D/g, '');
  let body: string | null = null;
  if (compact.startsWith('+') && digits.length === 10 && digits[0] >= '2' && digits[0] <= '9') body = `1${digits}`;
  else if (compact.startsWith('+')) body = digits;
  else if (digits.length === 10 && digits[0] >= '2' && digits[0] <= '9') body = `1${digits}`;
  else if (digits.length === 11 && digits[0] === '1' && digits[1] >= '2' && digits[1] <= '9') body = digits;
  if (!body || body.length < 8 || body.length > 15 || body[0] < '1' || body[0] > '9') return null;
  if (body[0] === '1' && (body.length !== 11 || body[1] < '2' || body[1] > '9')) return null;
  return `+${body}`;
}

/** Display and edit the same NANP shape: +1 514 555-1212. */
export function formatPhone(value: string | null | undefined): string {
  const stored = value?.trim() ?? '';
  if (!stored) return '';
  const canonical = normalizePhone(stored);
  if (!canonical) return stored;
  const nanp = canonical.match(/^\+1(\d{3})(\d{3})(\d{4})$/);
  if (nanp) return `+1 ${nanp[1]} ${nanp[2]}-${nanp[3]}`;
  return canonical;
}

/** Keep a complete number formatted while typing; leave incomplete input as typed. */
export function phoneInputValue(value: string): string {
  return normalizePhone(value) ? formatPhone(value) : value;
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
export function membershipDisplayName(membership: Pick<Membership, 'username' | 'firstName' | 'lastName'>): string {
  const username = membership.username?.trim();
  if (username) return username;
  const first = membership.firstName?.trim();
  const last = membership.lastName?.trim();
  const full = [first, last].filter(Boolean).join(' ');
  if (full) return full;
  return '';
}

export function membershipInitials(membership: Pick<Membership, 'username' | 'firstName' | 'lastName'>): string {
  const first = membership.firstName?.trim();
  const last = membership.lastName?.trim();
  if (first && last) return `${first[0]}${last[0]}`.toUpperCase();
  const label = membershipDisplayName(membership) || '?';
  const words = label.split(/[\s@._-]+/).filter(Boolean);
  if (words.length >= 2) return `${words[0][0]}${words[1][0]}`.toUpperCase();
  return label.slice(0, 2).toUpperCase();
}

/** Product, client or tenant codes as a short display label (tisseria → Tisseria). */
export function formatLabel(value: string): string {
  return value
    .split(/[-_]+/)
    .filter(Boolean)
    .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
    .join(' ');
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

export function formatCompactDateTime(iso: string | null | undefined, locale: string): string {
  if (!iso) return '—';
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return '—';
  return date.toLocaleString(locale, { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' });
}
