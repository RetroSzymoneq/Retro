package com.example.flatbedrock;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Saved to .minecraft/config/flatbedrockesp.json - edit and restart (or toggle in game with keybinds). */
public final class EspConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("flatbedrockesp.json");

    public static EspConfig INSTANCE = new EspConfig();

    public boolean enabled = true;

    public int chunkRadius = 4;
    public int scanMinY = -64;
    public int scanMaxY = -60;
    public boolean requireAirAbove = true;
    public int airAboveBlocks = 1;
    public boolean show1x3 = true;
    public boolean show1x4 = true;
    public int maxScansPerTick = 2;
    public int periodicRescanTicks = 0;

    public float lineWidth = 2.5f;
    public boolean seeThroughBlocks = true;
    public int color1x3 = 0x00FF00;
    public int color1x4 = 0x00FFFF;
    public float alpha = 1.0f;

    public static void load() {
        if (Files.exists(PATH)) {
            try (Reader r = Files.newBufferedReader(PATH)) {
                EspConfig loaded = GSON.fromJson(r, EspConfig.class);
                if (loaded != null) INSTANCE = loaded;
            } catch (Exception e) {
                System.err.println("[FlatBedrockESP] Failed to read config, using defaults: " + e);
            }
        }
        INSTANCE.chunkRadius = Math.max(1, Math.min(16, INSTANCE.chunkRadius));
        INSTANCE.maxScansPerTick = Math.max(1, INSTANCE.maxScansPerTick);
        INSTANCE.airAboveBlocks = Math.max(1, INSTANCE.airAboveBlocks);
        save();
    }

    public static void save() {
        try (Writer w = Files.newBufferedWriter(PATH)) {
            GSON.toJson(INSTANCE, w);
        } catch (IOException e) {
            System.err.println("[FlatBedrockESP] Failed to save config: " + e);
        }
    }
}
