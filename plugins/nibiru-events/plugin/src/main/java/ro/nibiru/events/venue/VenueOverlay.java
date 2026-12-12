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
    private boolean sampling, restoring;
    /** Chunks held loaded while an edit runs, so a build far from players does not crawl one block per tick. */
    private final Set<Long> held = new HashSet<>();
    boolean active;
    String error;

    VenueOverlay(World world, Path dir, String id) {
        this.world = world;
        backup = dir.resolve(id + ".gz");
        complete = dir.resolve(id + ".live");
        try {
            if (Files.exists(complete)) {
                if (!read().keySet().equals(new VenuePlan(id).blocks.keySet())) throw new IOException("Planul s-a schimbat: fa restore, apoi build");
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

    void begin(String name, boolean restore) throws IOException {
        if (busy()) throw new IOException("Editare in curs");
        if (restore != Files.exists(backup)) throw new IOException(restore ? "Lipseste copia" : "Foloseste restore");
        plan = new VenuePlan(name);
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

    private void release() {
        var owner = Bukkit.getPluginManager().getPlugin("NibiruEvents");
        if (owner != null) {
            for (long key : held) world.removePluginChunkTicket((int) (key >> 32), (int) key, owner);
        }
        held.clear();
    }

    /** Never overwrite a block with an inventory or data, except the empty bar barrels of ey's old VIP decks. */
    private void protect(Block block) throws IOException {
        if (block.getType().isAir() || !(block.getState(false) instanceof TileState tile)) return;
        int x = block.getX();
        if (tile instanceof Barrel barrel && (x == -86 || x == 52) && block.getY()==85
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
                if (!restoring) save();
                cursor=(restoring ? before : plan.blocks).entrySet().iterator();
                sampling=false;
                return;
            }
            if (restoring) Files.delete(backup);
            else Files.createFile(complete);
            active=!restoring;
        } catch (Exception ex) {
            error=ex.toString();
            Bukkit.getLogger().warning(backup + " " + error);
        }
        before.clear();
        cursor=null;
        plan=null;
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
        }
        return result;
    }
}
