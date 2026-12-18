// Movers sort rules. Same rules as the Android app (MoversSorter.kt).
// A mover: { id, n (name), t (team), p (positions), old, new }

const change = (m) => m.new - m.old;
const byName = (a, b) => (a.n < b.n ? -1 : a.n > b.n ? 1 : 0);

// By rating (default): higher new rating first, up or down.
// Same new rating: risers before fallers; risers by bigger gain; fallers by smaller drop.
export function byRating(a, b) {
  if (a.new !== b.new) return b.new - a.new;
  const ra = change(a) > 0, rb = change(b) > 0;
  if (ra !== rb) return ra ? -1 : 1;
  const d = ra ? change(b) - change(a) : Math.abs(change(a)) - Math.abs(change(b));
  return d !== 0 ? d : byName(a, b);
}

// By change: biggest absolute change first, up or down.
// Same size: higher new rating first; same new rating: riser before faller.
export function byChange(a, b) {
  const size = Math.abs(change(b)) - Math.abs(change(a));
  if (size !== 0) return size;
  if (a.new !== b.new) return b.new - a.new;
  const ra = change(a) > 0, rb = change(b) > 0;
  if (ra !== rb) return ra ? -1 : 1;
  return byName(a, b);
}

export function sortMovers(movers, mode = "rating") {
  return movers.filter((m) => change(m) !== 0).slice().sort(mode === "change" ? byChange : byRating);
}
