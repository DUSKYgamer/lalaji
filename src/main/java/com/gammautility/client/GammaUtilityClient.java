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
            return;
        }

       
        return randomDelay ? ThreadLocalRandom.current().nextInt(min, max + 1) : min;
    }

    private static void stopMacro() {
        if (activeInput != null) KeyBinding.setKeyPressed(activeInput, false);
        activeInput = null;
        macroRunning = false;
        actionIsPressed = false;
        actionIndex = 0;
        waitTicks = 0;
        ticksSinceAction = 0;
    }

    private static void toggleGamma(MinecraftClient client) {
        if (!gammaEnabled) {
            previousGamma = client.options.getGamma().getValue();
            client.options.getGamma().setValue(100.0D);
            gammaEnabled = true;
        } else {
            client.options.getGamma().setValue(previousGamma);
            gammaEnabled = false;
        }
    }

    private static void saveConfig() {
        Properties properties = new Properties();
        properties.setProperty("triggerKey", Integer.toString(triggerKey));
        properties.setProperty("randomDelay", Boolean.toString(randomDelay));
        properties.setProperty("minDelay", Integer.toString(minDelay));
        properties.setProperty("maxDelay", Integer.toString(maxDelay));
        properties.setProperty("actions", String.join(",", actions));
        try {
            Files.createDirectories(CONFIG.getParent());
            try (OutputStream out = Files.newOutputStream(CONFIG)) {
                properties.store(out, "Gamma Utility Custom Macro settings");           }
        } catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    private static void loadConfig() {
        if (!Files.exists(CONFIG)) {
            saveConfig();
            return;
        }
        Properties properties = new Properties();
        try (InputStream in = Files.newInputStream(CONFIG)) {
            properties.load(in);
            triggerKey = Integer.parseInt(properties.getProperty("triggerKey", "" + GLFW.GLFW_KEY_R));
            randomDelay = Boolean.parseBoolean(properties.getProperty("randomDelay", "false"));
            minDelay = Math.max(0, Integer.parseInt(properties.getProperty("minDelay", "1")));
            maxDelay = Math.max(minDelay, Integer.parseInt(properties.getProperty("maxDelay", "1")));
            String saved = properties.getProperty("actions", "");
            if (!saved.isBlank()) {
                for (String action : saved.split(",")) {
                    if (action.matches("[KM]:-?\\d+")) actions.add(action);
                }
            }
        } catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    private static String keyName(int code) {
        String name = GLFW.glfwGetKeyName(code, 0);
        if (name != null) return name.toUpperCase();
        return switch (code) {
            case GLFW.GLFW_KEY_SPACE -> "SPACE";
            case GLFW.GLFW_KEY_RIGHT_ALT -> "RIGHT ALT";
            case GLFW.GLFW_KEY_LEFT_ALT -> "LEFT ALT";
            case GLFW.GLFW_KEY_ENTER -> "ENTER";
            case GLFW.GLFW_KEY_ESCAPE -> "ESC";
            default -> "KEY " + code;
        };
    }

    private static String actionName(String action) {
        String[] parts = action.split(":", 2);
        int code = Integer.parseInt(parts[1]);
        if (parts[0].equals("M")) {
            return code == GLFW.GLFW_MOUSE_BUTTON_LEFT ? "[LMB] LEFT CLICK" : "[RMB] RIGHT CLICK";
        }
        return "[KEY] " + keyName(code);
    }

        private void addMouseAction(int button) {
            actions.add("M:" + button);
            saveConfig();
            status = button == GLFW.GLFW_MOUSE_BUTTON_LEFT ? "LEFT CLICK ADDED" : "RIGHT CLICK ADDED";
        }

        private void saveFields() {
            try {
                minDelay = Math.max(0, Integer.parseInt(minField.getText().trim()));
                maxDelay = Math.max(minDelay, Integer.parseInt(maxField.getText().trim()));
                saveConfig(); status = "SETTINGS SAVED  //  " + minDelay + " - " + maxDelay + " TICKS";
            } catch (NumberFormatException e) {
                status = "INVALID DELAY  //  ENTER WHOLE NUMBERS";
            }
        }

        @Override
        public boolean keyPressed(net.minecraft.client.input.KeyInput input) {
            int key = input.key();
            if (waitingForTrigger) {
                if (key != GLFW.GLFW_KEY_ESCAPE) triggerKey = key;
                waitingForTrigger = false;
                triggerButton.setMessage(Text.literal("TRIGGER  /  " + keyName(triggerKey)));
                status = "TRIGGER SET  //  " + keyName(triggerKey);
                saveConfig();
                return true;
            }
            if (waitingForAction) {
                if (key != GLFW.GLFW_KEY_ESCAPE) {
                    actions.add("K:" + key);
                    saveConfig(); status = "KEY ADDED  //  " + keyName(key);
                } else status = "KEY CAPTURE CANCELLED";
                waitingForAction = false;
                return true;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                saveFields(); close(); return true;
            }
            return super.keyPressed(input);
        }

        private void panel(DrawContext c, int x, int y, int w, int h, int fill, int edge) {
            c.fill(x, y, x + w, y + h, fill);
            c.fill(x, y, x + w, y + 1, edge);
            c.fill(x, y + h - 1, x + w, y + h, edge);
            c.fill(x, y, x + 1, y + h, edge);
            c.fill(x + w - 1, y, x + w, y + h, edge);
        }

        @Override
        public void render(DrawContext c, int mouseX, int mouseY, float delta) {
            // No blur call: avoids the 1.21.11 "Can only blur once per frame" crash.
            c.fill(0, 0, width, height, 0xE9060912);
            panel(c, panelX, panelY, panelW, panelH, 0xF20D1422, 0xFF334B6C);
            c.fill(panelX + 1, panelY + 1, panelX + panelW - 1, panelY + 58, 0xFF111C2D);
            c.fill(panelX + 1, panelY + 56, panelX + panelW - 1, panelY + 59, 0xFF27D7FF);
            c.fill(panelX + 18, panelY + 15, panelX + 22, panelY + 43, 0xFF27D7FF);
            c.fill(panelX + 25, panelY + 15, panelX + 27, panelY + 43, 0xFF8B5CFF);
            c.drawTextWithShadow(textRenderer, Text.literal("GAMMA UTILITY"), panelX + 38, panelY + 13, 0xFFFFFFFF);
            c.drawTextWithShadow(textRenderer, Text.literal("ADVANCED MACRO STUDIO  //  MINECRAFT 1.21.11"), panelX + 38, panelY + 29, 0xFF91A9C7);
            c.drawTextWithShadow(textRenderer, Text.literal("● ONLINE"), panelX + panelW - 78, panelY + 20, 0xFF62E6A8);

            int leftX = panelX + 18;
            int rightX = panelX + 286;
            panel(c, leftX, panelY + 70, 254, 164, 0xFF121E30, 0xFF315477);
            panel(c, rightX, panelY + 70, panelW - 304, 164, 0xFF121E30, 0xFF51417B);
            panel(c, panelX + 18, panelY + 244, panelW - 36, 38, 0xFF101A29, 0xFF293C55);

            c.drawTextWithShadow(textRenderer, Text.literal("01  //  MACRO INPUT"), leftX + 12, panelY + 78, 0xFF50DFFF);
            c.drawTextWithShadow(textRenderer, Text.literal("02  //  SPEED CONTROL"), rightX + 12, panelY + 78, 0xFFB69AFF);
            c.drawTextWithShadow(textRenderer, Text.literal("TRIGGER KEY"), leftX + 12, panelY + 112, 0xFFB7C8DE);
            c.drawTextWithShadow(textRenderer, Text.literal("ACTION SEQUENCE"), leftX + 12, panelY + 132, 0xFFB7C8DE);
            c.drawTextWithShadow(textRenderer, Text.literal("MIN TICKS"), rightX + 2, panelY + 120, 0xFFB7C8DE);
            c.drawTextWithShadow(textRenderer, Text.literal("MAX TICKS"), rightX + 134, panelY + 120, 0xFFB7C8DE);

            String sequence = actions.isEmpty() ? "EMPTY  //  ADD INPUTS BELOW" : "";
            if (!actions.isEmpty()) {
                StringBuilder b = new StringBuilder();
                int count = Math.min(actions.size(), 5);
                for (int i = 0; i < count; i++) {
                    if (i > 0) b.append("  >  ");
                    b.append(actionName(actions.get(i)));
                }
                if (actions.size() > count) b.append("  +").append(actions.size() - count).append(" MORE");
                sequence = b.toString();
            }
            c.drawTextWithShadow(textRenderer, Text.literal(sequence), leftX + 12, panelY + 153, 0xFFEAF5FF);
            c.drawTextWithShadow(textRenderer, Text.literal("ACTIONS  " + actions.size()), leftX + 12, panelY + 214, 0xFF62E6A8);
            c.drawTextWithShadow(textRenderer, Text.literal("LOWER TICK DELAY = FASTER INPUT CYCLE"), rightX + 2, panelY + 214, 0xFF91A9C7);
            c.drawTextWithShadow(textRenderer, Text.literal("STATUS  /  " + status), panelX + 30, panelY + 258, 0xFF62E6A8);
            c.drawTextWithShadow(textRenderer, Text.literal("RIGHT ALT  •  OPEN     ESC  •  CLOSE"), panelX + 30, panelY + panelH - 26, 0xFF8EA3BE);
            super.render(c, mouseX, mouseY, delta);
        }

        @Override
        public boolean shouldPause() { return false; }
    }
}

