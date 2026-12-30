package com.quickcastpvp.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.quickcastpvp.logic.*;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Reader;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.StandardCopyOption;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public class QuickCastConfig {
    public static final int CURRENT_CONFIG_VERSION = 2;
    private static final Logger LOGGER = LoggerFactory.getLogger("QuickCastPvP");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "quickcastpvp.json";
    private static QuickCastConfig INSTANCE = new QuickCastConfig();

    public int configVersion = CURRENT_CONFIG_VERSION;

    public PearlConfig pearl = new PearlConfig();
    public WindChargeConfig windCharge = new WindChargeConfig();
    public EndCrystalConfig endCrystal = new EndCrystalConfig();
    public AfterUseBehavior afterUseBehavior = AfterUseBehavior.RESTORE;
    public boolean requireHotbarOnly = true;
    public int cooldownMs = 120;
    public FeedbackStyle feedbackStyle = FeedbackStyle.ACTION_BAR;
    public int highPingGuardMs = 250;
    public int lowStockWarningThreshold = 1;
    public boolean allowWhileScreenOpen = false;

    public static class ActionConfig {
        public boolean enabled = true;
        public int cooldownOverrideMs = -1; // -1 = inherit global cooldownMs
        public TriggerMode triggerMode = TriggerMode.PRESS;
    }

    public static class PearlConfig extends ActionConfig {
    }

    public static class WindChargeConfig extends ActionConfig {
    }

    public static class EndCrystalConfig extends ActionConfig {
        public CrystalPlaceMode crystalPlaceMode = CrystalPlaceMode.TRY_PLACE;
    }

    public static QuickCastConfig get() {
        if (INSTANCE == null) {
            INSTANCE = new QuickCastConfig();
        }
        return INSTANCE;
    }

    public static void setInstance(QuickCastConfig config) {
        INSTANCE = config != null ? config : new QuickCastConfig();
    }

    public ActionConfig getActionConfig(QuickCastAction action) {
        if (action == null) return pearl;
        return switch (action) {
            case PEARL -> pearl != null ? pearl : (pearl = new PearlConfig());
            case WIND_CHARGE -> windCharge != null ? windCharge : (windCharge = new WindChargeConfig());
            case END_CRYSTAL -> endCrystal != null ? endCrystal : (endCrystal = new EndCrystalConfig());
        };
    }

    public boolean isActionEnabled(QuickCastAction action) {
        if (action == null) return false;
        return getActionConfig(action).enabled;
    }

    public int getEffectiveCooldownMs(QuickCastAction action) {
        ActionConfig ac = getActionConfig(action);
        if (ac != null && ac.cooldownOverrideMs >= 0) {
            return ac.cooldownOverrideMs;
        }
        return cooldownMs;
    }

    public TriggerMode getTriggerMode(QuickCastAction action) {
        ActionConfig ac = getActionConfig(action);
        if (ac != null && ac.triggerMode != null) {
            return ac.triggerMode;
        }
        return TriggerMode.PRESS;
    }

    public static Path getConfigFile() {
        try {
            return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
        } catch (Throwable t) {
            return Path.of(FILE_NAME);
        }
    }

    public static void load() {
        Path configFile = getConfigFile();
        if (!Files.exists(configFile)) {
            LOGGER.info("[QuickCast PvP] Config file not found, creating default config at {}", configFile);
            INSTANCE = new QuickCastConfig();
            save();
            return;
        }

        try {
            String jsonContent = Files.readString(configFile);
            MigrationResult result = loadAndMigrate(jsonContent);
            INSTANCE = result.config();
            if (result.migrated()) {
                LOGGER.info("[QuickCast PvP] Config file migrated from version {} to {}. Saving updated schema.",
                        result.originalVersion(), CURRENT_CONFIG_VERSION);
                save();
            } else {
                LOGGER.info("[QuickCast PvP] Loaded configuration successfully (version {}).", INSTANCE.configVersion);
            }
        } catch (Exception e) {
            LOGGER.error("[QuickCast PvP] Failed to read config file. Reverting to defaults to prevent crash.", e);
            INSTANCE = new QuickCastConfig();
            try {
                Files.copy(configFile, configFile.resolveSibling(configFile.getFileName() + ".corrupt." + System.currentTimeMillis() + ".bak"));
                save();
            } catch (IOException backupError) {
                LOGGER.error("Could not back up corrupt configuration; preserving the original", backupError);
            }
        }
    }

    public static void save() {
        try { saveToFile(getConfigFile()); }
        catch (IOException e) { LOGGER.error("Failed to save active configuration", e); }
    }

    public static void saveToFile(Path targetPath) throws IOException {
        Path target = targetPath.toAbsolutePath();
        Files.createDirectories(target.getParent());
        Path temporary = Files.createTempFile(target.getParent(), "quickcastpvp-", ".tmp");
        try {
            INSTANCE.validateAndSanitize();
            Files.writeString(temporary, GSON.toJson(INSTANCE));
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public record MigrationResult(QuickCastConfig config, boolean migrated, int originalVersion) {}

    /**
     * Parses JSON and migrates older config formats (v1 -> v2) if necessary.
     */
    public static MigrationResult loadAndMigrate(String json) {
        if (json == null || json.trim().isEmpty()) {
            throw new IllegalArgumentException("Configuration must contain a JSON object");
        }

        JsonObject root;
        try {
            root = JsonParser.parseString(json).getAsJsonObject();
        } catch (Exception e) {
            LOGGER.warn("[QuickCast PvP] Corrupt JSON encountered. Falling back to defaults.", e);
            throw new IllegalArgumentException("Configuration must contain a JSON object");
        }

        int originalVersion = 1;
        if (root.has("configVersion") && !root.get("configVersion").isJsonNull()) {
            try {
                originalVersion = root.get("configVersion").getAsInt();
            } catch (Exception ignored) {}
        }

        boolean needsMigration = originalVersion < CURRENT_CONFIG_VERSION;

        // Migration step: map legacy showChatFeedback boolean to feedbackStyle enum
        if (root.has("showChatFeedback") && !root.has("feedbackStyle")) {
            boolean showFeedback = root.get("showChatFeedback").getAsBoolean();
            FeedbackStyle style = showFeedback ? FeedbackStyle.ACTION_BAR : FeedbackStyle.NONE;
            root.addProperty("feedbackStyle", style.name());
            needsMigration = true;
        }

        QuickCastConfig config = GSON.fromJson(root, QuickCastConfig.class);
        if (config == null) {
            config = new QuickCastConfig();
        }

        config.validateAndSanitize();
        config.configVersion = CURRENT_CONFIG_VERSION;

        return new MigrationResult(config, needsMigration, originalVersion);
    }

    public void validateAndSanitize() {
        if (pearl == null) pearl = new PearlConfig();
        if (windCharge == null) windCharge = new WindChargeConfig();
        if (endCrystal == null) endCrystal = new EndCrystalConfig();
        if (endCrystal.crystalPlaceMode == null) endCrystal.crystalPlaceMode = CrystalPlaceMode.TRY_PLACE;
        if (afterUseBehavior == null) afterUseBehavior = AfterUseBehavior.RESTORE;
        if (feedbackStyle == null) feedbackStyle = FeedbackStyle.ACTION_BAR;

        if (cooldownMs < 0) cooldownMs = 0;
        if (cooldownMs > 2000) cooldownMs = 2000;

        if (highPingGuardMs < 0) highPingGuardMs = 0;
        if (highPingGuardMs > 1000) highPingGuardMs = 1000;

        if (lowStockWarningThreshold < 0) lowStockWarningThreshold = 0;
        if (lowStockWarningThreshold > 8) lowStockWarningThreshold = 8;

        sanitizeAction(pearl);
        sanitizeAction(windCharge);
        sanitizeAction(endCrystal);

        // requireHotbarOnly is forced true in Phase 1 per spec constraint
        requireHotbarOnly = true;
    }

    private void sanitizeAction(ActionConfig ac) {
        if (ac.triggerMode == null) ac.triggerMode = TriggerMode.PRESS;
        if (ac.cooldownOverrideMs < -1) ac.cooldownOverrideMs = -1;
        if (ac.cooldownOverrideMs > 2000) ac.cooldownOverrideMs = 2000;
    }
}
