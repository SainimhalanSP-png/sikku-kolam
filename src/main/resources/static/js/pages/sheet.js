import { $ } from '../page.js';
import { Kolam, Layout } from '../kolam.js';
import { ink } from '../ink.js';

const dots = rows => ink(new Kolam(Layout.parse(rows)), { unit: 17, strokes: [], margin: .4 });
$('straight').append(dots('9-9-9-9-9-9-9-9-9'));
$('staggered').append(dots('5-6-7-8-9-8-7-6-5'));
$('print').onclick = () => print();
