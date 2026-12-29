// A floor seen at an angle: straight lines stay straight, but the far side looks smaller. Four points and where they
// ended up in the picture are enough to work out where every other point went.

export function plane(from, to) {
  const rows = [];
  from.forEach(([x, y], i) => {
    const [u, v] = to[i];
    rows.push([x, y, 1, 0, 0, 0, -u * x, -u * y, u], [0, 0, 0, x, y, 1, -v * x, -v * y, v]);
  });
  const h = solve(rows);
  if (!h) return null;
  return ([x, y]) => {
    const w = h[6] * x + h[7] * y + 1;
    return [(h[0] * x + h[1] * y + h[2]) / w, (h[3] * x + h[4] * y + h[5]) / w];
  };
}

// Eight equations with eight unknowns, by elimination.
function solve(rows) {
  const n = rows.length;
  for (let c = 0; c < n; c++) {
    let best = c;
    for (let r = c + 1; r < n; r++) if (Math.abs(rows[r][c]) > Math.abs(rows[best][c])) best = r;
    if (Math.abs(rows[best][c]) < 1e-9) return null;
    [rows[c], rows[best]] = [rows[best], rows[c]];
    for (let r = 0; r < n; r++) {
      if (r === c) continue;
      const times = rows[r][c] / rows[c][c];
      for (let k = c; k <= n; k++) rows[r][k] -= times * rows[c][k];
    }
  }
  return rows.map((row, i) => row[n] / row[i]);
}

// Four dots that lie far apart, no three of them nearly in one line.
export function corners(layout) {
  const ends = [];
  layout.rows.forEach((count, row) => {
    ends.push(layout.first[row]);
    if (count > 1) ends.push(layout.first[row] + count - 1);
    if (count > 2) ends.push(layout.first[row] + (count >> 1));
  });
  const area = (a, b, c) => Math.abs((b.x - a.x) * (c.y - a.y) - (c.x - a.x) * (b.y - a.y));
  let best = null, widest = 0;
  for (let i = 0; i < ends.length; i++) for (let j = i + 1; j < ends.length; j++) for (let k = j + 1; k < ends.length; k++) for (let l = k + 1; l < ends.length; l++) {
    const [a, b, c, d] = [i, j, k, l].map(n => layout.dots[ends[n]]);
    const least = Math.min(area(a, b, c), area(a, b, d), area(a, c, d), area(b, c, d));
    if (least > widest) [best, widest] = [[a, b, c, d], least];
  }
  return best;
}
