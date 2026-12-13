package ro.nibiru.core.gen.resort;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static ro.nibiru.core.gen.resort.EditBatch.*;

class EditBatchTest {
    @Test void journalPreservesSignedCoordinatesStatesAndBiome(@TempDir Path temp) throws IOException {
        var world = UUID.randomUUID();
        var batch = new EditBatch();
        batch.chunks.add(new ChunkPos(-48,-45));
        batch.chunks.add(new ChunkPos(44,49));
        var water = new Change("minecraft:air","minecraft:water[level=0]");
        batch.cells.add(new Cell(-768,78,-720,water));
        batch.cells.add(new Cell(719,78,799,water));
        batch.cells.add(new Cell(716,156,796,new Change("@minecraft:the_void","@nibiru:resort")));
        batch.cells.add(new Cell(-17,79,71,new Change("minecraft:calcite","minecraft:pink_concrete")));
        var file = temp.resolve("000000.gz");
        batch.save(file,world);
        var recovered = load(file,world);
        assertEquals(batch.cells,recovered.cells);
        assertEquals(batch.chunks,recovered.chunks);
        assertThrows(IOException.class, () -> load(file,UUID.randomUUID()));
        try (var channel = java.nio.channels.FileChannel.open(file,java.nio.file.StandardOpenOption.WRITE)) {
            channel.truncate(Files.size(file)-4);
        }
        assertThrows(IOException.class, () -> load(file,world));
    }

    @Test void preserveGamesAndOnlyRepaintPlainMasonry() {
        int[][] games = {{128,140}, {95,124}, {185,228}, {-205,-258}, {-269,-72}, {-70,-118},
                {-96,-151}, {94,72}, {110,88}, {60,100}, {78,82}, {96,43}, {111,72}, {-17,128},
                {-17,99}, {-70,82}, {192,-184}, {-287,-253}, {-45,60}, {124,-186}};
        for (int[] p : games) assertTrue(ResortPalette.ceiling(p[0],p[1]) < 79);
        assertEquals(88,ResortPalette.floor(135,76));
        assertNull(ResortPalette.replace(0,79,0,"smooth_stone_slab[type=double]"));
        assertNull(ResortPalette.replace(0,79,0,"stone"));
        assertNull(ResortPalette.replace(0,79,0,"gravel"));
        assertNull(ResortPalette.replace(0,79,0,"magenta_concrete"));
        assertNotNull(ResortPalette.replace(0,79,0,"smooth_stone"));
        assertNotEquals(ResortPalette.replace(0,79,0,"polished_tuff"),
                ResortPalette.replace(200,79,0,"polished_tuff"));
    }
}
