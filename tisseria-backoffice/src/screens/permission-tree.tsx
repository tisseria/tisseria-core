'use client';

import * as React from 'react';
import { ChevronRight, SearchX } from 'lucide-react';
import { EmptyState, SearchInput, usePreferences } from '@/src/ui';
import type { CatalogPermission } from '@/src/iam/client';

type SubModule = { key: string; name: string; permissions: CatalogPermission[] };
type Module = { key: string; name: string; subModules: SubModule[] };

export function buildTree(permissions: CatalogPermission[]): Module[] {
  const modules = new Map<string, Module>();
  for (const permission of permissions) {
    const moduleKey = permission.moduleKey || permission.module || '—';
    const module = modules.get(moduleKey) ?? { key: moduleKey, name: permission.module || moduleKey, subModules: [] };
    modules.set(moduleKey, module);
    const subKey = permission.subModuleKey || `${moduleKey}::${permission.subModule}`;
    let sub = module.subModules.find((item) => item.key === subKey);
    if (!sub) {
      sub = { key: subKey, name: permission.subModule || subKey, permissions: [] };
      module.subModules.push(sub);
    }
    sub.permissions.push(permission);
  }
  return [...modules.values()];
}

function GroupCheckbox({ codes, selected, onToggle, label }: { codes: string[]; selected: Set<string>; onToggle: (codes: string[], on: boolean) => void; label: string }) {
  const ref = React.useRef<HTMLInputElement>(null);
  const count = codes.filter((code) => selected.has(code)).length;
  const all = count === codes.length && codes.length > 0;
  React.useEffect(() => {
    if (ref.current) ref.current.indeterminate = count > 0 && !all;
  }, [count, all]);
  return (
    <input
      ref={ref}
      type="checkbox"
      checked={all}
      aria-label={label}
      aria-checked={count > 0 && !all ? 'mixed' : all}
      onChange={() => onToggle(codes, !all)}
      onClick={(event) => event.stopPropagation()}
    />
  );
}

/**
 * Catalog permissions grouped by module and submodule. Without `onChange` the tree is read-only and
 * only lists the permissions present in `selected`.
 */
export function PermissionTree({
  permissions,
  selected,
  onChange,
  emptyLabel,
}: {
  permissions: CatalogPermission[];
  selected: Set<string>;
  onChange?: (next: Set<string>) => void;
  emptyLabel?: string;
}) {
  const { t } = usePreferences();
  const [query, setQuery] = React.useState('');
  const [onlySelected, setOnlySelected] = React.useState(!onChange);
  const editable = Boolean(onChange);

  const visible = React.useMemo(() => {
    const q = query.trim().toLowerCase();
    return permissions.filter(
      (permission) =>
        (!onlySelected || selected.has(permission.code)) &&
        (!q || [permission.code, permission.label, permission.subModule, permission.module].some((value) => value?.toLowerCase().includes(q))),
    );
  }, [permissions, query, onlySelected, selected]);
  const tree = React.useMemo(() => buildTree(visible), [visible]);

  const toggle = (codes: string[], on: boolean) => {
    if (!onChange) return;
    const next = new Set(selected);
    for (const code of codes) {
      if (on) next.add(code);
      else next.delete(code);
    }
    onChange(next);
  };

  return (
    <div className="stack-md">
      <div className="toolbar" style={{ marginBottom: 0 }}>
        <SearchInput label={t('Rechercher une permission', 'Search permissions')} value={query} onChange={(event) => setQuery(event.target.value)} />
        {editable && (
          <label className="row muted" style={{ fontSize: 13 }}>
            <input type="checkbox" checked={onlySelected} onChange={(event) => setOnlySelected(event.target.checked)} />
            {t('Uniquement la sélection', 'Selected only')}
          </label>
        )}
        <span className="grow" />
        <span className="muted" style={{ fontSize: 12 }}>
          {editable
            ? t(`${selected.size} sur ${permissions.length} sélectionnées`, `${selected.size} of ${permissions.length} selected`)
            : t(`${visible.length} permission(s)`, `${visible.length} permission(s)`)}
        </span>
      </div>
      {tree.length === 0 ? (
        <EmptyState icon={SearchX} title={query ? t('Aucun résultat', 'No results') : emptyLabel ?? t('Aucune permission', 'No permissions')}>
          {query ? t('Modifiez la recherche ou affichez toutes les permissions.', 'Change the search or show all permissions.') : undefined}
        </EmptyState>
      ) : (
        <div className="ptree">
          {tree.map((module) => {
            const moduleCodes = module.subModules.flatMap((sub) => sub.permissions.map((permission) => permission.code));
            return (
              <details className="ptree-module" key={module.key} open>
                <summary>
                  <ChevronRight className="ptree-chev" aria-hidden="true" />
                  {editable && <GroupCheckbox codes={moduleCodes} selected={selected} onToggle={toggle} label={t(`Tout le module ${module.name}`, `Whole ${module.name} module`)} />}
                  <span>{module.name}</span>
                  <span className="count">{editable ? `${moduleCodes.filter((code) => selected.has(code)).length}/${moduleCodes.length}` : moduleCodes.length}</span>
                </summary>
                <div className="ptree-body">
                  {module.subModules.map((sub) => {
                    const codes = sub.permissions.map((permission) => permission.code);
                    return (
                      <details className="ptree-sub" key={sub.key} open>
                        <summary>
                          <ChevronRight className="ptree-chev" aria-hidden="true" />
                          {editable && <GroupCheckbox codes={codes} selected={selected} onToggle={toggle} label={t(`Tout le sous-module ${sub.name}`, `Whole ${sub.name} submodule`)} />}
                          <span>{sub.name}</span>
                          <span className="count">{editable ? `${codes.filter((code) => selected.has(code)).length}/${codes.length}` : codes.length}</span>
                        </summary>
                        <div className="ptree-perms">
                          {sub.permissions.map((permission) => {
                            const body = (
                              <span className="cell-stack">
                                <span>{permission.label || permission.code}</span>
                                {permission.label && <code>{permission.code}</code>}
                                {permission.commercialFeature && (
                                  <span className="muted" style={{ fontSize: 12 }}>
                                    {t('Offre', 'Plan feature')} : {permission.commercialFeature}
                                  </span>
                                )}
                              </span>
                            );
                            return editable ? (
                              <label className="ptree-perm" key={permission.code}>
                                <input type="checkbox" checked={selected.has(permission.code)} onChange={(event) => toggle([permission.code], event.target.checked)} />
                                {body}
                              </label>
                            ) : (
                              <div className="ptree-perm" key={permission.code}>
                                {body}
                              </div>
                            );
                          })}
                        </div>
                      </details>
                    );
                  })}
                </div>
              </details>
            );
          })}
        </div>
      )}
    </div>
  );
}

/** Permission codes that are not in the catalog still have to be shown (stale role, newer IAM). */
export function catalogWithUnknown(catalog: CatalogPermission[], codes: Iterable<string>, otherLabel: string): CatalogPermission[] {
  const known = new Set(catalog.map((permission) => permission.code));
  const extra = [...codes]
    .filter((code) => !known.has(code))
    .map((code) => ({ module: otherLabel, subModule: otherLabel, code }) satisfies CatalogPermission);
  return [...catalog, ...extra];
}
