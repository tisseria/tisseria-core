'use client';

import type { NavNode } from '@/lib/nav-tree';
import { normalizePathname } from '@/lib/services';
import {
  BookOpen,
  ChevronRight,
  Workflow,
  Home,
  LibraryBig,
  PanelLeftClose,
  PanelLeftOpen,
  Search,
  Blocks,
  Fingerprint,
  FlaskConical,
  X,
} from 'lucide-react';
import Link from 'next/link';
import { usePathname } from 'next/navigation';
import { useEffect, useState } from 'react';

export type { NavNode };

const SIDEBAR_STORAGE_KEY = 'tisseria-docs-sidebar';
const FOLDERS_STORAGE_KEY = 'tisseria-docs-folders-closed';

function folderKey(node: NavNode, pathPrefix: string): string {
  return `${pathPrefix}/${node.name}`;
}

function containsActivePath(node: NavNode, pathname: string): boolean {
  if (node.type === 'page') return pathname === node.url;
  if (node.type === 'folder') {
    if (node.url && pathname === node.url) return true;
    return node.children.some((child) => containsActivePath(child, pathname));
  }
  return false;
}

function collectAncestorFolderKeys(nodes: NavNode[], pathname: string, prefix = ''): string[] {
  const keys: string[] = [];
  for (const node of nodes) {
    if (node.type === 'folder' && containsActivePath(node, pathname)) {
      const key = folderKey(node, prefix);
      keys.push(key);
      keys.push(...collectAncestorFolderKeys(node.children, pathname, key));
    }
  }
  return keys;
}

function matchesQuery(node: NavNode, query: string): boolean {
  const q = query.trim().toLowerCase();
  if (!q) return true;
  if (node.type === 'separator') return node.name.toLowerCase().includes(q);
  if (node.name.toLowerCase().includes(q)) return true;
  if (node.type === 'folder') return node.children.some((child) => matchesQuery(child, query));
  return false;
}

function quickRailIcon(url: string) {
  if (url.includes('/iam')) return Fingerprint;
  if (url.includes('/job')) return Workflow;
  if (url.includes('/catalog')) return LibraryBig;
  if (url.includes('/playground')) return FlaskConical;
  if (url.includes('/localhost') || url.includes('/products')) return Blocks;
  return BookOpen;
}

function railMatchScore(url: string, pathname: string, homeHref: string): number {
  if (url === homeHref) return pathname === homeHref ? url.length : 0;
  if (pathname === url) return url.length + 1;
  const section = url.split('/').slice(0, -1).join('/');
  if (section.length > 1 && (pathname === section || pathname.startsWith(`${section}/`))) return section.length;
  if (pathname.startsWith(`${url}/`)) return url.length;
  return 0;
}

function firstPageUrl(node: NavNode): string {
  if (node.type === 'page') return node.url;
  if (node.type === 'folder') {
    if (node.url) return node.url;
    for (const child of node.children) {
      const found = firstPageUrl(child);
      if (found) return found;
    }
  }
  return '';
}

function SidebarBranch({
  node,
  pathname,
  query,
  depth,
  keyPrefix,
  closedFolders,
  onToggleFolder,
  onNavigate,
}: {
  node: NavNode;
  pathname: string;
  query: string;
  depth: number;
  keyPrefix: string;
  closedFolders: string[];
  onToggleFolder: (key: string) => void;
  onNavigate?: () => void;
}) {
  if (!matchesQuery(node, query)) return null;

  if (node.type === 'separator') {
    return <div className="docnav-separator">{node.name}</div>;
  }

  if (node.type === 'page') {
    const active = pathname === node.url;
    const Icon = depth === 0 ? quickRailIcon(node.url) : null;
    return (
      <Link
        href={node.url}
        className={`docnav-item ${active ? 'active' : ''}`}
        aria-current={active ? 'page' : undefined}
        onClick={onNavigate}
      >
        {Icon ? <Icon size={18} strokeWidth={1.75} aria-hidden="true" /> : null}
        <span className="docnav-item-text">{node.name}</span>
      </Link>
    );
  }

  const key = folderKey(node, keyPrefix);
  const searching = query.trim().length > 0;
  const hasActiveChild = containsActivePath(node, pathname);
  const isClosed = !searching && closedFolders.includes(key);
  const isOpen = !isClosed;
  const isSelfActive = Boolean(node.url && pathname === node.url);
  const SectionIcon = depth === 0 ? quickRailIcon(firstPageUrl(node)) : null;

  return (
    <div className={`docnav-folder ${depth > 0 ? 'is-nested' : ''}`}>
      <div className={`docnav-folder-row ${isSelfActive ? 'active' : hasActiveChild ? 'has-active' : ''}`}>
        {node.url ? (
          <>
            <Link
              href={node.url}
              className="docnav-folder-link"
              aria-current={isSelfActive ? 'page' : undefined}
              onClick={onNavigate}
            >
              {SectionIcon ? <SectionIcon size={18} strokeWidth={1.75} aria-hidden="true" /> : null}
              <span>{node.name}</span>
            </Link>
            <button
              type="button"
              className="docnav-chevron-btn"
              aria-label={isOpen ? `Collapse ${node.name}` : `Expand ${node.name}`}
              aria-expanded={isOpen}
              onClick={() => onToggleFolder(key)}
            >
              <ChevronRight size={15} className={`docnav-chevron ${isOpen ? 'is-open' : ''}`} />
            </button>
          </>
        ) : (
          <button
            type="button"
            className="docnav-folder-trigger"
            aria-expanded={isOpen}
            onClick={() => onToggleFolder(key)}
          >
            {SectionIcon ? <SectionIcon size={18} strokeWidth={1.75} aria-hidden="true" /> : null}
            <span className="docnav-folder-label">{node.name}</span>
            <ChevronRight size={15} className={`docnav-chevron ${isOpen ? 'is-open' : ''}`} />
          </button>
        )}
      </div>

      {isOpen ? (
        <div className="docnav-children">
          {node.children.map((child) => (
            <SidebarBranch
              key={`${key}/${child.type}/${child.name}/${'url' in child ? child.url ?? '' : ''}`}
              node={child}
              pathname={pathname}
              query={query}
              depth={depth + 1}
              keyPrefix={key}
              closedFolders={closedFolders}
              onToggleFolder={onToggleFolder}
              onNavigate={onNavigate}
            />
          ))}
        </div>
      ) : null}
    </div>
  );
}

export function DocSidebar({
  nodes,
  homeHref,
  lang,
}: {
  nodes: NavNode[];
  homeHref: string;
  lang: string;
}) {
  const rawPathname = usePathname();
  const pathname = normalizePathname(rawPathname);
  const isFr = lang === 'fr';
  const [query, setQuery] = useState('');
  const [collapsed, setCollapsed] = useState(false);
  const [closedFolders, setClosedFolders] = useState<string[]>([]);
  const [mobileOpen, setMobileOpen] = useState(false);
  const [hydrated, setHydrated] = useState(false);

  useEffect(() => {
    try {
      setCollapsed(localStorage.getItem(SIDEBAR_STORAGE_KEY) === 'collapsed');
      const stored = localStorage.getItem(FOLDERS_STORAGE_KEY);
      if (stored) {
        const parsed = JSON.parse(stored);
        if (Array.isArray(parsed)) setClosedFolders(parsed.filter((x): x is string => typeof x === 'string'));
      }
    } catch {
      // Ignore storage failures in restricted contexts
    }
    setHydrated(true);
  }, []);

  useEffect(() => {
    if (!hydrated) return;
    try {
      localStorage.setItem(SIDEBAR_STORAGE_KEY, collapsed ? 'collapsed' : 'open');
      localStorage.setItem(FOLDERS_STORAGE_KEY, JSON.stringify(closedFolders));
    } catch {
      // Ignore storage failures
    }
  }, [collapsed, closedFolders, hydrated]);

  useEffect(() => {
    setMobileOpen(false);
    const ancestors = collectAncestorFolderKeys(nodes, pathname);
    if (ancestors.length > 0) {
      setClosedFolders((prev) => prev.filter((key) => !ancestors.includes(key)));
    }
  }, [pathname, nodes]);

  useEffect(() => {
    if (!mobileOpen) return;
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setMobileOpen(false);
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [mobileOpen]);

  function toggleFolder(key: string) {
    setClosedFolders((prev) => (prev.includes(key) ? prev.filter((item) => item !== key) : [...prev, key]));
  }

  const visibleCount = nodes.filter((node) => matchesQuery(node, query)).length;

  const railLinks: { label: string; url: string }[] = [
    { label: isFr ? 'Accueil' : 'Home', url: homeHref },
    ...nodes
      .map((node) => {
        if (node.type === 'page') return { label: node.name, url: node.url };
        if (node.type === 'folder') {
          const firstChild = node.children.find((c): c is Extract<NavNode, { type: 'page' }> => c.type === 'page');
          const url = node.url ?? firstChild?.url;
          if (url) return { label: node.name, url };
        }
        return null;
      })
      .filter((item): item is { label: string; url: string } => item !== null)
      .slice(0, 8),
  ];

  const renderTree = (onNavigate?: () => void) => (
    <>
      <div className="docnav-search">
        <Search size={14} aria-hidden="true" />
        <input
          className="docnav-search-input"
          aria-label={isFr ? 'Rechercher dans la documentation' : 'Filter documentation'}
          placeholder={isFr ? 'Filtrer le menu…' : 'Filter menu…'}
          value={query}
          onChange={(event) => setQuery(event.target.value)}
        />
        {query ? (
          <button
            type="button"
            className="docnav-search-clear"
            aria-label={isFr ? 'Effacer la recherche' : 'Clear search'}
            onClick={() => setQuery('')}
          >
            <X size={13} />
          </button>
        ) : null}
      </div>

      <div className="docnav-scroll">
        <Link
          href={homeHref}
          className={`docnav-item docnav-home ${pathname === homeHref ? 'active' : ''}`}
          onClick={onNavigate}
        >
          <Home size={18} strokeWidth={1.75} aria-hidden="true" />
          <span className="docnav-item-text">{isFr ? 'Accueil' : 'Home'}</span>
        </Link>

        <div className="docnav-divider" />

        {visibleCount === 0 ? (
          <p className="docnav-empty">
            {isFr ? 'Aucune page trouvée.' : 'No matching pages.'}
          </p>
        ) : (
          nodes.map((node) => (
            <SidebarBranch
              key={`${node.type}/${node.name}/${'url' in node ? node.url ?? '' : ''}`}
              node={node}
              pathname={pathname}
              query={query}
              depth={0}
              keyPrefix=""
              closedFolders={closedFolders}
              onToggleFolder={toggleFolder}
              onNavigate={onNavigate}
            />
          ))
        )}
      </div>
    </>
  );

  return (
    <>
      <div className="docnav-mobile-bar">
        <button
          type="button"
          className="docnav-mobile-trigger"
          aria-expanded={mobileOpen}
          onClick={() => setMobileOpen(true)}
        >
          <PanelLeftOpen size={16} />
          <span>{isFr ? 'Menu documentation' : 'Documentation menu'}</span>
        </button>
      </div>

      {mobileOpen ? (
        <div className="docnav-drawer-backdrop" onClick={() => setMobileOpen(false)}>
          <aside
            className="docnav-drawer"
            aria-label={isFr ? 'Navigation documentation' : 'Documentation navigation'}
            onClick={(event) => event.stopPropagation()}
          >
            <div className="docnav-header">
              <span className="docnav-title">{isFr ? 'Documentation' : 'Documentation'}</span>
              <button
                type="button"
                className="docnav-collapse-btn"
                aria-label={isFr ? 'Fermer le menu' : 'Close menu'}
                onClick={() => setMobileOpen(false)}
              >
                <X size={16} />
              </button>
            </div>
            {renderTree(() => setMobileOpen(false))}
          </aside>
        </div>
      ) : null}

      <aside
        className={`docnav ${collapsed ? 'is-collapsed' : ''}`}
        aria-label={isFr ? 'Navigation documentation' : 'Documentation navigation'}
      >
        <div className="docnav-header">
          {!collapsed ? <span className="docnav-title">{isFr ? 'Documentation' : 'Documentation'}</span> : null}
          <button
            type="button"
            className="docnav-collapse-btn"
            aria-label={collapsed ? (isFr ? 'Déplier le menu' : 'Expand sidebar') : isFr ? 'Replier le menu' : 'Collapse sidebar'}
            title={collapsed ? (isFr ? 'Déplier le menu' : 'Expand sidebar') : isFr ? 'Replier le menu' : 'Collapse sidebar'}
            onClick={() => setCollapsed((value) => !value)}
          >
            {collapsed ? <PanelLeftOpen size={16} /> : <PanelLeftClose size={16} />}
          </button>
        </div>

        {collapsed ? (
          <nav className="docnav-rail" aria-label={isFr ? 'Raccourcis documentation' : 'Documentation shortcuts'}>
            {railLinks.map((item) => {
              const Icon = item.url === homeHref ? Home : quickRailIcon(item.url);
              const score = railMatchScore(item.url, pathname, homeHref);
              const best = railLinks.reduce((max, other) => Math.max(max, railMatchScore(other.url, pathname, homeHref)), 0);
              const active = score > 0 && score === best;
              return (
                <Link
                  key={item.url}
                  href={item.url}
                  className={`docnav-rail-btn ${active ? 'active' : ''}`}
                  title={item.label}
                  aria-label={item.label}
                >
                  <Icon size={17} />
                </Link>
              );
            })}
          </nav>
        ) : (
          renderTree()
        )}
      </aside>
    </>
  );
}
