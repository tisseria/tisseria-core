import type { Node } from 'fumadocs-core/page-tree';

export type NavNode =
  | { type: 'page'; name: string; url: string }
  | { type: 'folder'; name: string; url?: string; children: NavNode[] }
  | { type: 'separator'; name: string };

export function serializeTree(nodes: Node[]): NavNode[] {
  const result: NavNode[] = [];
  for (const node of nodes) {
    if (node.type === 'separator') {
      result.push({ type: 'separator', name: typeof node.name === 'string' ? node.name : '' });
      continue;
    }
    if (node.type === 'page') {
      result.push({ type: 'page', name: typeof node.name === 'string' ? node.name : 'Page', url: node.url });
      continue;
    }
    result.push({
      type: 'folder',
      name: typeof node.name === 'string' ? node.name : 'Section',
      url: node.index?.url,
      children: serializeTree(node.children),
    });
  }
  return result;
}
