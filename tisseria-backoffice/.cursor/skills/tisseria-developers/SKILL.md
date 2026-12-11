---
name: tisseria-developers
description: Apply the Tisseria visual system to developer portals and link the Backoffice to Tisseria Developers.
---
Apply tisseria-ui first. Use Geist Mono for code, clear API navigation, readable examples and explicit sandbox labels. Preserve the Terracotta Weave identity. This backoffice repository does not contain the Developers application (tisseria-docs); apply these conventions when working on it.

Linking from the Backoffice: the base URL comes from `NEXT_PUBLIC_DOCS_BASE_URL` (default `http://localhost:3000`). English pages have no prefix, French pages live under `/fr`. Only link pages declared in `src/console/docs.ts`, and check them with `curl` (FR and EN) when adding one. Never invent a documentation URL; add missing guides to `docs/ui-refactor.md`.
