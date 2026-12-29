import { $ } from '../page.js';
import { Kolam } from '../kolam.js';
import { ink } from '../ink.js';

// A kolam with one part of its line missing.
const kolam = Kolam.read('3-3-3.eaf'), [line, ...rest] = kolam.lines;
$('loose').append(ink(kolam, { unit: 34, closed: false, strokes: [line.slice(2), ...rest] }));
