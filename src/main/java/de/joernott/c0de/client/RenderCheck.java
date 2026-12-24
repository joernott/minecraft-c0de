package de.joernott.c0de.client;

import de.joernott.c0de.C0de;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/**
 * A development tool to look at the rendering of the blocks without a person at the computer (task 22.2): with the
 * system property {@code c0de.renderCheck=<script>} (Gradle: {@code ./gradlew :1.21.1-neoforge:runRenderCheck}), the
 * client creates a new flat creative world, runs the lines of the script and quits. The screenshots are in
 * {@code run/neoforge-rendercheck/screenshots}. NeoForge and Minecraft 1.21.1 have no client GameTests; this tool
 * runs on every node.
 *
 * <p>Script lines: {@code /<command>} runs a command as the player; {@code wait <ticks>}; {@code screenshot <name>};
 * {@code quit}. Empty lines and lines starting with {@code #} are ignored. The script ends with quit.
 */
public final class RenderCheck {
    private static final String WORLD = "c0de-rendercheck";
    private static final int START_TICKS = 60;

    private static Deque<String> lines;
    private static boolean worldRequested;
    private static int waitTicks = START_TICKS;
    private static boolean muted;

    private RenderCheck() {}

    /** Reads the script named by the system property, if it is set. */
    public static void init() {
        String script = System.getProperty("c0de.renderCheck", "");
        if (script.isBlank()) {
            return;
        }
        try {
            lines = new ArrayDeque<>(Files.readAllLines(Path.of(script)));
            lines.add("quit");
            C0de.LOGGER.info("Render check with {} lines from {}", lines.size(), script);
        } catch (IOException e) {
            C0de.LOGGER.error("Can't read the render check script {}", script, e);
        }
    }

    /** Called at the end of every client tick. */
    public static void tick(Minecraft minecraft) {
        if (lines == null) {
            return;
        }
        if (!muted) {
            // The check runs on the desktop of a person: no music, no sounds. On the first tick, because Fabric
            // initializes the mod before the options exist
            muted = true;
            minecraft.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0.0);
            // Clouds move: two screenshots of the same scene would differ
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            minecraft.options.save();
        }
        if (minecraft.level == null || minecraft.player == null) {
            if (!worldRequested
                    && (ClientCompat.screen() instanceof TitleScreen
                            || ClientCompat.screen()
                                    instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen)) {
                minecraft.options.onboardAccessibility = false;
                minecraft.options.save();
                worldRequested = true;
                createWorld(minecraft);
            }
            return;
        }
        //? if >=26.2 {
        /*if (!minecraft.gui.hud.isHidden()) {
            minecraft.gui.hud.toggle();
        }
        *///?} else {
        minecraft.options.hideGui = true;
        //?}
        // The window may lose the focus while the check runs; then Minecraft opens the pause menu
        minecraft.options.pauseOnLostFocus = false;
        if (ClientCompat.screen() instanceof net.minecraft.client.gui.screens.PauseScreen) {
            ClientCompat.setScreen(null);
        }
        // Creative players stay where the script puts them
        if (minecraft.player.getAbilities().mayfly && !minecraft.player.getAbilities().flying) {
            minecraft.player.getAbilities().flying = true;
            minecraft.player.onUpdateAbilities();
        }
        if (waitTicks > 0) {
            waitTicks--;
            return;
        }
        while (!lines.isEmpty()) {
            String line = lines.poll().trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            C0de.LOGGER.info("Render check: {}", line);
            if (line.startsWith("/")) {
                minecraft.player.connection.sendCommand(line.substring(1));
                waitTicks = 2;
            } else if (line.startsWith("wait ")) {
                waitTicks = Integer.parseInt(line.substring(5).trim());
            } else if (line.startsWith("screenshot ")) {
                String name = line.substring(11).trim() + ".png";
                //? if >=26.2 {
                /*Screenshot.grab(minecraft.gameDirectory, name, minecraft.gameRenderer.mainRenderTarget(), 1, message -> C0de.LOGGER
                        .info("Render check: {}", message.getString()));
                *///?} elif >=1.21.11 {
                /*Screenshot.grab(minecraft.gameDirectory, name, minecraft.getMainRenderTarget(), 1, message -> C0de.LOGGER
                        .info("Render check: {}", message.getString()));
                *///?} else {
                Screenshot.grab(minecraft.gameDirectory, name, minecraft.getMainRenderTarget(), message -> C0de.LOGGER
                        .info("Render check: {}", message.getString()));
                //?}
                waitTicks = 5;
            } else if (line.equals("quit")) {
                lines = null;
                minecraft.stop();
            } else {
                C0de.LOGGER.warn("Render check: unknown line {}", line);
            }
            return;
        }
    }

    private static void createWorld(Minecraft minecraft) {
        Path saves = minecraft.gameDirectory.toPath().resolve("saves").resolve(WORLD);
        try {
            if (Files.exists(saves)) {
                try (var paths = Files.walk(saves)) {
                    paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
                }
            }
        } catch (IOException e) {
            C0de.LOGGER.warn("Can't delete the old render check world", e);
        }
        //? if >=1.21.11 {
        /*var rules = new net.minecraft.world.level.gamerules.GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures());
        rules.set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, null);
        rules.set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_WEATHER, false, null);
        rules.set(net.minecraft.world.level.gamerules.GameRules.SPAWN_MOBS, false, null);
        *///?} else {
        var rules = new net.minecraft.world.level.GameRules();
        rules.getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, null);
        rules.getRule(net.minecraft.world.level.GameRules.RULE_WEATHER_CYCLE).set(false, null);
        rules.getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, null);
        //?}
        //? if >=26.1 {
        /*LevelSettings settings = new LevelSettings(
                WORLD,
                GameType.CREATIVE,
                new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false),
                true,
                WorldDataConfiguration.DEFAULT);
        *///?} else {
        LevelSettings settings = new LevelSettings(
                WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
        //?}
        minecraft.createWorldOpenFlows()
                .createFreshLevel(
                        WORLD,
                        settings,
                        new WorldOptions(1L, false, false),
                        //? if >=1.21.2 {
                        /*registries -> registries
                                .lookupOrThrow(Registries.WORLD_PRESET)
                                .getOrThrow(WorldPresets.FLAT)
                                .value()
                                .createWorldDimensions(),
                        *///?} else {
                        registries -> registries
                                .registryOrThrow(Registries.WORLD_PRESET)
                                .getHolderOrThrow(WorldPresets.FLAT)
                                .value()
                                .createWorldDimensions(),
                        //?}
                        new TitleScreen());
    }
}
