// node web/tests/sorter.test.mjs
import assert from "node:assert/strict";
import { sortMovers } from "../sorter.js";

const m = (n, o, nw) => ({ id: n, n, t: "", p: [], old: o, new: nw });
const names = (l) => l.map((x) => x.n);

// by rating: higher new rating first even if he fell
assert.deepEqual(names(sortMovers([m("Steph", 93, 94), m("Luka", 97, 96)])), ["Luka", "Steph"]);
// same new rating: riser before faller
assert.deepEqual(names(sortMovers([m("Wemby", 91, 90), m("Cade", 89, 90)])), ["Cade", "Wemby"]);
// risers with same new rating: bigger gain first
assert.deepEqual(names(sortMovers([m("A", 87, 88), m("B", 85, 88)])), ["B", "A"]);
// fallers with same new rating: smaller drop first
assert.deepEqual(names(sortMovers([m("Big", 84, 80), m("Small", 81, 80)])), ["Small", "Big"]);
// unchanged players are left out
assert.deepEqual(names(sortMovers([m("Same", 80, 80), m("Up", 79, 80)])), ["Up"]);

// by change: absolute size first
assert.deepEqual(names(sortMovers([m("Up2", 80, 82), m("Down4", 90, 86), m("Up3", 70, 73)], "change")),
  ["Down4", "Up3", "Up2"]);
// same size: higher new rating first
assert.deepEqual(names(sortMovers([m("Low", 70, 74), m("High", 92, 88)], "change")), ["High", "Low"]);
// same size and new rating: riser before faller
assert.deepEqual(names(sortMovers([m("Fall", 84, 80), m("Rise", 76, 80)], "change")), ["Rise", "Fall"]);

console.log("sorter: all tests passed");
