---
name: tisseria-ui
description: Maintain the Tisseria Backoffice design system (Terracotta Weave tokens, src/ui primitives, App Shell, accessibility, visual acceptance). Use for any change to styles.css, src/ui, layout, theme, density or responsive behaviour.
---

# Tisseria UI

## Identity
- Terracotta Weave: Clay #B5533C, Sand #E9D8C4, Olive #6B7046, Espresso #3A2A22, Warm Cream #F8F0E5.
- Light theme "Sand & Terracotta": Sand canvas, Warm Cream surfaces, Espresso shell. Dark theme "Black & Olive": #09090B canvas, #18181B surfaces, Olive accents (#6B7046, #A5AE79).
- Geist (text) and Geist Mono (codes, identifiers). Body 14px, controls 13px, page titles 26px, controls 36px high (32px small).
- Official logos only (`public/logo-light.svg` in the shell). Gradients belong to the shell (masthead, sidebar) and the page header wave, never to tables or forms.
- Never white text on cream. Popovers and menus use surface tokens, not shell colours.

## Single stylesheet
- `src/ui/styles.css` is the only stylesheet; `app/globals.css` imports Tailwind then it. It is unlayered, so it wins over Tailwind utilities.
- Tailwind utility names still apply when they match our class names. Never name a class after a Tailwind utility: `outline`, `hidden`, `block`, `flex`, `grid`, `table`, `list-item`, `border`, `shadow`, `ring`, `truncate`, `container`… (incident: `.badge.outline` picked up Tailwind's `outline` and drew a dark ring; renamed `badge-outline`).
- Absolutely positioned helpers (`sr-only`) inside a horizontal scroller need a positioned scroller (`.tablewrap{position:relative}`), otherwise they widen the whole page on mobile.

## Primitives (src/ui, re-exported by `@/src/ui`)
- `Button` (variants default/outline/ghost/danger/dangerSolid, sizes md/sm/icon/iconSm, `asChild`), `Badge` (`tone`, `dot`, `outline`), `Count`.
- `Card`, `Section` (title, description, actions, footer, flush), `Facts`/`Fact`.
- `Input`, `Textarea`, `Select`, `FormField` (label, help, error, optional, hint), `SearchInput` (always labelled).
- `Table`, `usePagination`, `TablePagination`, `SkeletonRows`.
- `Modal`, `ConfirmDialog`, `Menu`/`MenuTrigger`/`MenuContent`/`MenuItem`/`RowActions`, `Tooltip`, `InfoTip`.
- `Callout`, `EmptyState`, `Skeleton`, `ToastProvider`/`useToast`, `CopyButton`.
- `PageHeader` (crumbs, title, lead, actions, guides, badges; empty `crumbs` hides the breadcrumb), `Tabs`, `Segmented`.
- Do not create one-off variants of these in screens. Extend the primitive instead.

## Radix rules
- `Menu` is `modal={false}`: a modal dropdown that opens a Dialog leaves `pointer-events:none` on `<body>`.
- A Radix `Slot` (`asChild`) takes exactly one child. `MenuItem asChild` clones the child and injects icon and label inside it.
- Interactive primitives come from Radix (dialog, dropdown-menu, popover, tooltip). Icons from Lucide (18px navigation, 16px actions, stroke 1.75).

## Density and layout
- Dense but airy: 16px gaps between panels, 12px toolbar gap, 25 rows per page by default (10/25/50).
- Toolbars: primary action, divider, search, filters. Dividers hide below 720px.
- Use the full workspace by default. `.layout-aside` reserves a second column only when a nonempty direct `aside` is present, and stacks below 1024px. Keep the primary navigation distinct from optional page panels.
- Follow Developers’ launcher pattern: grid icon, current service, searchable popover with a clear availability state. Keep product/client controls separate and service-specific.
- Mobile (<=720px): masthead keeps menu, logo, client, language, theme, account; Developers moves into the account menu (`.only-compact`).

## Accessibility
- Every icon-only control has `aria-label`; collapsed navigation adds tooltips.
- Visible focus everywhere; Escape closes drawer, menus and dialogs; opening the mobile drawer moves focus to the current item.
- Disabled actions keep a reason (`title` or menu hint naming the missing permission).
- Respect `prefers-reduced-motion` (skeleton shimmer off).

## Visual acceptance (required before delivering UI work)
1. Run the console and inject `docs/recette/mock-gateway.js` with CDP `Page.addScriptToEvaluateOnNewDocument` (after `Page.enable`). It serves synthetic data only.
2. Emulate 1280x800 and 390x844. Capture with `Page.captureScreenshot` and decode with `docs/recette/decode.py <name>`.
3. Check: light and dark, FR and EN, collapsed sidebar, mobile drawer, no horizontal overflow (`scrollWidth === innerWidth`), loading, empty, error and restricted states, menus and dialogs (body interactive after close).
4. Never read token values in browser evaluations. Inspect storage key names only. Screenshots must contain synthetic data only.
5. Run `tsc --noEmit` and `next build`. Build from a copy if a dev server is using `.next`.
