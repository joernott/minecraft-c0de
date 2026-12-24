package de.joernott.c0de.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A block entity with a camouflage slot (trigger blocks and display blocks): its block looks like the block in the
 * slot. The model of the block draws that block as a part of the chunk (client/Camouflage, task 22.2), so it is lit,
 * shaded and tinted like the same block next to it. The block entity hands the camouflage to the model: as model
 * data on NeoForge, as render data on Fabric.
 *
 * <p>Two block states follow the camouflage: {@link #CAMOUFLAGED}, and {@link #OPAQUE} if the camouflage is an
 * opaque full block. An opaque block hides the faces of its neighbors and blocks light like its camouflage does;
 * without it, light would shine through a camouflaged block in a wall.
 */
public interface Camouflaged {
    /** True if a block in the camouflage slot is shown instead of the block. */
    BooleanProperty CAMOUFLAGED = BooleanProperty.create("camouflaged");

    /** True if the camouflage is an opaque full block (stone, not glass or leaves). */
    BooleanProperty OPAQUE = BooleanProperty.create("opaque");

    /** The block state shown instead of the block, or null. */
    BlockState camouflageState();

    /** True if a camouflage is an opaque full block. */
    static boolean isOpaque(BlockState camouflage) {
        if (camouflage == null) {
            return false;
        }
        //? if >=1.21.2 {
        /*return camouflage.isSolidRender();
        *///?} else {
        return camouflage.isSolidRender(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        //?}
    }

    /** What a block with a camouflage slot hides behind it: everything with an opaque camouflage, else nothing. */
    static VoxelShape occlusionShape(BlockState state) {
        return state.getValue(OPAQUE) ? Shapes.block() : Shapes.empty();
    }

    /**
     * Sets the block states that follow the camouflage, if they differ (server only): after the camouflage has
     * changed, and for blocks that were saved before the mod had the state {@code opaque} ({@link CamouflageSync}).
     */
    static void sync(BlockEntity entity) {
        Level level = entity.getLevel();
        BlockState state = entity.getBlockState();
        if (level == null
                || level.isClientSide()
                || !(entity instanceof Camouflaged camouflaged)
                || !state.hasProperty(OPAQUE)) {
            return;
        }
        BlockState shown = shown(state, camouflaged.camouflageState());
        if (shown != state) {
            level.setBlock(entity.getBlockPos(), shown, Block.UPDATE_ALL);
        }
    }

    /** The state of a block with this camouflage (null: none). */
    static BlockState shown(BlockState state, BlockState camouflage) {
        return state.setValue(CAMOUFLAGED, camouflage != null).setValue(OPAQUE, isOpaque(camouflage));
    }

    /**
     * How much the block at a position darkens the corners of its neighbors (ambient occlusion): like its
     * camouflage, e.g. not at all for glass.
     *
     * @param own the value of the block without camouflage
     */
    static float shadeBrightness(BlockGetter level, BlockPos pos, float own) {
        BlockState camouflage = at(level, pos);
        return camouflage == null ? own : camouflage.getShadeBrightness(level, pos);
    }

    /**
     * Whether the block at a position blocks the view, which decides how the corners of its neighbors are shaded:
     * like its camouflage (leaves and glass don't).
     *
     * @param own the value of the block without camouflage
     */
    //? if >=26.3 {
    /*static boolean viewBlocking(
            BlockState state, BlockGetter level, BlockPos pos, net.minecraft.world.phys.AABB box, boolean own) {
        BlockState camouflage = state.getValue(CAMOUFLAGED) ? at(level, pos) : null;
        return camouflage == null ? own : camouflage.isViewBlocking(level, pos, box);
    }
    *///?} else {
    static boolean viewBlocking(BlockState state, BlockGetter level, BlockPos pos, boolean own) {
        BlockState camouflage = state.getValue(CAMOUFLAGED) ? at(level, pos) : null;
        return camouflage == null ? own : camouflage.isViewBlocking(level, pos);
    }
    //?}

    /** The camouflage of the block at a position, or null. */
    private static BlockState at(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof Camouflaged entity ? entity.camouflageState() : null;
    }

    //? if neoforge {
    /*/^* The camouflage in the model data of the block entity. ^/
    net.neoforged.neoforge.client.model.data.ModelProperty<BlockState> PROPERTY =
            new net.neoforged.neoforge.client.model.data.ModelProperty<>();

    /^* The model data of a block entity with this camouflage (null: none). ^/
    static net.neoforged.neoforge.client.model.data.ModelData modelData(BlockState camouflage) {
        return camouflage == null
                ? net.neoforged.neoforge.client.model.data.ModelData.EMPTY
                : net.neoforged.neoforge.client.model.data.ModelData.builder()
                        .with(PROPERTY, camouflage)
                        .build();
    }
    *///?}
}
