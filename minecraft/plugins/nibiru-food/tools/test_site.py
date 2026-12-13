#!/usr/bin/env python3
"""Three plain test restaurants (ground floor, street terrace, roof terrace) for the test rig, not for the resort.

python3 plugins/nibiru-food/tools/test_site.py OUT writes OUT/food.json (the layout) and OUT/blocks.txt (console commands).
"""
import json, pathlib, sys

out = pathlib.Path(sys.argv[1])
points, boxes, cmds = {}, {}, []


def restaurant(rid, ox, oz, wall, floor, wood):
    c = lambda s: cmds.append(s)
    fill = lambda x1, y1, z1, x2, y2, z2, b: c(f'fill {ox+x1} {y1} {oz+z1} {ox+x2} {y2} {oz+z2} {b}')
    put = lambda x, y, z, b: c(f'setblock {ox+x} {y} {oz+z} {b}')
    point = lambda n, x, y, z, yaw=0: points.__setitem__(f'{rid}.{n}', [ox + x, y, oz + z, yaw])
    c(f'forceload add {ox-2} {oz-9} {ox+22} {oz+20}')
    fill(-1, 79, -8, 21, 79, 19, floor)
    fill(0, 80, 0, 20, 83, 18, wall); fill(1, 80, 1, 19, 83, 17, 'air')
    fill(2, 81, 0, 6, 82, 0, 'glass'); fill(12, 81, 0, 18, 82, 0, 'glass')
    fill(0, 81, 3, 0, 82, 11, 'glass')
    fill(0, 84, 0, 20, 84, 18, floor)
    for x in (4, 10, 15): put(x, 84, 5, 'sea_lantern'); put(x, 84, 11, 'sea_lantern')
    fill(0, 85, 0, 20, 85, 18, 'glass_pane'); fill(1, 85, 1, 19, 85, 17, 'air')
    fill(8, 80, 0, 9, 81, 0, 'air')
    for x, hinge in ((8, 'left'), (9, 'right')):
        for y, half in ((80, 'lower'), (81, 'upper')): put(x, y, 0, f'{wood}_door[facing=south,half={half},hinge={hinge}]')
    # counter with an opening for the staff, the kitchen behind it
    fill(1, 80, 13, 14, 80, 13, 'smooth_quartz'); fill(2, 80, 17, 12, 80, 17, 'smoker[facing=north]')
    point('pass', 8.5, 80, 13.5, 180)
    for i, x in enumerate((5.5, 9.5, 12.5), 1): point(f'staff.{i}', x, 80, 15.5, 180)
    point('door', 8.5, 80, -3.5, 0)
    for i, x in enumerate((6, 9, 12), 1):
        fill(x, 80, 10, x, 80, 10, 'black_concrete'); put(x, 81, 10, 'sea_lantern')
        point(f'kiosk.{i}', x + .5, 80, 9.6, 0)
    put(15, 80, 10, 'barrel[facing=up]'); point('locators', 15.5, 81, 10.5, 180)
    # stairs to the roof along the east wall
    for i in range(5):
        fill(18, 80, 4 + i, 19, 80 + i, 4 + i, floor)
        fill(18, 80 + i, 4 + i, 19, 80 + i, 4 + i, 'quartz_stairs[facing=south]')
    fill(18, 84, 5, 19, 84, 7, 'air')
    fill(17, 85, 4, 17, 85, 7, 'oak_fence'); fill(18, 85, 4, 19, 85, 4, 'oak_fence')

    def table(n, x, z, y):
        put(x, y, z, 'smooth_quartz_slab[type=top]'); point(f'table.{n}', x + .5, y + 1, z + .5)
        put(x - 1, y, z, f'{wood}_stairs[facing=west]'); point(f'seat.{n}.1', x - .5, y, z + .5, -90)
        put(x + 1, y, z, f'{wood}_stairs[facing=east]'); point(f'seat.{n}.2', x + 1.5, y, z + .5, 90)

    for n, (x, z) in enumerate([(3, 3), (3, 7), (12, 3), (15, 7), (7, 5)], 1): table(n, x, z, 80)
    for n, x in enumerate((3, 12, 16), 50): table(n, x, -5, 80)
    for n, (x, z) in enumerate([(4, 4), (10, 4), (4, 12), (10, 12)], 100): table(n, x, z, 85)
    boxes[f'{rid}.inside'] = [ox, 79, oz, ox + 20, 84, oz + 18]
    boxes[f'{rid}.terrace'] = [ox - 1, 79, oz - 8, ox + 21, 83, oz - 1]
    boxes[f'{rid}.roof'] = [ox, 84, oz, ox + 20, 88, oz + 18]
    c(f'forceload remove {ox-2} {oz-9} {ox+22} {oz+20}')


restaurant('minedonalds', -30, 250, 'yellow_concrete', 'smooth_stone', 'oak')
restaurant('saorma_cosmica', -4, 250, 'purple_concrete', 'polished_andesite', 'warped')
restaurant('starbarks', 22, 250, 'green_concrete', 'polished_diorite', 'spruce')
cmds[:0] = ['forceload add -40 238 50 280', 'fill -34 79 238 46 79 241 smooth_stone']
cmds.append('forceload remove all')
out.mkdir(parents=True, exist_ok=True)
(out / 'food.json').write_text(json.dumps({'models': [], 'points': points, 'boxes': boxes}, indent=1) + '\n')
(out / 'blocks.txt').write_text('\n'.join(cmds) + '\n')
print(len(points), 'points,', len(cmds), 'commands')
