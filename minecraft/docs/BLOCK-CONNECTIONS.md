# Connecting panes, bars, fences and walls

The site generator and every overlay write blocks without block updates. This is fast and keeps neighbours untouched, but glass panes, iron bars, fences and walls keep the state they were written with. Next to each other they stand as lone posts with gaps between them, at padel, basketball and many other places.

**`/ne blocks connect`** (admin) goes through the whole site: the same chunks as the biome paint, Y 60..200, only chunks that already exist. It sets each side of these blocks the way vanilla does when a player places them:
- panes and bars join panes, bars, walls and full block faces;
- fences join fences of the same kind (wooden or nether brick), fence gates turned the right way, and full faces;
- walls join walls, panes, bars, gates and full faces, get a post where they are not a straight line, and are tall under a solid block.

It never connects to leaves, barriers, pumpkins, melons or shulker boxes. It changes nothing else. `/ne blocks status` shows progress.

Run it again after an overlay build or restore that adds such blocks (`/ne sports build`, `/ne stage build`, ...). Restoring an overlay brings back the exact old states of its own blocks.