package com.example.flatbedrock;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;

public class FlatBedrockEspClient implements ClientModInitializer {
    public static final String MOD_ID = "flatbedrockesp";
    public static final FormationManager MANAGER = new FormationManager();

    private static KeyBinding toggleKey;
    private static KeyBinding depthKey;

    @Override
    public void onInitializeClient() {
        EspConfig.load();

        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.flatbedrockesp.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_B, "category.flatbedrockesp"));
        depthKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.flatbedrockesp.depth", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_N, "category.flatbedrockesp"));

        ClientChunkEvents.CHUNK_LOAD.register((world, chunk) -> {
            int cx = chunk.getPos().getStartX() >> 4;
            int cz = chunk.getPos().getStartZ() >> 4;
            MANAGER.markDirty3x3(cx, cz);
        });
        ClientChunkEvents.CHUNK_UNLOAD.register((world, chunk) -> {
            int cx = chunk.getPos().getStartX() >> 4;
            int cz = chunk.getPos().getStartZ() >> 4;
            MANAGER.onChunkUnload(cx, cz);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> MANAGER.clear());

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleKey.wasPressed()) {
                EspConfig cfg = EspConfig.INSTANCE;
                cfg.enabled = !cfg.enabled;
                if (cfg.enabled) MANAGER.rescanAllNearby();
                EspConfig.save();
                status(client, "Flat Bedrock ESP: ", cfg.enabled);
            }
            while (depthKey.wasPressed()) {
                EspConfig cfg = EspConfig.INSTANCE;
                cfg.seeThroughBlocks = !cfg.seeThroughBlocks;
                EspConfig.save();
                if (client.player != null) {
                    client.player.sendMessage(Text.literal("See-through: ")
                            .append(Text.literal(cfg.seeThroughBlocks ? "ON" : "OFF")
                                    .formatted(cfg.seeThroughBlocks ? Formatting.GREEN : Formatting.RED)), true);
                }
            }
            MANAGER.tick(client);
        });

        WorldRenderEvents.AFTER_TRANSLUCENT.register(EspRenderer::render);
    }

    public static void onBlockChanged(net.minecraft.util.math.BlockPos pos) {
        MANAGER.onBlockChanged(pos);
    }

    private static void status(MinecraftClient client, String label, boolean on) {
        if (client.player == null) return;
        client.player.sendMessage(Text.literal(label)
                .append(Text.literal(on ? "ON" : "OFF").formatted(on ? Formatting.GREEN : Formatting.RED)), true);
    }
}
