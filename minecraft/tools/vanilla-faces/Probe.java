import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.shapes.VoxelShape;
import java.util.*;
import java.io.*;
public class Probe {
    static Object field(String name) throws Exception {
        var f = WallBlock.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(null);
    }
    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var covered = WallBlock.class.getDeclaredMethod("isCovered", VoxelShape.class, VoxelShape.class);
        covered.setAccessible(true);
        var arms = (Map<?, ?>) field("TEST_SHAPES_WALL");
        var post = field("TEST_SHAPE_POST");
        var level = EmptyBlockGetter.INSTANCE;
        var origin = BlockPos.ZERO;
        var directions = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.UP, Direction.DOWN);
        try (var out = new PrintWriter("faces")) {
            for (var b : BuiltInRegistries.BLOCK) {
                for (var state : b.getStateDefinition().getPossibleStates()) {
                    int flags = 0;
                    var collision = state.getCollisionShape(level, origin);
                    var down = collision.getFaceShape(Direction.DOWN);
                    for (int i = 0; i < directions.size(); i++) {
                        var face = directions.get(i);
                        if (state.isFaceSturdy(level, origin, face)) flags |= 1 << i;
                        if (i < 4 && (boolean)covered.invoke(null, down, arms.get(face))) flags |= 64 << i;
                        if (i >= 4 && state.isFaceSturdy(level, origin, face, SupportType.CENTER)) flags |= 2048 << (i-4);
                    }
                    if ((boolean)covered.invoke(null, down, post)) flags |= 1024;
                    if (collision.isEmpty()) flags |= 8192;
                    out.println((state == b.defaultBlockState() ? "*" : "") + state + " " + flags);
                }
            }
        }
    }
}
