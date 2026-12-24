package de.joernott.c0de.blockentity;

import de.joernott.c0de.platform.Platform;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Corrects the block states of camouflaged blocks whose states don't match their camouflage (task 22.2): blocks
 * that were saved before the mod had the state {@code opaque}, and blocks from structures or commands. A block
 * entity notes itself when it is added to a level and its state is wrong; the state is set at the end of the server
 * tick, because blocks can't be changed while their chunk is loading. Blocks whose states are right cost nothing.
 */
public final class CamouflageSync {
    private static final Set<BlockEntity> WRONG = ConcurrentHashMap.newKeySet();

    private CamouflageSync() {}

    /** Registers the correction at the end of every server tick. Called once when the mod is initialized. */
    public static void register() {
        Platform.INSTANCE.onServerTickEnd(CamouflageSync::tick);
    }

    /** Called by the block entities with a camouflage slot when they are added to a level. */
    public static void loaded(BlockEntity entity, Level level) {
        if (level == null || level.isClientSide() || !(entity instanceof Camouflaged camouflaged)) {
            return;
        }
        var state = entity.getBlockState();
        if (state.hasProperty(Camouflaged.OPAQUE)
                && Camouflaged.shown(state, camouflaged.camouflageState()) != state) {
            WRONG.add(entity);
        }
    }

    private static void tick(MinecraftServer server) {
        if (WRONG.isEmpty()) {
            return;
        }
        List<BlockEntity> entities = List.copyOf(WRONG);
        WRONG.clear();
        for (BlockEntity entity : entities) {
            if (!entity.isRemoved()) {
                Camouflaged.sync(entity);
            }
        }
    }
}
