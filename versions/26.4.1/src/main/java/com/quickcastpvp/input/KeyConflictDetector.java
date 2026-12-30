package com.quickcastpvp.input;

import com.mojang.blaze3d.platform.InputConstants;
import com.quickcastpvp.logic.QuickCastAction;
import com.quickcastpvp.logic.QuickCastEngine;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

public class KeyConflictDetector {
    private static final Logger LOGGER = LoggerFactory.getLogger("QuickCastPvP");
    private static final Set<String> WARNED_PRESSES = new HashSet<>();

    /**
     * Finds all other registered KeyMappings that share the exact same bound key as the target mapping.
     */
    public static List<KeyMapping> findConflicts(KeyMapping targetMapping) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.options == null || client.options.keyMappings == null) {
            return Collections.emptyList();
        }
        return findConflicts(targetMapping, Arrays.asList(client.options.keyMappings));
    }

    /**
     * Pure logic method for conflict scanning across a list of key mappings (enables unit testing).
     */
    public static List<KeyMapping> findConflicts(KeyMapping targetMapping, Collection<KeyMapping> allMappings) {
        if (targetMapping == null || allMappings == null) {
            return Collections.emptyList();
        }

        InputConstants.Key targetKey = getBoundKey(targetMapping);
        if (targetKey == null || targetKey.equals(InputConstants.UNKNOWN) || targetKey.getValue() == -1) {
            return Collections.emptyList(); // Unbound keys do not conflict
        }

        List<KeyMapping> conflicts = new ArrayList<>();
        for (KeyMapping other : allMappings) {
            if (other == null || other == targetMapping) {
                continue;
            }
            InputConstants.Key otherKey = getBoundKey(other);
            if (otherKey != null && targetKey.equals(otherKey)) {
                conflicts.add(other);
            }
        }
        return conflicts;
    }

    private static InputConstants.Key getBoundKey(KeyMapping mapping) {
        try {
            return KeyMappingHelper.getBoundKeyOf(mapping);
        } catch (Throwable t) {
            return InputConstants.UNKNOWN;
        }
    }

    /**
     * Scans all QuickCast keybindings and logs clear warnings if collisions exist.
     */
    public static void scanAndLogStartupConflicts() {
        checkAndLog("Quick Ender Pearl", QuickCastKeybinds.keyPearl);
        checkAndLog("Quick Wind Charge", QuickCastKeybinds.keyWindCharge);
        checkAndLog("Quick End Crystal", QuickCastKeybinds.keyEndCrystal);
    }

    private static void checkAndLog(String actionName, KeyMapping mapping) {
        if (mapping == null) return;
        List<KeyMapping> conflicts = findConflicts(mapping);
        if (!conflicts.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < conflicts.size(); i++) {
                if (i > 0) sb.append(", ");
                sb.append("'").append(conflicts.get(i).getName()).append("'");
            }
            LOGGER.warn("[QuickCast PvP] Keybinding conflict! {} is bound to the same key as: {}", actionName, sb);
        }
    }

    /**
     * Returns a localized warning Component for YACL UI banners if a conflict exists, or null if none.
     */
    public static Component getConflictBanner(KeyMapping mapping) {
        List<KeyMapping> conflicts = findConflicts(mapping);
        if (conflicts.isEmpty()) {
            return null;
        }

        KeyMapping firstConflict = conflicts.get(0);
        Component conflictingName = Component.translatable(firstConflict.getName());
        return Component.translatable("quickcastpvp.conflict.banner", conflictingName);
    }

    /**
     * Triggers a one-time action-bar notice the first time a conflicting key is pressed.
     */
    public static void checkOneTimePressNotice(Minecraft client, QuickCastAction action, KeyMapping mapping) {
        if (client == null || action == null || mapping == null) {
            return;
        }
        if (WARNED_PRESSES.contains(action.name())) {
            return;
        }

        List<KeyMapping> conflicts = findConflicts(mapping);
        if (!conflicts.isEmpty()) {
            WARNED_PRESSES.add(action.name());
            KeyMapping firstConflict = conflicts.get(0);
            Component notice = Component.translatable(
                    "quickcastpvp.conflict.notice",
                    Component.translatable(mapping.getName()),
                    Component.translatable(firstConflict.getName())
            );
            QuickCastEngine.showActionBarFeedback(client, notice);
        }
    }

    public static void resetWarnedPresses() {
        WARNED_PRESSES.clear();
    }
}
