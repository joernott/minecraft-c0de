package de.joernott.c0de.client.neoforge;

//? if neoforge && >=26.1 {
/*import de.joernott.c0de.blockentity.Camouflaged;
import de.joernott.c0de.client.Camouflage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;

/^*
 * The model of the block states of trigger and display blocks on NeoForge since 26.1 (task 22.2): the parts of the
 * model of the camouflage block from the model data of the block entity. Each quad names its layer itself.
 ^/
public class CamouflageStateModel implements DynamicBlockStateModel {
    private final BlockStateModel original;

    /^* @param original the model of the block state: the block without camouflage, or the front of a display ^/
    public CamouflageStateModel(BlockStateModel original) {
        this.original = original;
    }

    private static BlockState camouflage(BlockAndTintGetter level, BlockPos pos) {
        return level.getModelData(pos).get(Camouflaged.PROPERTY);
    }

    @Override
    public void collectParts(
            BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        BlockState camouflage = camouflage(level, pos);
        Direction front = Camouflage.front(state);
        // The camouflage first: its model may pick a variant with the random source, like the block itself would
        if (camouflage != null) {
            if (front == null) {
                Camouflage.model(camouflage).collectParts(level, pos, camouflage, random, parts);
            } else {
                List<BlockStateModelPart> shown = new ArrayList<>();
                Camouflage.model(camouflage).collectParts(level, pos, camouflage, random, shown);
                shown.forEach(part -> parts.add(new Part(part, front)));
            }
        }
        // A display keeps its front
        if (camouflage == null || front != null) {
            original.collectParts(level, pos, state, random, parts);
        }
    }

    @Override
    public Material.Baked particleMaterial() {
        return original.particleMaterial();
    }

    @Override
    public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        BlockState camouflage = camouflage(level, pos);
        return camouflage == null
                ? original.particleMaterial(level, pos, state)
                : Camouflage.model(camouflage).particleMaterial(level, pos, camouflage);
    }

    @Override
    public int materialFlags() {
        return original.materialFlags();
    }

    @Override
    public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        BlockState camouflage = camouflage(level, pos);
        if (camouflage == null) {
            return original.materialFlags(level, pos, state);
        }
        int flags = Camouflage.model(camouflage).materialFlags(level, pos, camouflage);
        return Camouflage.front(state) == null ? flags : flags | original.materialFlags(level, pos, state);
    }

    /^* A part of the model of the camouflage without its faces on the front of a display. ^/
    private record Part(BlockStateModelPart part, Direction front) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(Direction side) {
            if (side == front) {
                return List.of();
            }
            List<BakedQuad> quads = part.getQuads(side);
            return side != null ? quads : quads.stream().filter(quad -> quad.direction() != front).toList();
        }

        @Override
        public boolean useAmbientOcclusion() {
            return part.useAmbientOcclusion();
        }

        @Override
        public Material.Baked particleMaterial() {
            return part.particleMaterial();
        }

        @Override
        public int materialFlags() {
            return part.materialFlags();
        }
    }
}
*///?} elif neoforge && >=1.21.11 {
/*import de.joernott.c0de.blockentity.Camouflaged;
import de.joernott.c0de.client.Camouflage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;

/^*
 * The model of the block states of trigger and display blocks on NeoForge since 1.21.11 (task 22.2): the parts of the
 * model of the camouflage block from the model data of the block entity, in the layer of that block.
 ^/
public class CamouflageStateModel implements DynamicBlockStateModel {
    private final BlockStateModel original;

    /^* @param original the model of the block state: the block without camouflage, or the front of a display ^/
    public CamouflageStateModel(BlockStateModel original) {
        this.original = original;
    }

    private static BlockState camouflage(BlockAndTintGetter level, BlockPos pos) {
        return level.getModelData(pos).get(Camouflaged.PROPERTY);
    }

    @Override
    public void collectParts(
            BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockModelPart> parts) {
        BlockState camouflage = camouflage(level, pos);
        Direction front = Camouflage.front(state);
        // The camouflage first: its model may pick a variant with the random source, like the block itself would
        if (camouflage != null) {
            List<BlockModelPart> shown = new ArrayList<>();
            Camouflage.model(camouflage).collectParts(level, pos, camouflage, random, shown);
            shown.forEach(part -> parts.add(new Part(part, camouflage, front)));
        }
        // A display keeps its front
        if (camouflage == null || front != null) {
            original.collectParts(level, pos, state, random, parts);
        }
    }

    @Override
    public TextureAtlasSprite particleIcon() {
        return original.particleIcon();
    }

    @Override
    public TextureAtlasSprite particleIcon(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        BlockState camouflage = camouflage(level, pos);
        return camouflage == null
                ? original.particleIcon(level, pos, state)
                : Camouflage.model(camouflage).particleIcon(level, pos, camouflage);
    }

    /^*
     * A part of the model of the camouflage: in the layer of the camouflage block, and without its faces on the
     * front of a display.
     ^/
    private record Part(BlockModelPart part, BlockState camouflage, Direction front) implements BlockModelPart {
        @Override
        public List<BakedQuad> getQuads(Direction side) {
            if (front == null) {
                return part.getQuads(side);
            }
            if (side == front) {
                return List.of();
            }
            List<BakedQuad> quads = part.getQuads(side);
            return side != null ? quads : quads.stream().filter(quad -> quad.direction() != front).toList();
        }

        @Override
        public boolean useAmbientOcclusion() {
            return part.useAmbientOcclusion();
        }

        @Override
        public TextureAtlasSprite particleIcon() {
            return part.particleIcon();
        }

        @Override
        public ChunkSectionLayer getRenderType(BlockState state) {
            return part.getRenderType(camouflage);
        }
    }
}
*///?}
