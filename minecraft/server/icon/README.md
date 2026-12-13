# NEBUNIRU server icon

[server-icon.png](server-icon.png) is the **Orbit** design, a 64×64 RGB PNG. The sunglasses and gold ring are easy to pick out at list size and match the mascot on the entrance arch and Ferris wheel.

| Orbit (selected) | Palm | Monogram |
| --- | --- | --- |
| ![Planet over the sea](variant-orbit.png) | ![Palm at sunrise](variant-palm.png) | ![Block letter N](variant-monogram.png) |
| [4× preview](preview-orbit.png) | [4× preview](preview-palm.png) | [4× preview](preview-monogram.png) |

![Mock server list with the icon at 1× and 2×](serverlist-mock.png)

**Regenerate** from the repository root with Python 3 and Pillow (tested with 12.2.0).

```sh
python3 -m pip install Pillow
python3 server/icon/make.py
```

The script draws directly at 64×64 and uses nearest-neighbour scaling for the previews. The mock uses a fictional saved name and player count.

**Install** by copying [server-icon.png](server-icon.png) into the server folder beside `server.properties`, keeping the filename `server-icon.png`. Restart the server and refresh the multiplayer list.
