package de.joernott.c0de.client.fabric;

//? if fabric && <1.21.11 {
import de.joernott.c0de.client.Camouflage;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.MaterialFinder;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The model of the block states of trigger and display blocks on Fabric before 1.21.11 (task 22.2): the quads of the
 * model of the camouflage block from the render data of the block entity, emitted with the Fabric Renderer API. The
 * camouflage is drawn in the layer of its block, not in the layer of the trigger or display block.
 */
public class FabricCamouflageModel extends ForwardingBakedModel {
    /** @param original the model of the block state: the block without camouflage, or the front of a display */
    public FabricCamouflageModel(BakedModel original) {
        this.wrapped = original;
    }

    @Override
    public boolean isVanillaAdapter() {
        return false;
    }

    @Override
    public void emitBlockQuads(
            BlockAndTintGetter level,
            BlockState state,
            BlockPos pos,
            Supplier<RandomSource> random,
            RenderContext context) {
        BlockState camouflage = level.getBlockEntityRenderData(pos) instanceof BlockState shown ? shown : null;
        Direction front = Camouflage.front(state);
        if (camouflage == null || front != null) {
            super.emitBlockQuads(level, state, pos, random, context);
        }
        if (camouflage == null) {
            return;
        }
        MaterialFinder finder = RendererAccess.INSTANCE.getRenderer().materialFinder();
        BlendMode layer = BlendMode.fromRenderLayer(ItemBlockRenderTypes.getChunkRenderType(camouflage));
        context.pushTransform(quad -> {
            if (front != null && (quad.cullFace() == front || quad.nominalFace() == front)) {
                return false;
            }
            RenderMaterial material = quad.material();
            if (material.blendMode() == BlendMode.DEFAULT) {
                quad.material(finder.copyFrom(material).blendMode(layer).find());
            }
            return true;
        });
        Camouflage.model(camouflage).emitBlockQuads(level, camouflage, pos, random, context);
        context.popTransform();
    }
}
//?}
