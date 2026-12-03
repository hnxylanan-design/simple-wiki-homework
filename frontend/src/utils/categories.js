export function categoryTrail(categories, id) {
  const byId = new Map(categories.map((row) => [row.id, row]));
  const trail = [];
  const seen = new Set();
  for (let row = byId.get(id); row && !seen.has(row.id); row = byId.get(row.parentId)) {
    trail.unshift(row);
    seen.add(row.id);
  }
  return trail;
}

export function categoryLabel(categories, id) {
  return categoryTrail(categories, id).map(({ name }) => name).join(' / ');
}

export function categoryTree(categories) {
  const nodes = new Map(categories.map((row) => [row.id, { ...row, children: [] }]));
  const roots = [];
  for (const node of nodes.values()) {
    const parent = nodes.get(node.parentId);
    if (parent) parent.children.push(node);
    else roots.push(node);
  }
  return roots;
}
