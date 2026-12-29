// Repeating a tap elsewhere, so that a kolam stays even while you change it.

const HALF = Math.PI, QUARTER = Math.PI / 2, THIRD = 2 * Math.PI / 3, SIXTH = Math.PI / 3;

const WAYS = [
  { id: 'one', says: 'only that place', by: [] },
  { id: 'mirror', says: 'its mirror image too', by: [{ mirror: true }] },
  { id: 'half', says: 'the opposite side too', by: [{ turn: HALF }] },
  { id: 'four', says: 'all four corners, mirrored', by: [{ mirror: true }, { turn: HALF }] },
  { id: 'quarter', says: 'all four sides, turning', by: [{ turn: QUARTER }] },
  { id: 'quarter-mirror', says: 'all four sides, mirrored', by: [{ turn: QUARTER }, { mirror: true }] },
  { id: 'third', says: 'three sides, turning', by: [{ turn: THIRD }] },
  { id: 'sixth', says: 'all six sides, turning', by: [{ turn: SIXTH }] },
  { id: 'sixth-mirror', says: 'all six sides, mirrored', by: [{ turn: SIXTH }, { mirror: true }] },
];

const key = (x, y) => `${Math.round(x * 100)},${Math.round(y * 100)}`;

// Where every gap lands after a turn or a mirror. Null if these dots do not fall on each other that way.
function landing(layout, { turn = 0, mirror = false }) {
  const middle = layout.height / 2, c = Math.cos(turn), s = Math.sin(turn);
  const at = new Map(layout.dots.map(dot => [key(dot.x, dot.y - middle), dot.index]));
  const to = layout.dots.map(dot => {
    const x = mirror ? -dot.x : dot.x, y = dot.y - middle;
    return at.get(key(x * c - y * s, x * s + y * c));
  });
  if (to.includes(undefined)) return null;
  return layout.gaps.map(gap => layout.gapAt[to[gap.a]][layout.neighbour[to[gap.a]].indexOf(to[gap.b])]);
}

// The ways that suit a layout, each with a function that gives all gaps belonging together with one gap.
export function waysFor(layout) {
  return WAYS.flatMap(({ id, says, by }) => {
    const moves = by.map(move => landing(layout, move));
    if (moves.includes(null)) return [];
    return [{
      id, says,
      together(gap) {
        const all = [gap];
        for (const one of all) for (const move of moves) if (!all.includes(move[one])) all.push(move[one]);
        return all;
      },
    }];
  });
}
