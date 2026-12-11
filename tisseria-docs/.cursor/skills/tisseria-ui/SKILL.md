---
name: tisseria-ui
description: Tisseria frontend conventions
---

## V1.2 workspace rules
Use semantic tokens and app/brand-foundation.css. Warm Cream content, Sand canvas; dark surfaces remain black/anthracite with olive accents. Gradients belong in shell, header and hero, not tables or forms. Compact searchable launchers, no nested card borders. Keep keyboard access, focus, FR/EN, responsive layouts. Preserve existing API contracts. Product preview must never submit requests for another product until an authorized product-scoped adapter is implemented. Role trees are presentation only; group permissions by actual module/subModule, never infer inheritance.

## V1.3 — Navigation and iconography
- Header and sidebar must be visually distinct from content: Espresso gradient in light, black/anthracite in dark. Warm Cream content in light; never inherit white text from navigation into popovers.
- Product/service switchers: searchable, compact, current context visible, explicit selected state. Product preview must never perform IAM operations for a different product.
- Lucide: navigation 18px, actions 16–18px, stroke 1.75; use Network for roles, ShieldCheck for permissions, Fingerprint for effective access/IAM, ContactRound for members, Workflow for Job, LibraryBig for Catalog, FlaskConical for Playground, Blocks for platform. Avoid decorative icon boxes on every menu item.
- Account menu owns sign-out; language and theme use accessible icon controls. No raw client identifier in the global header; keep existing client context configurable in settings.
- Verify both themes, focus, responsive layout and real browser contrast before accepting changes. Preserve IAM contracts and documentation routes.
