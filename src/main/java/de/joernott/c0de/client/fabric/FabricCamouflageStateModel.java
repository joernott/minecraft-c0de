package de.joernott.c0de.client.fabric;

//? if fabric && >=26.1 {
/*import de.joernott.c0de.client.Camouflage;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/^*
 * The model of the block states of trigger and display blocks on Fabric since 26.1 (task 22.2): the quads of the
 * model of the camouflage block from the render data of the block entity, emitted with the Fabric Renderer API. Each
 * quad names its layer itself.
 ^/
public class FabricCamouflageStateModel implements BlockStateModel {
    private final BlockStateModel original;

    /^* @param original the model of the block state: the block without camouflage, or the front of a display ^/
    public FabricCamouflageStateModel(BlockStateModel original) {
        this.original = original;
    }

    private static BlockState camouflage(BlockAndTintGetter level, BlockPos pos) {
        return level.getBlockEntityRenderData(pos) instanceof BlockState shown ? shown : null;
    }

    @Override
    public void emitQuads(
            QuadEmitter emitter,
            BlockAndTintGetter level,
            BlockPos pos,
            BlockState state,
            RandomSource random,
            Predicate<Direction> cullTest) {
        BlockState camouflage = camouflage(level, pos);
        Direction front = Camouflage.front(state);
        // The camouflage first: its model may pick a variant with the random source, like the block itself would
        if (camouflage != null) {
            emitter.pushTransform(
                    quad -> front == null || (quad.cullFace() != front && quad.nominalFace() != front));
            Camouflage.model(camouflage).emitQuads(emitter, level, pos, camouflage, random, cullTest);
            emitter.popTransform();
        }
        // A display keeps its front
        if (camouflage == null || front != null) {
            original.emitQuads(emitter, level, pos, state, random, cullTest);
        }
    }

    @Override
    public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        BlockState camouflage = camouflage(level, pos);
        return camouflage == null
                ? original.particleMaterial(level, pos, state)
                : Camouflage.model(camouflage).particleMaterial(level, pos, camouflage);
    }

    @Override
    public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        BlockState camouflage = camouflage(level, pos);
        if (camouflage == null) {
            return original.materialFlags(level, pos, state, random);
        }
        int flags = Camouflage.model(camouflage).materialFlags(level, pos, camouflage, random);
        return Camouflage.front(state) == null ? flags : flags | original.materialFlags(level, pos, state, random);
    }

    /^* Without the Fabric renderer: the block without camouflage. ^/
    @Override
    public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
        original.collectParts(random, parts);
    }

    @Override
    public Material.Baked particleMaterial() {
        return original.particleMaterial();
    }

    @Override
    public int materialFlags() {
        return original.materialFlags();
    }
}
*///?} elif fabric && >=1.21.11 {
/*import de.joernott.c0de.client.Camouflage;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/^*
 * The model of the block states of trigger and display blocks on Fabric since 1.21.11 (task 22.2): the quads of the
 * model of the camouflage block from the render data of the block entity, emitted with the Fabric Renderer API. The
 * camouflage is drawn in the layer of its block, not in the layer of the trigger or display block.
 ^/
public class FabricCamouflageStateModel implements BlockStateModel {
    private final BlockStateModel original;

    /^* @param original the model of the block state: the block without camouflage, or the front of a display ^/
    public FabricCamouflageStateModel(BlockStateModel original) {
        this.original = original;
    }

    private static BlockState camouflage(BlockAndTintGetter level, BlockPos pos) {
        return level.getBlockEntityRenderData(pos) instanceof BlockState shown ? shown : null;
    }

    @Override
    public void emitQuads(
            QuadEmitter emitter,
            BlockAndTintGetter level,
            BlockPos pos,
            BlockState state,
            RandomSource random,
            Predicate<Direction> cullTest) {
        BlockState camouflage = camouflage(level, pos);
        Direction front = Camouflage.front(state);
        // The camouflage first: its model may pick a variant with the random source, like the block itself would
        if (camouflage != null) {
            ChunkSectionLayer layer = ItemBlockRenderTypes.getChunkRenderType(camouflage);
            emitter.pushTransform(quad -> {
                if (front != null && (quad.cullFace() == front || quad.nominalFace() == front)) {
                    return false;
                }
                if (quad.renderLayer() == null) {
                    quad.renderLayer(layer);
                }
                return true;
            });
            Camouflage.model(camouflage).emitQuads(emitter, level, pos, camouflage, random, cullTest);
            emitter.popTransform();
        }
        // A display keeps its front
        if (camouflage == null || front != null) {
            original.emitQuads(emitter, level, pos, state, random, cullTest);
        }
    }

    @Override
    public TextureAtlasSprite particleSprite(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        BlockState camouflage = camouflage(level, pos);
        return camouflage == null
                ? original.particleSprite(level, pos, state)
                : Camouflage.model(camouflage).particleSprite(level, pos, camouflage);
    }

    /^* Without the Fabric renderer: the block without camouflage. ^/
    @Override
    public void collectParts(RandomSource random, List<BlockModelPart> parts) {
        original.collectParts(random, parts);
    }

    @Override
    public TextureAtlasSprite particleIcon() {
        return original.particleIcon();
    }
}
*///?}
