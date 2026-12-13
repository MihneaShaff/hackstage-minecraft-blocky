package ro.nibiru.events.venue;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Barrel;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import ro.nibiru.events.venue.VenuePlan.Pos;

/**
 * One venue's block edit with its own backup ({@code data/venues/<id>.gz}). A build samples every planned
 * position first, saves the backup, then writes; a restore writes the backup back and deletes it. The
 * {@code <id>.live} marker exists only after a complete build. Edits run in batches on the main thread.
 */
final class VenueOverlay {
    private final Path backup, complete;
    private final World world;
    private final Map<String, BlockData> palette = new HashMap<>();
    private final Map<Pos,String> before = new LinkedHashMap<>();
    private Iterator<Map.Entry<Pos,String>> cursor;
    private VenuePlan plan;
    private final String id;
    private final VenueService service;
    private boolean sampling, restoring;
    /** Chunks held loaded while an edit runs, so a build far from players does not crawl one block per tick. */
    private final Set<Long> held = new HashSet<>();
    boolean active;
    String error;

    VenueOverlay(World world, Path dir, String id, VenueService service) {
        this.service=service;
        this.id=id;
        this.world = world;
        backup = dir.resolve(id + ".gz");
        complete = dir.resolve(id + ".live");
        try {
            if (Files.exists(complete)) {
                plan=service.plan(id);
                var saved=read().keySet();
                boolean matches = plan.market==null ? saved.equals(plan.blocks.keySet()) : plan.blocks.keySet().containsAll(saved);
                if (!matches) throw new IOException("Planul s-a schimbat: fa restore, apoi build");
                if (plan.market!=null) signs(true);
                active = true;
            }
        } catch (Exception ex) { error = ex.toString(); }
    }

    boolean busy() { return cursor != null; }

    String status() {
        if (busy()) return sampling ? "Salvare..." : restoring ? "Restaurare..." : "Constructie...";
        String state = active ? "activ" : Files.exists(backup) ? "foloseste restore" : "inactiv";
        return error == null ? state : "<red>" + ro.nibiru.events.util.Text.escape(error) + "</red> - " + state;
    }

    void begin(String name, boolean restore) throws Exception {
        if (busy()) throw new IOException("Editare in curs");
        if (restore != Files.exists(backup)) throw new IOException(restore ? "Lipseste copia" : "Foloseste restore");
        plan = restore ? new VenuePlan(name) : service.plan(name);
        var changes = restore ? read() : plan.blocks;
        for (String id : new HashSet<>(changes.values())) palette.put(id,Bukkit.createBlockData(id));
        if (restore) Files.deleteIfExists(complete);
        active = false;
        restoring = restore;
        sampling = true;
        cursor = changes.entrySet().iterator();
        error = null;
        var owner = Bukkit.getPluginManager().getPlugin("NibiruEvents");
        if (owner != null) {
            for (Pos p : changes.keySet()) {
                long key = ((long) (p.x() >> 4) << 32) | ((p.z() >> 4) & 0xffffffffL);
                if (held.add(key)) world.addPluginChunkTicket(p.x() >> 4, p.z() >> 4, owner);
            }
        }
    }

    VenuePlan layout() { return plan; }

    private void signs(boolean hide) throws IOException {
        int i=0;
        for (var sign:plan.market.signs) {
            var file=backup.resolveSibling("market-signs").resolve((i++)+".txt");
            new ro.nibiru.events.stage.SiteTitle(file,sign.x(),sign.y(),sign.z(),sign.text()).sync(world,hide);
        }
    }

    void release() {
        var owner = Bukkit.getPluginManager().getPlugin("NibiruEvents");
        if (owner != null) {
            for (long key : held) world.removePluginChunkTicket((int) (key >> 32), (int) key, owner);
        }
        held.clear();
    }

    // Only the specific generator fixtures, never a generic exception for empty containers.
    private boolean emptyFixture(Block block, TileState tile) {
        if (plan.market==null || !tile.getPersistentDataContainer().isEmpty()) return false;
        var pos=new Pos(block.getX(),block.getY(),block.getZ());
        if (!plan.market.expected.getOrDefault(pos,Set.of()).contains(block.getType().getKey().getKey())) return false;
        if (tile instanceof org.bukkit.block.Beehive hive) return hive.getEntityCount()==0 && hive.getFlower()==null;
        if (tile instanceof org.bukkit.block.Campfire fire) {
            for (int i=0;i<fire.getSize();i++) {
                var item=fire.getItem(i);
                if ((item!=null && !item.getType().isAir()) || fire.isCookingDisabled(i)) return false;
            }
            return true;
        }
        if (tile instanceof org.bukkit.block.Container c && c.customName()==null && !c.isLocked()
                && (!(c instanceof org.bukkit.loot.Lootable loot) || loot.getLootTable()==null)
                && c.getInventory().isEmpty() && c.getInventory().getViewers().isEmpty()) {
            return c instanceof Barrel || c instanceof org.bukkit.block.Smoker smoker
                    && smoker.getCookTime()==0 && smoker.getBurnTime()==0 && smoker.getRecipesUsed().isEmpty();
        }
        return false;
    }

    private void checkSite(Block b, Pos p) throws IOException {
        if (plan.market!=null && p.y()==79 && !plan.market.expected.containsKey(p) && !b.getType().isSolid())
            throw new IOException("Lipseste solul "+p);
        if (id.equals("fences")) {
            if (!b.getType().isAir() && !Set.of("fern","leaf_litter","short_grass").contains(b.getType().getKey().getKey()))
                throw new IOException("Obstacol "+p);
            if (!plan.blocks.containsKey(new Pos(p.x(),p.y()-1,p.z())) && !b.getRelative(0,-1,0).getType().isSolid())
                throw new IOException("Lipseste solul "+p);
        }
    }

    // Sample after filtering: only cells scheduled for removal can make room for a model.
    private void checkMarket() throws IOException {
        for (var piece : plan.pieces) {
            int x=(int)Math.floor(piece.x()), z=(int)Math.floor(piece.z());
            for (int i=x-2;i<=x+2;i++) for (int j=z-2;j<=z+2;j++) {
                if (!world.getBlockAt(i,79,j).getType().isSolid())
                    throw new IOException("Lipseste solul "+i+" "+j);
                for (int y=80;y<=84;y++) {
                    var p=new Pos(i,y,j);
                    if (!"air".equals(plan.blocks.get(p)) && !world.getBlockAt(i,y,j).isPassable())
                        throw new IOException("Obstacol "+p);
                }
            }
        }
    }

    private void protect(Block block) throws IOException {
        if (block.getType().isAir() || !(block.getState(false) instanceof TileState tile)) return;
        int x = block.getX();
        if (emptyFixture(block,tile)) return;
        if (id.equals("vip") && tile instanceof Barrel barrel && (x == -86 || x == 52) && block.getY()==85
                && block.getZ()>=88 && block.getZ()<=102 && barrel.getLootTable()==null
                && barrel.getInventory().isEmpty() && barrel.customName()==null && !barrel.isLocked()
                && barrel.getPersistentDataContainer().isEmpty()) return;
        throw new IOException("Bloc protejat " + block.getLocation().toVector());
    }

    void tick() {
        if (!busy()) return;
        try {
            for (int i=0; i<2048 && cursor.hasNext(); i++) {
                var cell=cursor.next();
                var p=cell.getKey();
                boolean cold = !world.isChunkLoaded(p.x()>>4,p.z()>>4);
                Block b=world.getBlockAt(p.x(),p.y(),p.z());
                if (sampling && !restoring) {
                    checkSite(b,p);
                    if (plan.market!=null && plan.market.expected.containsKey(p)
                            && !plan.market.expected.get(p).contains(b.getType().getKey().getKey())) {
                        // Later site passes (e.g. parasols) own these cells.
                        cursor.remove();
                        continue;
                    }
                }
                protect(b);
                if (sampling) {
                    if (!restoring) before.put(p,b.getBlockData().getAsString());
                    else before.put(p,cell.getValue());
                } else {
                    if (!restoring && !before.get(p).equals(b.getBlockData().getAsString()))
                        throw new IOException("Bloc schimbat in timpul editarii " + p);
                    BlockData data = palette.get(cell.getValue());
                    boolean keep = !restoring && plan.onlyOver.contains(p) && !VenuePlan.sandy(before.get(p));
                    if (!keep && !b.getBlockData().equals(data)) b.setBlockData(data,false);
                }
                if (cold) break;
            }
            if (cursor.hasNext()) return;
            if (sampling) {
                if (!restoring) {
                    if (before.isEmpty()) throw new IOException("Plan gol");
                    if (plan.market!=null) checkMarket();
                    save();
                    if (plan.market!=null) signs(true);
                }
                cursor=(restoring ? before : plan.blocks).entrySet().iterator();
                sampling=false;
                return;
            }
            if (restoring) {
                if (plan.market!=null) signs(false);
                Files.delete(backup);
            }
            else Files.createFile(complete);
            active=!restoring;
        } catch (Exception ex) {
            error=ex.toString();
            Bukkit.getLogger().warning(backup + " " + error);
        }
        before.clear();
        cursor=null;
        if (!active) plan=null;
        release();
    }

    private void save() throws IOException {
        Files.createDirectories(backup.getParent());
        Path tmp=Files.createTempFile(backup.getParent(),"venue",".tmp");
        try {
            try (var out=new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(tmp))))) {
                out.writeUTF("NEV1/" + world.getUID());
                out.writeInt(before.size());
                for (var entry : before.entrySet()) {
                    Pos p=entry.getKey();
                    out.writeInt(p.x());
                    out.writeInt(p.y());
                    out.writeInt(p.z());
                    out.writeUTF(entry.getValue());
                }
            }
            Files.move(tmp,backup);
        } finally { Files.deleteIfExists(tmp); }
    }

    private Map<Pos,String> read() throws IOException {
        var result=new LinkedHashMap<Pos,String>();
        try (var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(backup))))) {
            if (!in.readUTF().equals("NEV1/" + world.getUID())) throw new IOException("Copia e din alta lume");
            int n=in.readInt();
            if (n<1 || n>200000) throw new IOException("Dimensiune invalida");
            for (int i=0;i<n;i++) result.put(new Pos(in.readInt(),in.readInt(),in.readInt()),in.readUTF());
            if (result.size()!=n || in.read()!=-1) throw new IOException("Copie invalida");
            if ((id.equals("market") || id.equals("fences")) && result.keySet().stream().anyMatch(FencePlan::inGarden))
                throw new IOException("Copie in zona rezervata");
        }
        return result;
    }
}
