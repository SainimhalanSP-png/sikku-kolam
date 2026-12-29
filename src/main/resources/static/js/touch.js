// What happens when somebody taps between dots: crossing lines turn back, and the other way round. In the middle
// of four dots there are three possibilities, so each tap goes on to the next one.

export function changeAt(kolam, spot) {
  if (spot.gaps.length === 1) return [spot.gaps[0], kolam.crossed[spot.gaps[0]] ? 0 : 1];
  const [one, other] = spot.gaps;
  if (kolam.crossed[one]) return [other, 1];
  return kolam.crossed[other] ? [other, 0] : [one, 1];
}

export function touch(kolam, spot) {
  return kolam.with([changeAt(kolam, spot)]);
}
