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

        boolean triggerDown = triggerKey >= 0
                && GLFW.glfwGetKey(window, triggerKey) == GLFW.GLFW_PRESS;
        boolean triggerPressed = triggerDown && !triggerWasDown;
        triggerWasDown = triggerDown;

        if (triggerPressed && !actions.isEmpty() && !macroRunning) {
            macroRunning = true;
            actionIndex = 0;
            waitTicks = 0;
            chosenDelay = chooseDelay();
            actionIsPressed = false;
            activeInput = null;
        }

        if (!macroRunning) return;

        // Release each simulated key/button before moving to the next action.
        if (actionIsPressed) {
            if (activeInput != null) KeyBinding.setKeyPressed(activeInput, false);
            activeInput = null;
            actionIsPressed = false;
            chosenDelay = chooseDelay();
            waitTicks = 0;
            return;
        }

        if (waitTicks++ < chosenDelay) return;
        waitTicks = 0;

        if (actionIndex >= actions.size()) {
            stopMacro();
            return;
        }

        String action = actions.get(actionIndex++);
        try {
            String[] parts = action.split(":", 2);
            if (parts.length != 2) throw new IllegalArgumentException("Bad action");
            int code = Integer.parseInt(parts[1]);
            InputUtil.Type type = parts[0].equals("M")
                    ? InputUtil.Type.MOUSE : InputUtil.Type.KEYSYM;
            activeInput = type.createFromCode(code);
            KeyBinding.setKeyPressed(activeInput, true);
            KeyBinding.onKeyPressed(activeInput);
            actionIsPressed = true;
        } catch (RuntimeException ignored) {
            activeInput = null;
        }

        if (actionIndex >= actions.size() && !actionIsPressed) stopMacro();
    }

    private static int chooseDelay() {
        int min = Math.max(0, minDelay);
        int max = Math.max(min, maxDelay);
        return randomDelay ? ThreadLocalRandom.current().nextInt(min, max + 1) : min;
    }

    private static void stopMacro() {
        if (activeInput != null) KeyBinding.setKeyPressed(activeInput, false);
        activeInput = null;
        macroRunning = false;
        actionIsPressed = false;
        actionIndex = 0;
        waitTicks = 0;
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
                properties.store(out, "Gamma Utility Custom Macro settings");
            }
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
            return code == GLFW.GLFW_MOUSE_BUTTON_LEFT ? "Left Click" : "Right Click";
        }
        return "Key: " + keyName(code);
    }

    private static class MacroScreen extends Screen {
        private TextFieldWidget minField;
        private TextFieldWidget maxField;
        private ButtonWidget triggerButton;
        private boolean waitingForTrigger;
        private boolean waitingForAction;
        private String status = "";

        protected MacroScreen() {
            super(Text.literal("Custom Macro Builder"));
        }

        @Override
        protected void init() {
            int center = width / 2;
            int left = center - 145;

            triggerButton = addDrawableChild(ButtonWidget.builder(
                    Text.literal("Trigger: " + keyName(triggerKey)), button -> {
                        waitingForTrigger = true;
                        waitingForAction = false;
                        status = "Press a keyboard key for the macro trigger";
                    }).dimensions(left, 42, 290, 20).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("+ Add Keyboard Action"), button -> {
                waitingForAction = true;
                waitingForTrigger = false;
                status = "Press any keyboard key to add it";
            }).dimensions(left, 68, 140, 20).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("+ Left Click"), button -> {
                actions.add("M:" + GLFW.GLFW_MOUSE_BUTTON_LEFT);
                saveConfig();
                status = "Added Left Click";
            }).dimensions(left + 150, 68, 140, 20).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("+ Right Click"), button -> {
                actions.add("M:" + GLFW.GLFW_MOUSE_BUTTON_RIGHT);
                saveConfig();
                status = "Added Right Click";
            }).dimensions(left, 94, 140, 20).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("Remove Last Action"), button -> {
                if (!actions.isEmpty()) actions.remove(actions.size() - 1);
                saveConfig();
                status = "Removed last action";
            }).dimensions(left + 150, 94, 140, 20).build());

            addDrawableChild(ButtonWidget.builder(
                    Text.literal("Delay: " + (randomDelay ? "RANDOM" : "FIXED")), button -> {
                        randomDelay = !randomDelay;
                        button.setMessage(Text.literal("Delay: " + (randomDelay ? "RANDOM" : "FIXED")));
                        saveConfig();
                    }).dimensions(left, 151, 140, 20).build());

            minField = new TextFieldWidget(textRenderer, left + 70, 178, 70, 20, Text.literal("Min"));
            minField.setText(Integer.toString(minDelay));
            minField.setPlaceholder(Text.literal("Min ticks"));
            addDrawableChild(minField);

            maxField = new TextFieldWidget(textRenderer, left + 220, 178, 70, 20, Text.literal("Max"));
            maxField.setText(Integer.toString(maxDelay));
            maxField.setPlaceholder(Text.literal("Max ticks"));
            addDrawableChild(maxField);

            addDrawableChild(ButtonWidget.builder(Text.literal("Save Settings"), button -> saveFields())
                    .dimensions(left, 207, 140, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Clear Actions"), button -> {
                actions.clear();
                saveConfig();
                status = "Actions cleared";
            }).dimensions(left + 150, 207, 140, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Done"), button -> {
                saveFields();
                client.setScreen(null);
            }).dimensions(center - 60, 238, 120, 20).build());
        }

        private void saveFields() {
            try {
                minDelay = Math.max(0, Integer.parseInt(minField.getText().trim()));
                maxDelay = Math.max(minDelay, Integer.parseInt(maxField.getText().trim()));
                saveConfig();
                status = "Settings saved";
            } catch (NumberFormatException exception) {
                status = "Enter valid whole numbers for delay";
            }
        }

        @Override
        public boolean keyPressed(net.minecraft.client.input.KeyInput input) {
            int key = input.key();
            if (waitingForTrigger) {
                if (key != GLFW.GLFW_KEY_ESCAPE) triggerKey = key;
                waitingForTrigger = false;
                triggerButton.setMessage(Text.literal("Trigger: " + keyName(triggerKey)));
                status = "Trigger set to " + keyName(triggerKey);
                saveConfig();
                return true;
            }
            if (waitingForAction) {
                if (key != GLFW.GLFW_KEY_ESCAPE) {
                    actions.add("K:" + key);
                    saveConfig();
                    status = "Keyboard action added";
                }
                waitingForAction = false;
                return true;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                saveFields();
                close();
                return true;
            }
            return super.keyPressed(input);
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            // Draw a translucent panel directly. Calling renderBackground here
            // triggers the blur pass, which can run twice in one frame on 1.21.11.
            context.fill(0, 0, this.width, this.height, 0xC0101010);
            super.render(context, mouseX, mouseY, delta);
            context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 18, 0xFFFFFF);
            context.drawTextWithShadow(textRenderer, Text.literal("Actions (in order):"), width / 2 - 145, 121, 0xFFFFFF);
            int y = 134;
            int shown = Math.min(actions.size(), 3);
            for (int i = 0; i < shown; i++) {
                context.drawTextWithShadow(textRenderer,
                        Text.literal((i + 1) + ". " + actionName(actions.get(i))), width / 2 - 145, y, 0xD0D0D0);
                y += 12;
            }
            if (actions.size() > 3) {
                context.drawTextWithShadow(textRenderer,
                        Text.literal("... and " + (actions.size() - 3) + " more"), width / 2 - 145, y, 0xAAAAAA);
            }
            context.drawTextWithShadow(textRenderer, Text.literal("Min ticks"), width / 2 - 145, 183, 0xFFFFFF);
            context.drawTextWithShadow(textRenderer, Text.literal("Max ticks"), width / 2 + 5, 183, 0xFFFFFF);
            if (!status.isEmpty()) {
                context.drawCenteredTextWithShadow(textRenderer,
                        Text.literal(status), width / 2, height - 18, 0xFFFF55);
            }
        }

        @Override
        public boolean shouldPause() {
            return false;
        }
    }
}
