"use client";
import * as React from 'react';
import * as Dialog from '@radix-ui/react-dialog';
import * as Dropdown from '@radix-ui/react-dropdown-menu';
import * as Tip from '@radix-ui/react-tooltip';
import { Info, MoreVertical, X } from 'lucide-react';
import { Button } from './button';
import { cn } from './utils';
import { usePreferences } from './preferences';

export function Modal({
  open,
  onOpenChange,
  title,
  description,
  wide = false,
  children,
  footer,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  title: React.ReactNode;
  description?: React.ReactNode;
  wide?: boolean;
  children?: React.ReactNode;
  footer?: React.ReactNode;
}) {
  const { t } = usePreferences();
  return (
    <Dialog.Root open={open} onOpenChange={onOpenChange}>
      <Dialog.Portal>
        <Dialog.Overlay className="overlay" />
        <Dialog.Content className={cn('dialog', wide && 'wide')} aria-describedby={description ? undefined : undefined}>
          <Dialog.Title className="dialog-title">{title}</Dialog.Title>
          {description ? <Dialog.Description className="dialog-desc">{description}</Dialog.Description> : <Dialog.Description className="sr-only">{title}</Dialog.Description>}
          <Dialog.Close asChild>
            <Button variant="ghost" size="iconSm" className="dialog-close" aria-label={t('Fermer', 'Close')}>
              <X />
            </Button>
          </Dialog.Close>
          {children && <div className="dialog-body">{children}</div>}
          {footer && <div className="dialog-actions">{footer}</div>}
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
  );
}

export function ConfirmDialog({
  open,
  onOpenChange,
  title,
  description,
  confirmLabel,
  danger = false,
  busy = false,
  onConfirm,
  children,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  title: React.ReactNode;
  description: React.ReactNode;
  confirmLabel: string;
  danger?: boolean;
  busy?: boolean;
  onConfirm: () => void;
  children?: React.ReactNode;
}) {
  const { t } = usePreferences();
  return (
    <Modal
      open={open}
      onOpenChange={onOpenChange}
      title={title}
      description={description}
      footer={
        <>
          <Button variant="outline" onClick={() => onOpenChange(false)}>
            {t('Annuler', 'Cancel')}
          </Button>
          <Button variant={danger ? 'dangerSolid' : 'default'} disabled={busy} onClick={onConfirm}>
            {confirmLabel}
          </Button>
        </>
      }
    >
      {children}
    </Modal>
  );
}

// Non-modal: menu items open dialogs, and two stacked modal layers leave `pointer-events: none` on the body.
export function Menu(props: React.ComponentProps<typeof Dropdown.Root>) {
  return <Dropdown.Root modal={false} {...props} />;
}
export const MenuTrigger = Dropdown.Trigger;

export function MenuContent({ className, align = 'end', ...props }: React.ComponentProps<typeof Dropdown.Content>) {
  return (
    <Dropdown.Portal>
      <Dropdown.Content className={cn('menu', className)} align={align} sideOffset={6} collisionPadding={12} {...props} />
    </Dropdown.Portal>
  );
}

export function MenuItem({
  icon: Icon,
  danger = false,
  hint,
  className,
  children,
  asChild,
  ...props
}: React.ComponentProps<typeof Dropdown.Item> & { icon?: React.ComponentType<{ 'aria-hidden'?: boolean }>; danger?: boolean; hint?: React.ReactNode }) {
  const content = (label: React.ReactNode) => (
    <>
      {Icon && <Icon aria-hidden />}
      <span className="grow">{label}</span>
      {hint && <span className="menu-hint">{hint}</span>}
    </>
  );
  const itemClass = cn('menu-item', danger && 'danger', className);
  // Slot accepts a single child, so the icon and hint go inside the link rather than beside it.
  if (asChild && React.isValidElement<{ children?: React.ReactNode }>(children)) {
    return (
      <Dropdown.Item asChild className={itemClass} {...props}>
        {React.cloneElement(children, undefined, content(children.props.children))}
      </Dropdown.Item>
    );
  }
  return (
    <Dropdown.Item className={itemClass} {...props}>
      {content(children)}
    </Dropdown.Item>
  );
}

export function MenuSeparator() {
  return <Dropdown.Separator className="menu-sep" />;
}

export function MenuLabel({ children }: { children: React.ReactNode }) {
  return <Dropdown.Label className="menu-label">{children}</Dropdown.Label>;
}

export function RowActions({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <Menu>
      <MenuTrigger asChild>
        <Button variant="ghost" size="iconSm" aria-label={label}>
          <MoreVertical />
        </Button>
      </MenuTrigger>
      <MenuContent>{children}</MenuContent>
    </Menu>
  );
}

export function TooltipProvider({ children }: { children: React.ReactNode }) {
  return (
    <Tip.Provider delayDuration={250} skipDelayDuration={200}>
      {children}
    </Tip.Provider>
  );
}

export function Tooltip({
  content,
  children,
  side = 'top',
  panel = false,
}: {
  content: React.ReactNode;
  children: React.ReactElement;
  side?: 'top' | 'right' | 'bottom' | 'left';
  panel?: boolean;
}) {
  return (
    <Tip.Root>
      <Tip.Trigger asChild>{children}</Tip.Trigger>
      <Tip.Portal>
        <Tip.Content className={panel ? 'tooltip tooltip-panel' : 'tooltip'} side={side} sideOffset={6} collisionPadding={12}>
          {content}
        </Tip.Content>
      </Tip.Portal>
    </Tip.Root>
  );
}

export function InfoTip({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <Tooltip content={children} panel>
      <button type="button" className="info-tip" aria-label={label}>
        <Info aria-hidden="true" />
      </button>
    </Tooltip>
  );
}
