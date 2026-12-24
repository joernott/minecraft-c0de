package de.joernott.c0de.client;

import de.joernott.c0de.blockentity.Camouflaged;
import de.joernott.c0de.content.C0deBlocks;
import de.joernott.c0de.io.DisplayBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The camouflage of trigger and display blocks (task 22.2). The models of these blocks draw the block in the
 * camouflage slot as a part of the chunk, like any other block: with smooth light, ambient occlusion, the tint of
 * the biome and in the layer of that block. A block entity renderer would light the whole block evenly, which made
 * camouflaged blocks stand out as tiles in a wall of the same block.
 *
 * <p>The models are loader- and version-specific: {@code client/neoforge/CamouflageModel} and
 * {@code CamouflageStateModel}, {@code client/fabric/FabricCamouflageModel} and {@code FabricCamouflageStateModel}.
 */
public final class Camouflage {
    private Camouflage() {}

    /** The blocks with a camouflage slot. */
    public static Block[] blocks() {
        return new Block[] {
            C0deBlocks.TRIGGER_BLOCK.get(),
            C0deBlocks.TIMER_BLOCK.get(),
            C0deBlocks.DEBUG_TRIGGER_BLOCK.get(),
            C0deBlocks.DISPLAY_BLOCK.get()
        };
    }

    /** True for the blocks with a camouflage slot. */
    public static boolean has(Block block) {
        for (Block camouflaged : blocks()) {
            if (camouflaged == block) {
                return true;
            }
        }
        return false;
    }

    /**
     * The side of a camouflaged block that keeps its own look, or null: the front of a display, which shows the
     * screen. The camouflage has no faces on that side, so that it doesn't flicker with the front from far away.
     */
    public static Direction front(BlockState state) {
        return state.getBlock() instanceof DisplayBlock ? state.getValue(DisplayBlock.FACING) : null;
    }

    /** The model of a block state. */
    //? if >=26.1 {
    /*public static net.minecraft.client.renderer.block.dispatch.BlockStateModel model(BlockState state) {
        return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
    }
    *///?} elif >=1.21.11 {
    /*public static net.minecraft.client.renderer.block.model.BlockStateModel model(BlockState state) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
    }
    *///?} else {
    public static net.minecraft.client.resources.model.BakedModel model(BlockState state) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
    }
    //?}

    /**
     * The tint of the camouflage (grass, leaves, water): the color of the camouflage block at this position, or -1
     * (no tint).
     */
    public static int color(BlockState state, BlockAndTintGetter level, BlockPos pos, int tintIndex) {
        if (level == null || pos == null || !(level.getBlockEntity(pos) instanceof Camouflaged entity)) {
            return -1;
        }
        BlockState camouflage = entity.camouflageState();
        if (camouflage == null) {
            return -1;
        }
        //? if >=26.1 {
        /*var source = Minecraft.getInstance().getBlockColors().getTintSource(camouflage, tintIndex);
        return source == null ? -1 : source.colorInWorld(camouflage, level, pos);
        *///?} else {
        return Minecraft.getInstance().getBlockColors().getColor(camouflage, level, pos, tintIndex);
        //?}
    }

    //? if >=26.1 {
    /*/^* The number of tint indices of a camouflage that are colored. ^/
    private static final int TINTS = 8;

    /^* The tint sources of the camouflaged blocks: one per tint index of the camouflage. ^/
    public static java.util.List<net.minecraft.client.color.block.BlockTintSource> tintSources() {
        var sources = new java.util.ArrayList<net.minecraft.client.color.block.BlockTintSource>();
        for (int i = 0; i < TINTS; i++) {
            int tintIndex = i;
            sources.add(new net.minecraft.client.color.block.BlockTintSource() {
                @Override
                public int color(BlockState state) {
                    return -1;
                }

                @Override
                public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                    return Camouflage.color(state, level, pos, tintIndex);
                }
            });
        }
        return sources;
    }
    *///?}
}
