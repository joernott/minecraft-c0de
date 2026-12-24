package de.joernott.c0de.gametest.fabric;

//? if fabric && >=1.21.11 {
/*import de.joernott.c0de.client.TerminalScreen;
import de.joernott.c0de.client.TriggerScreen;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/^*
 * Client GameTests (task 12.4, entry point {@code fabric-client-gametest}): a real client creates a world, renders
 * the c0de dimension and the blocks of the mod and opens its screens. They run with {@code runClientGameTest}
 * where Fabric API has client GameTests (1.21.4 and later); the screenshots are in
 * {@code build/clientGameTest/screenshots}.
 ^/
public class FabricClientGameTests implements FabricClientGameTest {
    /^* The color of missing textures (magenta of the black and magenta checkerboard). ^/
    private static final int MISSING_TEXTURE = 0xF800F8;

    @Override
    public void runTest(ClientGameTestContext context) {
        // GitHub Actions renders in software; the server waits for each frame of the client, and loading the world has
        // a timeout: few chunks and no blur behind screens (the blur of the loading screen is very slow in software)
        context.runOnClient(client -> {
            client.options.renderDistance().set(4);
            client.options.simulationDistance().set(5);
            client.options.menuBackgroundBlurriness().set(0);
        });
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            // No fall damage while the tests teleport the player around
            world.getServer().runCommand("gamemode creative @a");
            dimensionIsLit(context, world);
            blocksHaveTheirTextures(context, world);
            triggerDialogOpens(context, world);
            terminalOpens(context, world);
            vaultPasswordDialog(context);
            handbooksOpen(context);
        }
    }

    /^* The floor of the c0de dimension is lit without sky light (26.1 made it black, task 12.2). ^/
    private static void dimensionIsLit(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runCommand("execute in c0de:c0de run tp @a 8.5 -3 2.5 0 60");
        waitForChunks(context, world);
        BufferedImage image = screenshot(context, "c0de-dimension");
        double brightness = brightness(image);
        if (brightness < 40) {
            throw new AssertionError("The c0de dimension is too dark: average brightness " + brightness);
        }
    }

    /^*
     * Language blocks with shapes of their own and with item textures of Minecraft, and the devices, have their
     * textures: no pixel has the color of missing textures (task 12.1: item textures in block models).
     ^/
    private static void blocksHaveTheirTextures(ClientGameTestContext context, TestSingleplayerContext world) {
        String[] blocks = {
            "program_block", "begin_block", "if_block", "for_block", "literal_block", "assign_block",
            "type_string_block", "type_time_block", "type_error_block", "comment_block", "display_block", "laptop"
        };
        for (int i = 0; i < blocks.length; i++) {
            world.getServer().runCommand(
                    "execute in c0de:c0de run setblock " + (6 + i % 6) + " -3 " + (5 + i / 6) + " c0de:" + blocks[i]);
        }
        world.getServer().runCommand("execute in c0de:c0de run tp @a 8.5 -1 1.5 0 40");
        waitForChunks(context, world);
        BufferedImage image = screenshot(context, "c0de-blocks");
        int missing = countColor(image, MISSING_TEXTURE);
        if (missing > 20) {
            throw new AssertionError(missing + " pixels have the color of missing textures");
        }
    }

    /^* Using a trigger block with an empty hand opens its dialog. ^/
    private static void triggerDialogOpens(ClientGameTestContext context, TestSingleplayerContext world) {
        useBlockInFront(context, world, "trigger_block");
        context.waitForScreen(TriggerScreen.class);
        screenshot(context, "c0de-trigger-dialog");
        context.setScreen(() -> null);
    }

    /^* Using a laptop opens its terminal, which takes keys. ^/
    private static void terminalOpens(ClientGameTestContext context, TestSingleplayerContext world) {
        useBlockInFront(context, world, "laptop");
        context.waitForScreen(TerminalScreen.class);
        context.getInput().typeChars("hello");
        context.waitTicks(5);
        screenshot(context, "c0de-terminal");
        context.setScreen(() -> null);
    }

    /^*
     * The password dialog of the persistent vault (task 18.2): a vault created through the dialog opens with the typed
     * password and not with a cleared one, and a wrong password of the same length keeps the dialog open; the right one
     * opens the vault. The requests come as from the server; the answers are seen through the test listener.
     ^/
    private static void vaultPasswordDialog(ClientGameTestContext context) {
        java.util.Map<Integer, de.joernott.c0de.vault.VaultMessages.Answer> answers =
                new java.util.concurrent.ConcurrentHashMap<>();
        de.joernott.c0de.client.VaultClient.listenForTests(answers::put);
        try {
            context.runOnClient(client -> de.joernott.c0de.client.VaultClient.receive(
                    new de.joernott.c0de.network.VaultRequestPayload(9001, "create",
                            new de.joernott.c0de.vault.VaultMessages.Request(java.util.List.of(""), new byte[0]).bytes())));
            context.waitForScreen(de.joernott.c0de.client.PasswordScreen.class);
            context.getInput().typeChars("abc12345");
            // The field "Repeat" gets the focus directly: the key codes differ between the versions (GLFW, SDL on 26.3)
            context.runOnClient(client -> {
                net.minecraft.client.gui.screens.Screen screen = de.joernott.c0de.client.ClientCompat.screen();
                java.util.List<? extends net.minecraft.client.gui.components.events.GuiEventListener> boxes =
                        screen.children().stream()
                                .filter(child -> child instanceof net.minecraft.client.gui.components.EditBox)
                                .toList();
                screen.setFocused(boxes.get(1));
            });
            context.getInput().typeChars("abc12345");
            context.clickScreenButton("gui.ok");
            context.waitFor(client -> answers.containsKey(9001), 1200);
            de.joernott.c0de.vault.VaultMessages.Answer created = answers.get(9001);
            if (!de.joernott.c0de.vault.VaultMessages.OK.equals(created.status())) {
                throw new AssertionError("Creating the vault: " + created.status() + " " + created.message());
            }
            try {
                de.joernott.c0de.vaultfile.VaultFile.open(created.file(), "abc12345".toCharArray()).close();
            } catch (Exception e) {
                throw new AssertionError("The new vault doesn't open with the typed password: " + e.getMessage(), e);
            }
            try {
                de.joernott.c0de.vaultfile.VaultFile.open(created.file(), new char[8]).close();
                throw new AssertionError("The new vault opens with a cleared password");
            } catch (de.joernott.c0de.vaultfile.VaultFile.WrongPasswordException expected) {
                // as it should be
            } catch (Exception e) {
                throw new AssertionError("Opening with a cleared password: " + e.getMessage(), e);
            }

            context.runOnClient(client -> de.joernott.c0de.client.VaultClient.receive(
                    new de.joernott.c0de.network.VaultRequestPayload(9002, "open",
                            new de.joernott.c0de.vault.VaultMessages.Request(java.util.List.of(""), created.file()).bytes())));
            context.waitForScreen(de.joernott.c0de.client.PasswordScreen.class);
            context.getInput().typeChars("wrong123");
            context.clickScreenButton("gui.ok");
            // Argon2 takes a moment; the dialog must stay open and say that the password is wrong
            context.waitTicks(200);
            if (answers.containsKey(9002)) {
                throw new AssertionError("A wrong password of the same length answered " + answers.get(9002).status());
            }
            if (!context.computeOnClient(client -> de.joernott.c0de.client.ClientCompat.screen() instanceof de.joernott.c0de.client.PasswordScreen)) {
                throw new AssertionError("The dialog closed after a wrong password");
            }
            screenshot(context, "c0de-vault-wrong-password");
            context.getInput().typeChars("abc12345");
            context.clickScreenButton("gui.ok");
            context.waitFor(client -> answers.containsKey(9002), 1200);
            if (!de.joernott.c0de.vault.VaultMessages.OK.equals(answers.get(9002).status())) {
                throw new AssertionError("The right password answered " + answers.get(9002).status());
            }
            context.waitFor(client -> !(de.joernott.c0de.client.ClientCompat.screen() instanceof de.joernott.c0de.client.PasswordScreen), 100);
        } finally {
            de.joernott.c0de.client.VaultClient.listenForTests(null);
            context.runOnClient(client -> de.joernott.c0de.client.VaultClient.forget());
        }
    }

    /^*
     * The handbooks open on every version (task 16.21): the landing page of the guide, a category, an entry with a
     * recipe and one with a program example, all without missing textures.
     ^/
    private static void handbooksOpen(ClientGameTestContext context) {
        context.runOnClient(client -> de.joernott.c0de.client.handbook.HandbookScreen.open("guide"));
        context.waitForScreen(de.joernott.c0de.client.handbook.HandbookScreen.class);
        handbookPage(context, "c0de-handbook-guide");
        handbookLinks(context, "the landing page of the guide");
        context.runOnClient(client -> ((de.joernott.c0de.client.handbook.HandbookScreen) de.joernott.c0de.client.ClientCompat.screen())
                .showCategory("getting_started"));
        handbookPage(context, "c0de-handbook-category");
        handbookLinks(context, "the category getting_started");
        context.runOnClient(client -> ((de.joernott.c0de.client.handbook.HandbookScreen)
                de.joernott.c0de.client.ClientCompat.screen()).showCategory("language"));
        handbookPage(context, "c0de-handbook-language");
        context.runOnClient(client -> ((de.joernott.c0de.client.handbook.HandbookScreen)
                de.joernott.c0de.client.ClientCompat.screen()).showEntry("language/lines_and_indentation"));
        handbookPage(context, "c0de-handbook-long-title");
        context.runOnClient(client -> ((de.joernott.c0de.client.handbook.HandbookScreen)
                de.joernott.c0de.client.ClientCompat.screen()).showEntry("tools/handbooks"));
        handbookPage(context, "c0de-handbook-binders");
        context.runOnClient(client -> ((de.joernott.c0de.client.handbook.HandbookScreen)
                de.joernott.c0de.client.ClientCompat.screen()).showEntry("getting_started/step_by_step"));
        context.runOnClient(client -> ((de.joernott.c0de.client.handbook.HandbookScreen)
                de.joernott.c0de.client.ClientCompat.screen()).turnTo(1));
        handbookPage(context, "c0de-handbook-recipes");
        // A link of the guide opens its entry
        context.runOnClient(client -> ((de.joernott.c0de.client.handbook.HandbookScreen)
                de.joernott.c0de.client.ClientCompat.screen()).showEntry("getting_started/entering_the_dimension"));
        handbookPage(context, "c0de-handbook-link");
        String opened = context.computeOnClient(client -> {
            de.joernott.c0de.client.handbook.HandbookScreen screen =
                    (de.joernott.c0de.client.handbook.HandbookScreen) de.joernott.c0de.client.ClientCompat.screen();
            screen.followLink(de.joernott.c0de.client.handbook.md.feature.LinkFeature.LINK + "^tools/wrench");
            return screen.shownId();
        });
        if (!"tools/wrench".equals(opened)) {
            throw new AssertionError("The link to tools/wrench opened " + opened);
        }
        // A link into another book opens that book (task 17.2)
        context.runOnClient(client -> ((de.joernott.c0de.client.handbook.HandbookScreen)
                de.joernott.c0de.client.ClientCompat.screen()).followLink(
                        de.joernott.c0de.client.handbook.md.feature.LinkFeature.LINK + "^c0de:tools/editing_tools/wrench"));
        context.waitTicks(2);
        String other = context.computeOnClient(client -> ((de.joernott.c0de.client.handbook.HandbookScreen)
                de.joernott.c0de.client.ClientCompat.screen()).bookAndShownId());
        if (!"c0de:tools editing_tools/wrench".equals(other)) {
            throw new AssertionError("The link into the handbook Tools opened " + other);
        }
        handbookPage(context, "c0de-handbook-other-book");
        // The generic binder of a book is named after it (task 17.3)
        String name = context.computeOnClient(client -> de.joernott.c0de.item.HandbookItem.stack(
                        de.joernott.c0de.content.C0deItems.HANDBOOK.get(), "c0de:tools", 0x9A9A9A)
                .getHoverName().getString());
        if (!"c0de Tools".equals(name)) {
            throw new AssertionError("The generic binder of c0de:tools is called " + name);
        }
        context.setScreen(() -> null);
        context.runOnClient(client -> de.joernott.c0de.client.handbook.HandbookScreen.open("tools"));
        context.waitForScreen(de.joernott.c0de.client.handbook.HandbookScreen.class);
        context.runOnClient(client -> ((de.joernott.c0de.client.handbook.HandbookScreen) de.joernott.c0de.client.ClientCompat.screen())
                .showEntry("editing_tools/wrench"));
        handbookPage(context, "c0de-handbook-recipe");
        context.setScreen(() -> null);
        context.runOnClient(client -> de.joernott.c0de.client.handbook.HandbookScreen.open("functions"));
        context.waitForScreen(de.joernott.c0de.client.handbook.HandbookScreen.class);
        context.runOnClient(client -> ((de.joernott.c0de.client.handbook.HandbookScreen) de.joernott.c0de.client.ClientCompat.screen())
                .showEntry("built_in_functions/len"));
        handbookPage(context, "c0de-handbook-program");
        context.setScreen(() -> null);
    }

    /^* The right page lists the categories or entries (the text of the left page fits on one page). ^/
    private static void handbookLinks(ClientGameTestContext context, String what) {
        boolean links = context.computeOnClient(client -> ((de.joernott.c0de.client.handbook.HandbookScreen)
                de.joernott.c0de.client.ClientCompat.screen()).hasLinks(1));
        if (!links) {
            throw new AssertionError("The right page of " + what + " has no links");
        }
    }

    private static void handbookPage(ClientGameTestContext context, String name) {
        context.waitTicks(5);
        int pages = context.computeOnClient(client ->
                ((de.joernott.c0de.client.handbook.HandbookScreen) de.joernott.c0de.client.ClientCompat.screen()).pageCount());
        BufferedImage image = screenshot(context, name);
        if (pages == 0) {
            throw new AssertionError(name + ": the handbook has no pages");
        }
        int missing = countColor(image, MISSING_TEXTURE);
        if (missing > 20) {
            throw new AssertionError(name + ": " + missing + " pixels have the color of missing textures");
        }
    }

    /^* Places a block in the overworld at eye height in front of the player and uses it. ^/
    private static void useBlockInFront(ClientGameTestContext context, TestSingleplayerContext world, String block) {
        world.getServer().runCommand("execute in minecraft:overworld run tp @a 0.5 100 0.5 0 0");
        // Blocks can only be placed in loaded chunks
        waitForChunks(context, world);
        world.getServer().runCommand("execute in minecraft:overworld run fill -1 99 -1 1 99 3 minecraft:stone");
        world.getServer().runCommand("execute in minecraft:overworld run fill -1 100 1 1 102 3 minecraft:air");
        world.getServer().runCommand("execute in minecraft:overworld run setblock 0 101 2 c0de:" + block);
        // The player fell while the chunks were loaded; now the platform is there
        world.getServer().runCommand("execute in minecraft:overworld run tp @a 0.5 100 0.5 0 0");
        context.waitTicks(10);
        // The crosshair must point at the block
        net.minecraft.core.BlockPos target = new net.minecraft.core.BlockPos(0, 101, 2);
        for (int tick = 0; !pointsAt(context, target); tick++) {
            if (tick == 100) {
                screenshot(context, "c0de-no-target-" + block);
                String seen = context.computeOnClient(client -> client.hitResult instanceof
                        net.minecraft.world.phys.BlockHitResult hit
                        ? hit.getType() + " " + hit.getBlockPos() + " " + client.level.getBlockState(hit.getBlockPos())
                        : String.valueOf(client.hitResult));
                String player = context.computeOnClient(client ->
                        client.player.position() + " " + client.player.getYRot() + " " + client.player.getXRot());
                throw new AssertionError("The crosshair doesn't point at the " + block + " but at " + seen
                        + "; player " + player);
            }
            context.waitTick();
        }
        screenshot(context, "c0de-" + block);
        context.getInput().pressKey(options -> options.keyUse);
    }

    private static boolean pointsAt(ClientGameTestContext context, net.minecraft.core.BlockPos target) {
        return context.computeOnClient(client -> client.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
                && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
                && hit.getBlockPos().equals(target));
    }

    private static void waitForChunks(ClientGameTestContext context, TestSingleplayerContext world) {
        context.waitTicks(20);
        //? if >=26.2 {
        /^world.getConnection().waitForChunksRender();
        ^///?} elif >=26.1 {
        /^world.getClientLevel().waitForChunksRender();
        ^///?} else {
        world.getClientWorld().waitForChunksRender();
        //?}
        context.waitTicks(10);
    }

    private static BufferedImage screenshot(ClientGameTestContext context, String name) {
        Path file = context.takeScreenshot(name);
        try {
            return ImageIO.read(file.toFile());
        } catch (IOException e) {
            throw new AssertionError("The screenshot " + file + " can't be read", e);
        }
    }

    /^* The average brightness (0 to 255) of the upper two thirds of the image, above the hotbar. ^/
    private static double brightness(BufferedImage image) {
        long sum = 0;
        int count = 0;
        for (int y = 0; y < image.getHeight() * 2 / 3; y += 4) {
            for (int x = 0; x < image.getWidth(); x += 4) {
                int rgb = image.getRGB(x, y);
                sum += ((rgb >> 16) & 0xFF) + ((rgb >> 8) & 0xFF) + (rgb & 0xFF);
                count += 3;
            }
        }
        return count == 0 ? 0 : (double) sum / count;
    }

    /^* The number of pixels of the upper two thirds of the image that have about the given color. ^/
    private static int countColor(BufferedImage image, int color) {
        int count = 0;
        for (int y = 0; y < image.getHeight() * 2 / 3; y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int rgb = image.getRGB(x, y);
                if (Math.abs(((rgb >> 16) & 0xFF) - ((color >> 16) & 0xFF)) < 16
                        && Math.abs(((rgb >> 8) & 0xFF) - ((color >> 8) & 0xFF)) < 16
                        && Math.abs((rgb & 0xFF) - (color & 0xFF)) < 16) {
                    count++;
                }
            }
        }
        return count;
    }
}
*///?}
