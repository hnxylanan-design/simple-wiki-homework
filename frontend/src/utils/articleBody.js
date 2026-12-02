const MARKED_HEADING = /^##[ \t]+(\S.*)$/;
const IMAGE_LINE = /^!\[((?:\\[\\\[\]]|[^\]\\])*)\]\(([^\s]+)\)$/;

function safeUrl(value, allowUploads = false) {
  if (/[\x00-\x20\x7f\\]/.test(value)) return '';
  try {
    if (allowUploads && value.startsWith('/uploads/')) {
      const url = new URL(value, 'https://wiki.invalid');
      return url.pathname.startsWith('/uploads/') ? value : '';
    }
    const url = new URL(value);
    return url.protocol === 'https:' || url.protocol === 'http:' ? url.href : '';
  } catch {
    return '';
  }
}

function imageFromLine(line) {
  const match = line.trim().match(IMAGE_LINE);
  const url = match && safeUrl(match[2], true);
  return url ? { url, alt: match[1].replace(/\\([\\\[\]])/g, '$1') } : null;
}

export function articleImages(body) {
  return (body || '').split(/\r?\n/).flatMap((line, index) => {
    const image = imageFromLine(line);
    return image ? [{ ...image, line: index }] : [];
  });
}

export function imageMarkdown(name, url) {
  return `![${name.replace(/[\r\n]/g, ' ').replace(/[\\\[\]]/g, '\\$&')}](${url})`;
}

export function hasSeparateSummary(row) {
  const summary = row?.summary?.trim();
  return Boolean(summary && !row.body?.trimStart().startsWith(summary));
}

export function inlineParts(text) {
  const parts = [];
  let end = 0;
  const marks = /\*\*([^*\n]+)\*\*|(?<!!)\[([^\]\n]+)\]\(([^\s()]*(?:\([^\s()]*\)[^\s()]*)*)\)/g;
  for (const match of text.matchAll(marks)) {
    const articleId = match[3]?.match(/^#\/article\/([1-9]\d*)$/)?.[1];
    const url = match[3] && safeUrl(match[3]);
    if (!match[1] && !articleId && !url) continue;
    if (match.index > end) parts.push({ text: text.slice(end, match.index) });
    parts.push(match[1] ? { text: match[1], bold: true } : { text: match[2], articleId, url });
    end = match.index + match[0].length;
  }
  if (end < text.length) parts.push({ text: text.slice(end) });
  return parts;
}

function plainHeading(lines, index) {
  const text = lines[index].trim();
  const length = Array.from(text).length;
  return index > 0 && !lines[index - 1].trim() && !lines[index + 1]?.trim()
    && length >= 2 && length <= 24 && /[\p{L}\p{N}]/u.test(text)
    && !/[\p{P}…]$/u.test(text) && !/^(?:[#>*-] |!\[)/.test(text)
    ? text : '';
}

export function articleSections(body) {
  const sections = [];
  const lines = (body || '').split(/\r?\n/);
  const hasMarkedHeadings = lines.some((line) => MARKED_HEADING.test(line));
  let section = { title: '正文', lines: [], heading: false };
  lines.forEach((line, index) => {
    const title = hasMarkedHeadings ? line.match(MARKED_HEADING)?.[1].trim() : plainHeading(lines, index);
    if (title) {
      if (section.heading || section.lines.some((text) => text.trim())) sections.push(section);
      section = { title, lines: [], heading: true };
    } else {
      section.lines.push(line);
    }
  });
  if (section.heading || section.lines.some((text) => text.trim())) sections.push(section);
  return sections.map(({ title, lines }, index) => ({ id: `section-${index + 1}`, title, blocks: textBlocks(lines) }));
}

function textBlocks(lines) {
  const blocks = [];
  let current;
  for (const line of lines) {
    if (!line.trim()) {
      current = null;
      continue;
    }
    const image = imageFromLine(line);
    if (image) {
      blocks.push({ type: 'image', ...image });
      current = null;
      continue;
    }
    const type = line.startsWith('- ') ? 'list' : line.startsWith('> ') ? 'quote' : 'text';
    if (!current || current.type !== type) {
      current = { type, lines: [] };
      blocks.push(current);
    }
    current.lines.push(type === 'text' ? line : line.slice(2));
  }
  return blocks;
}
