"""Render representative pieces at player scale and inventory the saved model pack."""
from make import HERE, IMG, LAY, Image, json, np, load
from art import CARDS, PACK

layout=json.loads((LAY/"skate.json").read_text())
instances=[entry["id"] for entry in layout["models"]]
pack={f.stem:load(f) for f in sorted(HERE.glob("skate_*.bbmodel"))}
lines=["# Skatepark kit", "", "Run `python3 models/skate/make.py --build` and then follow the [survey and installation guide](../../docs/SKATEPARK-BUILD.md). Generate this catalogue with `python3 models/skate/preview.py`.", "",
       "The layout supplies world anchors at yaw 180. Equipment origins are at the base. Decks point towards local -Z with the wheel contact at Y 0 and grip at Y 0.25. Play `roll` to spin both trucks. Dimensions below include the rotated corners of the visible faces.", "",
       "| Model | X × Y × Z (m) | Cubes | Bones | Placed | Animation |",
       "|---|---|---:|---:|---:|---|"]
for name,m in pack.items():
    assert not m.lint()
    _,tex=m._atlas()
    xyz=np.concatenate([q[0] for q in m._quads(tex,None,0)])
    dims=" × ".join("%.3f"%v for v in np.ptp(xyz,axis=0)/16)
    lines.append(f"| `{name}` | {dims} | {m.cube_count()} | {len(m.bones)} | {instances.count(name)} | {', '.join(m.animations)} |")
    if name.startswith("skate_board"):
        assert Image.open(CARDS/(name+".png")).size==(48,48)
        assert set(m.bones)=={"deck","front","rear"} and "roll" in m.animations
    if name.startswith("skate_board") or name in {"skate_trophy","skate_pads","skate_helmet"}:
        ref=json.loads((PACK/"items/skate"/(name+".json")).read_text())["model"]["model"]
        model=json.loads((PACK/"models"/(ref.split(":")[1]+".json")).read_text())
        assert len(model["elements"])==m.cube_count()
        assert (PACK/"textures"/(model["textures"]["deck"].split(":")[1]+".png")).is_file()
print(len(pack),"models,",len(instances),"placements,",sum(len(pack[k].bones) for k in instances),"static bones,",sum(pack[k].cube_count() for k in instances),"placed cubes")
(HERE/"README.md").write_text("\n".join(lines)+"\n")
preview=HERE/"preview"
preview.mkdir(exist_ok=True)
for name,yaw,pitch in [("drop",55,20),("vert",-40,25),("val",12,5),("board",60,-40),("kink",62,10),("rack",180,5)]:
    pack["skate_"+name].render(preview/(name+".png"),yaw=yaw,pitch=pitch,size=560,player=name!="board")
