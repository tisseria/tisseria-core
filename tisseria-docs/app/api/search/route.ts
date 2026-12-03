import { source } from '@/lib/source';

type Highlight = {
  type: 'text';
  content: string;
  styles?: { highlight: true };
};

function highlight(content: string, query: string): Highlight[] {
  const terms = query
    .trim()
    .split(/\s+/)
    .filter(Boolean)
    .map((term) => term.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'));
  if (terms.length === 0) return [{ type: 'text', content }];

  const regex = new RegExp(`(${terms.join('|')})`, 'gi');
  const parts: Highlight[] = [];
  let index = 0;
  for (const match of content.matchAll(regex)) {
    const start = match.index ?? 0;
    if (index < start) {
      parts.push({ type: 'text', content: content.slice(index, start) });
    }
    parts.push({ type: 'text', content: match[0], styles: { highlight: true } });
    index = start + match[0].length;
  }
  if (index < content.length) {
    parts.push({ type: 'text', content: content.slice(index) });
  }
  return parts.length > 0 ? parts : [{ type: 'text', content }];
}

export function GET(request: Request) {
  const url = new URL(request.url);
  const query = url.searchParams.get('query') ?? '';
  const locale = url.searchParams.get('locale') ?? 'en';
  const terms = query.toLowerCase().split(/\s+/).filter(Boolean);
  if (terms.length === 0) return Response.json([]);

  const results = source.getPages(locale).flatMap((page) => {
    const title = page.data.title ?? page.url;
    const description = page.data.description ?? '';
    const haystack = `${title} ${description}`.toLowerCase();
    if (!terms.every((term) => haystack.includes(term))) return [];

    return [
      {
        type: 'page' as const,
        id: page.url,
        url: page.url,
        content: title,
        breadcrumbs: [] as string[],
        contentWithHighlights: highlight(title, query),
      },
    ];
  });

  return Response.json(results);
}
