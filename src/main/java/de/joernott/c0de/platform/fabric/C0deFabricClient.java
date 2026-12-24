package de.joernott.c0de.platform.fabric;

//? if fabric {
import de.joernott.c0de.blockentity.PropertiesBlockEntity;
import de.joernott.c0de.client.C0deClient;
import de.joernott.c0de.client.DisplayRenderer;
import de.joernott.c0de.client.ExtrudedModel;
import de.joernott.c0de.client.LineNumbers;
import de.joernott.c0de.client.ProcessRenderers;
import de.joernott.c0de.client.PropertiesRenderer;
import de.joernott.c0de.client.TriggerScreen;
import de.joernott.c0de.content.C0deEntities;
import de.joernott.c0de.content.C0deMenus;
import de.joernott.c0de.content.C0deBlockEntities;
import de.joernott.c0de.content.C0deBlocks;
import de.joernott.c0de.content.CodeBlockType;
import de.joernott.c0de.network.ClientReceivers;
import de.joernott.c0de.platform.Platform;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Client entry point for Fabric. */
public class C0deFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        //? if <1.21.11 {
        net.fabricmc.fabric.api.client.rendering.v1.DimensionRenderingRegistry.registerDimensionEffects(
                de.joernott.c0de.client.C0deDimensionEffects.ID, new de.joernott.c0de.client.C0deDimensionEffects());
        //?}
        C0deClient.init();
        Platform.FabricPlatform.CLIENTBOUND.forEach(C0deFabricClient::receive);
        // The symbols on the blocks have transparent pixels; NeoForge reads the render type from the models
        for (CodeBlockType type : CodeBlockType.values()) {
            cutout(C0deBlocks.get(type));
        }
        // The vanilla registration method is private in 1.21.1
        C0deBlockEntities.all().forEach(C0deFabricClient::renderer);
        for (var block : java.util.List.of(
                C0deBlocks.TRIGGER_BLOCK, C0deBlocks.TIMER_BLOCK, C0deBlocks.DEBUG_TRIGGER_BLOCK)) {
            cutout(block.get());
        }
        // The camouflage of trigger and display blocks is drawn by their models, with the tint of its block (task 22.2)
        //? if >=26.1 {
        /*net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry.register(
                de.joernott.c0de.client.Camouflage.tintSources(), de.joernott.c0de.client.Camouflage.blocks());
        *///?} else {
        net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry.BLOCK.register(
                de.joernott.c0de.client.Camouflage::color, de.joernott.c0de.client.Camouflage.blocks());
        //?}
        BlockEntityRendererRegistry.register(C0deBlockEntities.PID.get(), ProcessRenderers.Pid::new);
        BlockEntityRendererRegistry.register(C0deBlockEntities.DISPLAY.get(), DisplayRenderer::new);
        cutout(C0deBlocks.DISPLAY_BLOCK.get());
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
                C0deEntities.CURSOR.get(), ProcessRenderers.Cursor::new);
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
                C0deEntities.MARK.get(), ProcessRenderers.Mark::new);
        net.minecraft.client.gui.screens.MenuScreens.register(C0deMenus.TRIGGER.get(), TriggerScreen::new);
        net.minecraft.client.gui.screens.MenuScreens.register(
                C0deMenus.IO.get(), de.joernott.c0de.client.IoScreen::new);
        net.minecraft.client.gui.screens.MenuScreens.register(
                C0deMenus.DISPLAY.get(), de.joernott.c0de.client.DisplayScreen::new);
        net.minecraft.client.gui.screens.MenuScreens.register(
                C0deMenus.DISK_DRIVE.get(), de.joernott.c0de.client.DiskDriveScreen::new);
        //? if >=1.21.11 {
        /*net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin.register(plugin -> {
            plugin.modifyModelOnLoad().register((model, context) -> ExtrudedModel.wrap(context.id(), model));
            plugin.modifyBlockModelAfterBake().register((model, context) ->
                    de.joernott.c0de.client.Camouflage.has(context.state().getBlock())
                            ? new de.joernott.c0de.client.fabric.FabricCamouflageStateModel(model)
                            : model);
        });
        // The text marker is colored by the tint of its item definition (assets/c0de/items/marker.json)
        //? if >=26.1 {
        /^net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(
                context -> LineNumbers.render(
                        context.levelState().cameraRenderState.pos,
                        context.poseStack(),
                        de.joernott.c0de.client.Canvas.of(context.submitNodeCollector())));
        ^///?} else {
        net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.BEFORE_ENTITIES.register(
                context -> LineNumbers.render(
                        context.worldState().cameraRenderState.pos,
                        context.matrices(),
                        de.joernott.c0de.client.Canvas.of(context.commandQueue())));
        //?}
        *///?} else {
        net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin.register(plugin -> plugin
                .modifyModelAfterBake()
                .register((model, context) -> context.topLevelId() == null
                        ? model
                        : camouflage(ExtrudedModel.wrap(context.topLevelId(), model), context.topLevelId())));
        net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry.ITEM.register(
                C0deClient::itemColor, de.joernott.c0de.content.C0deItems.MARKER.get(),
                de.joernott.c0de.content.C0deItems.HANDBOOK.get());
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(
                context -> LineNumbers.render(context.camera()));
        //?}
        // The development tool that takes screenshots of the blocks (client/RenderCheck)
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(
                de.joernott.c0de.client.RenderCheck::tick);
        net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback.EVENT.register(
                (client, player, clickCount) -> clickCount > 0 && C0deClient.attack());
    }

    //? if <1.21.11 {
    /** The models of the block states of trigger and display blocks draw their camouflage (task 22.2). */
    private static net.minecraft.client.resources.model.BakedModel camouflage(
            net.minecraft.client.resources.model.BakedModel model,
            net.minecraft.client.resources.model.ModelResourceLocation id) {
        if (!id.id().getNamespace().equals(de.joernott.c0de.C0de.MOD_ID)
                || id.variant().equals(net.minecraft.client.resources.model.ModelResourceLocation.INVENTORY_VARIANT)) {
            return model;
        }
        return de.joernott.c0de.client.Camouflage.has(
                        net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(id.id()))
                ? new de.joernott.c0de.client.fabric.FabricCamouflageModel(model)
                : model;
    }
    //?}

    /** Draws the block with transparent pixels. */
    private static void cutout(Block block) {
        //? if >=26.1 {
        /*// The quads have the layer of the transparency of their textures
        *///?} elif >=1.21.11 {
        /*net.fabricmc.fabric.api.client.rendering.v1.BlockRenderLayerMap.putBlock(
                block, net.minecraft.client.renderer.chunk.ChunkSectionLayer.CUTOUT);
        *///?} else {
        net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(
                block, net.minecraft.client.renderer.RenderType.cutout());
        //?}
    }

    private static <E extends PropertiesBlockEntity> void renderer(BlockEntityType<E> type) {
        //? if >=1.21.11 {
        /*BlockEntityRendererProvider<PropertiesBlockEntity, de.joernott.c0de.client.EntityState<PropertiesBlockEntity>>
                provider = PropertiesRenderer::new;
        *///?} else {
        BlockEntityRendererProvider<PropertiesBlockEntity> provider = PropertiesRenderer::new;
        //?}
        BlockEntityRendererRegistry.register(type, provider);
    }

    private static <T extends CustomPacketPayload> void receive(CustomPacketPayload.Type<T> type) {
        ClientPlayNetworking.registerGlobalReceiver(type, (payload, context) -> ClientReceivers.dispatch(payload));
    }
}
//?}
