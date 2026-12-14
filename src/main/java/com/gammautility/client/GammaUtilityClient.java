package com.gammautility.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Gamma Utility + Custom Macro Builder for Minecraft 1.21.11.
 * Right Alt opens the editor and is intentionally not registered in Controls.
 * This test build has no old B macro and no Auto Totem feature.
 */
public class GammaUtilityClient implements ClientModInitializer {
    private static final KeyBinding.Category CATEGORY =
            KeyBinding.Category.create(Identifier.of("gammautility", "general"));

    private static KeyBinding gammaKey;
    private static boolean gammaEnabled;
    private static double previousGamma = 0.5D;

    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir()
            .resolve("gammautility-macro.properties");

    // Actions: K:<GLFW key code>, M:<GLFW mouse button code>.
    private static final List<String> actions = new ArrayList<>();
    private static int triggerKey = GLFW.GLFW_KEY_R;
    private static boolean randomDelay;
    private static int minDelay = 1;
    private static int maxDelay = 1;

    private static boolean rightAltWasDown;
    private static boolean triggerWasDown;
    private static boolean macroRunning;
    private static boolean actionIsPressed;
    private static int actionIndex;
    private static int waitTicks;
    private static int chosenDelay;
    private static int ticksSinceAction;
    private static InputUtil.Key activeInput;

    @Override
    public void onInitializeClient() {
        loadConfig();

        // The only keybinding registered in Minecraft's Controls menu.
        gammaKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.gammautility.gamma",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_G,
                CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(GammaUtilityClient::tick);
    }

    private static void tick(MinecraftClient client) {
        while (gammaKey.wasPressed()) {
            toggleGamma(client);
        }

        if (client.getWindow() == null) return;
        long window = client.getWindow().getHandle();

        boolean rightAltDown = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_ALT) == GLFW.GLFW_PRESS;
        boolean openPressed = rightAltDown && !rightAltWasDown;
        rightAltWasDown = rightAltDown;

        if (openPressed && client.currentScreen == null) {
            stopMacro();
            triggerWasDown = false;
            client.setScreen(new MacroScreen());
            return;
        }

        if (client.currentScreen != null || client.player == null) {
            stopMacro();
            triggerWasDown = false;
