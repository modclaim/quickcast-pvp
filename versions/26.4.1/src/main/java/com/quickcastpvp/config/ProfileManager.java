package com.quickcastpvp.config;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ProfileManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("QuickCastPvP");

    public static Path getProfilesDir() {
        try {
            return FabricLoader.getInstance().getConfigDir().resolve("quickcastpvp").resolve("profiles");
        } catch (Throwable t) {
            return Path.of("quickcastpvp", "profiles");
        }
    }

    public static List<String> listProfiles() {
        Path dir = getProfilesDir();
        if (!Files.exists(dir)) {
            return Collections.emptyList();
        }

        List<String> profiles = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.json")) {
            for (Path entry : stream) {
                String fileName = entry.getFileName().toString();
                if (fileName.endsWith(".json")) {
                    profiles.add(fileName.substring(0, fileName.length() - 5));
                }
            }
        } catch (IOException e) {
            LOGGER.error("[QuickCast PvP] Failed to list profiles in {}", dir, e);
        }
        Collections.sort(profiles);
        return profiles;
    }

    public static boolean saveProfile(String profileName) {
        if (profileName == null || profileName.trim().isEmpty()) {
            return false;
        }

        String safeName = sanitizeName(profileName);
        if (safeName.isEmpty()) {
            return false;
        }
        Path targetPath = getProfilesDir().resolve(safeName + ".json");
        try {
            QuickCastConfig.saveToFile(targetPath);
            LOGGER.info("[QuickCast PvP] Saved profile '{}' to {}", safeName, targetPath);
            return true;
        } catch (Exception e) {
            LOGGER.error("[QuickCast PvP] Failed to save profile '{}'", safeName, e);
            return false;
        }
    }

    public static boolean loadProfile(String profileName) {
        if (profileName == null || profileName.trim().isEmpty()) {
            return false;
        }

        String safeName = sanitizeName(profileName);
        if (safeName.isEmpty()) {
            return false;
        }
        Path targetPath = getProfilesDir().resolve(safeName + ".json");
        if (!Files.exists(targetPath)) {
            LOGGER.warn("[QuickCast PvP] Profile '{}' not found at {}", safeName, targetPath);
            return false;
        }

        try {
            String json = Files.readString(targetPath);
            QuickCastConfig.MigrationResult result = QuickCastConfig.loadAndMigrate(json);
            QuickCastConfig previous = QuickCastConfig.get();
            QuickCastConfig.setInstance(result.config());
            try {
                QuickCastConfig.saveToFile(QuickCastConfig.getConfigFile());
            } catch (Exception writeError) {
                QuickCastConfig.setInstance(previous);
                throw writeError;
            }
            LOGGER.info("[QuickCast PvP] Successfully loaded profile '{}' (version {}).",
                    safeName, result.config().configVersion);
            return true;
        } catch (Exception e) {
            LOGGER.error("[QuickCast PvP] Failed to load profile '{}'", safeName, e);
            return false;
        }
    }

    public static String sanitizeName(String name) {
        if (name == null) {
            return "";
        }
        String sanitized = name.trim().replaceAll("[^a-zA-Z0-9._\\-]+", "_");
        return sanitized.replaceAll("^_+|_+$", "");
    }
}
