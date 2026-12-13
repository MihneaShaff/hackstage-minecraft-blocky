"""Group the Probe output by state schema and face data. Default values sort first."""
import itertools
import re
from collections import defaultdict

blocks = defaultdict(dict)
defaults = {}
groups = defaultdict(list)
for line in open("faces"):
    star, block, props, mask = re.fullmatch(r"(\*?)Block\{minecraft:(\w+)\}(?:\[(.*)\])? (\d+)\n", line).groups()
    key = tuple(p.split("=")[1] for p in props.split(",")) if props else ()
    blocks[block][key] = mask
    if star:
        defaults[block] = dict(p.split("=") for p in props.split(",")) if props else {}

for name, states in blocks.items():
    columns = []
    schema = []
    for i, (prop, default) in enumerate(defaults[name].items()):
        options = [default] + sorted({k[i] for k in states} - {default})
        columns.append(options)
        schema.append(prop + "=" + ",".join(options))
    masks = [states[k] for k in itertools.product(*columns)]
    if len(set(masks)) == 1:
        masks = masks[:1]
    groups[";".join(schema), ",".join(masks)].append(name)
for (schema, masks), names in groups.items():
    print(",".join(names), schema, masks, sep="|")
