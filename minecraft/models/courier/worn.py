"""The backpack as people wear it: courier_backpack.bbmodel moved so its origin is the floor between the wearer's feet.

    python3 models/courier/worn.py

BetterModel hangs a model on a player by the player's feet, so the delivery game uses this copy. Run it again after
every change to the backpack.
"""
import json
from pathlib import Path

HERE = Path(__file__).resolve().parent
UP, BEHIND = 9, 9          # sixteenths: the box hangs at the shoulders, its front 1 clear of the back

model = json.loads((HERE / "courier_backpack.bbmodel").read_text())


def move(point):
    return [point[0], point[1] + UP, point[2] + BEHIND]


for cube in model["elements"]:
    for key in ("from", "to", "origin"):
        if key in cube:
            cube[key] = move(cube[key])
for bone in model.get("groups", []):
    bone["name"] = "courier_backpack_worn"
model["name"] = model["model_identifier"] = "courier_backpack_worn"
(HERE / "courier_backpack_worn.bbmodel").write_text(json.dumps(model, separators=(",", ":")))
print("courier_backpack_worn", len(model["elements"]), "cubes")
