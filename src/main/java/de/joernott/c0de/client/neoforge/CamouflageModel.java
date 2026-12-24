package de.joernott.c0de.client.neoforge;

//? if neoforge && <1.21.11 {
/*import de.joernott.c0de.blockentity.Camouflaged;
import de.joernott.c0de.client.Camouflage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.common.util.TriState;

/^*
 * The model of the block states of trigger and display blocks on NeoForge before 1.21.11 (task 22.2): the quads of
 * the model of the camouflage block from the model data of the block entity, in the render types of that block and
 * with its ambient occlusion.
 ^/
public class CamouflageModel extends BakedModelWrapper<BakedModel> {
    /^* The model data of the model of the camouflage block at the position (connected textures of other mods). ^/
    private static final ModelProperty<ModelData> INNER = new ModelProperty<>();

    /^*
     * The render types of the model of the camouflage block at the position. They are part of the model data,
     * because getQuads must not ask for them: the model of the camouflage picks its variant (the rotation of grass
     * or dirt) with the next number of the random source, and the question would take that number.
     ^/
    private static final ModelProperty<ChunkRenderTypeSet> TYPES = new ModelProperty<>();

    /^* @param original the model of the block state: the block without camouflage, or the front of a display ^/
    public CamouflageModel(BakedModel original) {
        super(original);
    }

    @Override
    public List<BakedQuad> getQuads(
            BlockState state, Direction side, RandomSource random, ModelData data, RenderType type) {
        BlockState camouflage = data.get(Camouflaged.PROPERTY);
        if (state == null || camouflage == null) {
            return originalModel.getQuads(state, side, random, data, type);
        }
        Direction front = Camouflage.front(state);
        List<BakedQuad> quads = new ArrayList<>();
        // The camouflage first: its model may pick a variant with the random source, like the block itself would
        if (front == null || side != front) {
            BakedModel model = Camouflage.model(camouflage);
            ModelData inner = inner(data);
            if (type == null || types(model, camouflage, data).contains(type)) {
                for (BakedQuad quad : model.getQuads(camouflage, side, random, inner, type)) {
                    if (front == null || quad.getDirection() != front) {
                        quads.add(quad);
                    }
                }
            }
        }
        // A display keeps its front
        if (front != null && (type == null || originalModel.getRenderTypes(state, random, data).contains(type))) {
            quads.addAll(originalModel.getQuads(state, side, random, data, type));
        }
        return quads;
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        BlockState camouflage = data.get(Camouflaged.PROPERTY);
        if (camouflage == null) {
            return originalModel.getRenderTypes(state, random, data);
        }
        ChunkRenderTypeSet types = types(Camouflage.model(camouflage), camouflage, data);
        return Camouflage.front(state) == null
                ? types
                : ChunkRenderTypeSet.union(types, originalModel.getRenderTypes(state, random, data));
    }

    @Override
    public TriState useAmbientOcclusion(BlockState state, ModelData data, RenderType type) {
        BlockState camouflage = data.get(Camouflaged.PROPERTY);
        return camouflage == null
                ? originalModel.useAmbientOcclusion(state, data, type)
                : Camouflage.model(camouflage).useAmbientOcclusion(camouflage, inner(data), type);
    }

    @Override
    public TextureAtlasSprite getParticleIcon(ModelData data) {
        BlockState camouflage = data.get(Camouflaged.PROPERTY);
        return camouflage == null
                ? originalModel.getParticleIcon(data)
                : Camouflage.model(camouflage).getParticleIcon(inner(data));
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        BlockState camouflage = data.get(Camouflaged.PROPERTY);
        if (camouflage == null) {
            return originalModel.getModelData(level, pos, state, data);
        }
        BakedModel model = Camouflage.model(camouflage);
        ModelData inner = model.getModelData(level, pos, camouflage, ModelData.EMPTY);
        // The renderer picks the variant with the seed of the position
        ChunkRenderTypeSet types = model.getRenderTypes(camouflage, RandomSource.create(state.getSeed(pos)), inner);
        return data.derive().with(INNER, inner).with(TYPES, types).build();
    }

    private static ChunkRenderTypeSet types(BakedModel model, BlockState camouflage, ModelData data) {
        ChunkRenderTypeSet types = data.get(TYPES);
        // Without the model data of the position (not in a chunk): the types of any variant
        return types != null ? types : model.getRenderTypes(camouflage, RandomSource.create(0L), inner(data));
    }

    private static ModelData inner(ModelData data) {
        ModelData inner = data.get(INNER);
        return inner == null ? ModelData.EMPTY : inner;
    }
}
*///?}
