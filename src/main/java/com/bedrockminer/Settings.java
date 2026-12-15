package com.bedrockminer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class Settings {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("bedrockminer.json");
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    public static final Settings INSTANCE = load();

    public boolean enabled = true;
    public boolean automatic = true;
    public boolean switchTool = true;
    public boolean cleanup = true;
    public boolean batch = false;
    public boolean highlight = true;
    public boolean showProgress = true;
    public long successes;
    public transient boolean saveFailed;

    private static Settings load() {
        if (Files.exists(FILE)) {
            try (var reader = Files.newBufferedReader(FILE)) {
                Settings settings = JSON.fromJson(reader, Settings.class);
                if (settings != null) return settings;
            } catch (IOException | JsonParseException e) {
                System.err.println("Bedrock Miner: " + e.getMessage());
            }
        }
        return new Settings();
    }

    public void save() {
        Path temp = FILE.resolveSibling("bedrockminer.json.tmp");
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(temp, JSON.toJson(this));
            Files.move(temp, FILE, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            saveFailed = false;
        } catch (IOException e) {
            saveFailed = true;
            System.err.println("Bedrock Miner: " + e.getMessage());
        }
    }
}
