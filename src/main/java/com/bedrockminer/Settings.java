package com.bedrockminer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class Settings {
    private static final System.Logger LOG = System.getLogger("BedrockMiner");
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
    private transient boolean backupRequired;

    private static Settings load() {
        if (Files.notExists(FILE)) return new Settings();
        try (var reader = Files.newBufferedReader(FILE)) {
            Settings settings = JSON.fromJson(reader, Settings.class);
            if (settings != null) return settings;
        } catch (IOException | JsonParseException e) {
            LOG.log(System.Logger.Level.WARNING, "Unable to read " + FILE, e);
        }
        Settings defaults = new Settings();
        defaults.backupRequired = true;
        return defaults;
    }

    public void save() {
        try {
            Files.createDirectories(FILE.getParent());
            if (backupRequired && Files.exists(FILE)) {
                Files.copy(FILE, FILE.resolveSibling("bedrockminer-" + System.currentTimeMillis() + ".json.bak"));
                backupRequired = false;
            }
            Path temp = Files.createTempFile(FILE.getParent(), "bedrockminer-", ".tmp");
            try {
                Files.writeString(temp, JSON.toJson(this));
                try {
                    Files.move(temp, FILE, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException unsupported) {
                    Files.move(temp, FILE, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temp);
            }
            saveFailed = false;
        } catch (IOException e) {
            saveFailed = true;
            LOG.log(System.Logger.Level.WARNING, "Unable to save " + FILE, e);
        }
    }
}
