package com.quickcastpvp;

import com.quickcastpvp.config.ProfileManager;
import com.quickcastpvp.config.QuickCastConfig;
import com.quickcastpvp.logic.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class QuickCastLogicTest {

    private TestInventoryAdapter testInventory;
    private QuickCastEngine engine;

    @BeforeEach
    void setUp() {
        testInventory = new TestInventoryAdapter(0);
        engine = new QuickCastEngine();
        QuickCastConfig.setInstance(new QuickCastConfig());
    }

    @Test
    @DisplayName("Hotbar search finds first matching item in slots 0..8")
    void testHotbarSearchFindsItem() {
        // Place Pearl at slot 4 and slot 7
        testInventory.setItem(4, QuickCastAction.PEARL);
        testInventory.setItem(7, QuickCastAction.PEARL);

        int foundSlot = engine.findHotbarSlot(testInventory, QuickCastAction.PEARL);
        assertEquals(4, foundSlot, "Should find the first matching slot in order (0..8)");
    }

    @Test
    @DisplayName("Hotbar search returns -1 when item is not in hotbar")
    void testHotbarSearchMiss() {
        testInventory.setItem(2, QuickCastAction.WIND_CHARGE);

        int foundSlot = engine.findHotbarSlot(testInventory, QuickCastAction.PEARL);
        assertEquals(-1, foundSlot, "Should return -1 when target item is not in hotbar");
    }

    @Test
    @DisplayName("CooldownTracker respects global cooldown and monotonic nanoTime")
    void testCooldownTrackerSuccess() {
        CooldownTracker tracker = new CooldownTracker();
        long t0 = 1_000_000_000L; // 1 second

        assertTrue(tracker.canAct(t0), "Should be ready initially");

        tracker.triggerSuccess(t0, 120); // 120 ms
        assertFalse(tracker.canAct(t0 + 50_000_000L), "Should be blocked after 50ms");
        assertFalse(tracker.canAct(t0 + 119_000_000L), "Should be blocked after 119ms");
        assertTrue(tracker.canAct(t0 + 120_000_000L), "Should be allowed at exactly 120ms");
        assertTrue(tracker.canAct(t0 + 200_000_000L), "Should be allowed after 120ms");
    }

    @Test
    @DisplayName("CooldownTracker applies shorter miss duration on item not found")
    void testCooldownTrackerMiss() {
        CooldownTracker tracker = new CooldownTracker();
        long t0 = 1_000_000_000L;

        tracker.triggerMiss(t0, 50); // 50 ms miss cooldown
        assertFalse(tracker.canAct(t0 + 20_000_000L), "Should be blocked during miss cooldown");
        assertTrue(tracker.canAct(t0 + 50_000_000L), "Should be ready after 50ms miss cooldown");
    }

    @Test
    @DisplayName("Restore state machine restores slot after 1 tick when untouched")
    void testRestoreStateMachineUntouched() {
        testInventory.setSelectedSlot(2); // Original slot is 2
        engine.scheduleRestore(2, 5);     // Temporarily switched to 5
        testInventory.setSelectedSlot(5);

        assertTrue(engine.isPendingRestore());
        assertEquals(5, testInventory.getSelectedSlot());

        // Tick 1
        engine.tick(testInventory);

        assertFalse(engine.isPendingRestore(), "Pending restore should be completed");
        assertEquals(2, testInventory.getSelectedSlot(), "Slot should be restored to original 2");
    }

    @Test
    @DisplayName("Restore state machine cancels restore if player manually changes slot")
    void testRestoreCancelledOnManualSlotChange() {
        testInventory.setSelectedSlot(1); // Original slot is 1
        engine.scheduleRestore(1, 4);     // Temporarily switched to 4
        testInventory.setSelectedSlot(4);

        // Player manually scrolls to slot 6 before restore tick fires
        testInventory.setSelectedSlot(6);

        // Tick fires
        engine.tick(testInventory);

        assertFalse(engine.isPendingRestore(), "Pending restore should be cleared");
        assertEquals(6, testInventory.getSelectedSlot(), "Slot should NOT be reverted to 1 because player changed it to 6");
    }

    @Test
    @DisplayName("Config sanitization clamps out-of-bounds values and fixes nulls")
    void testConfigSanitization() {
        QuickCastConfig config = new QuickCastConfig();
        config.pearl = null;
        config.endCrystal = null;
        config.cooldownMs = -50;
        config.afterUseBehavior = null;

        config.validateAndSanitize();

        assertNotNull(config.pearl);
        assertTrue(config.pearl.enabled);
        assertNotNull(config.endCrystal);
        assertEquals(CrystalPlaceMode.TRY_PLACE, config.endCrystal.crystalPlaceMode);
        assertEquals(0, config.cooldownMs, "Negative cooldown should clamp to 0");
        assertEquals(AfterUseBehavior.RESTORE, config.afterUseBehavior);
        assertTrue(config.requireHotbarOnly, "requireHotbarOnly must default to true");
    }

    @Test
    @DisplayName("Config JSON round-trips correctly to and from disk")
    void testConfigRoundTrip() throws Exception {
        java.nio.file.Path tempConfig = java.nio.file.Files.createTempFile("quickcast_test", ".json");
        com.google.gson.Gson gson = new com.google.gson.GsonBuilder().setPrettyPrinting().create();

        QuickCastConfig original = new QuickCastConfig();
        original.cooldownMs = 350;
        original.afterUseBehavior = AfterUseBehavior.KEEP_NEW_SLOT;
        original.feedbackStyle = FeedbackStyle.ALL;
        original.allowWhileScreenOpen = true;
        original.endCrystal.crystalPlaceMode = CrystalPlaceMode.PLACE_AT_CROSSHAIR_IF_POSSIBLE;
        original.pearl.enabled = false;

        try (java.io.Writer writer = java.nio.file.Files.newBufferedWriter(tempConfig)) {
            gson.toJson(original, writer);
        }

        QuickCastConfig loaded;
        try (java.io.Reader reader = java.nio.file.Files.newBufferedReader(tempConfig)) {
            loaded = gson.fromJson(reader, QuickCastConfig.class);
        }

        assertNotNull(loaded);
        loaded.validateAndSanitize();
        assertEquals(350, loaded.cooldownMs);
        assertEquals(AfterUseBehavior.KEEP_NEW_SLOT, loaded.afterUseBehavior);
        assertEquals(FeedbackStyle.ALL, loaded.feedbackStyle);
        assertTrue(loaded.allowWhileScreenOpen);
        assertEquals(CrystalPlaceMode.PLACE_AT_CROSSHAIR_IF_POSSIBLE, loaded.endCrystal.crystalPlaceMode);
        assertFalse(loaded.pearl.enabled);
        assertTrue(loaded.windCharge.enabled);

        java.nio.file.Files.deleteIfExists(tempConfig);
    }

    @Test
    @DisplayName("Corrupted config JSON gracefully recovers default configuration")
    void testCorruptedConfigRecovery() throws Exception {
        java.nio.file.Path tempConfig = java.nio.file.Files.createTempFile("quickcast_corrupt", ".json");
        java.nio.file.Files.writeString(tempConfig, "{ invalid json ::: \"broken\" ");

        com.google.gson.Gson gson = new com.google.gson.GsonBuilder().create();
        QuickCastConfig config;
        try (java.io.Reader reader = java.nio.file.Files.newBufferedReader(tempConfig)) {
            config = gson.fromJson(reader, QuickCastConfig.class);
        } catch (Exception e) {
            config = new QuickCastConfig(); // Fallback to defaults
        }

        assertNotNull(config);
        config.validateAndSanitize();
        assertEquals(120, config.cooldownMs);
        assertEquals(AfterUseBehavior.RESTORE, config.afterUseBehavior);
        assertTrue(config.pearl.enabled);

        java.nio.file.Files.deleteIfExists(tempConfig);
    }

    @Test
    @DisplayName("All three actions independently find items at various slot indices")
    void testAllThreeActions() {
        testInventory.setItem(0, QuickCastAction.PEARL);
        testInventory.setItem(5, QuickCastAction.WIND_CHARGE);
        testInventory.setItem(8, QuickCastAction.END_CRYSTAL);

        assertEquals(0, engine.findHotbarSlot(testInventory, QuickCastAction.PEARL));
        assertEquals(5, engine.findHotbarSlot(testInventory, QuickCastAction.WIND_CHARGE));
        assertEquals(8, engine.findHotbarSlot(testInventory, QuickCastAction.END_CRYSTAL));
    }

    @Test
    @DisplayName("Disabled action in config is completely ignored")
    void testDisabledAction() {
        QuickCastConfig config = QuickCastConfig.get();
        config.pearl.enabled = false;
        assertFalse(config.isActionEnabled(QuickCastAction.PEARL));

        config.windCharge.enabled = true;
        assertTrue(config.isActionEnabled(QuickCastAction.WIND_CHARGE));

        config.endCrystal.enabled = false;
        assertFalse(config.isActionEnabled(QuickCastAction.END_CRYSTAL));
    }

    @Test
    @DisplayName("Reset restore state clears any pending slot switches")
    void testResetRestoreState() {
        engine.scheduleRestore(0, 3);
        assertTrue(engine.isPendingRestore());

        engine.resetRestoreState();
        assertFalse(engine.isPendingRestore());
        assertEquals(-1, engine.getPendingOriginalSlot());
        assertEquals(-1, engine.getExpectedSwitchedSlot());
        assertEquals(0, engine.getRestoreTickCountdown());
    }

    @Test
    @DisplayName("v1.0.0 JSON migration converts showChatFeedback to feedbackStyle and fills v1.0.1 defaults")
    void testV1ToV2ConfigMigration() {
        String v1JsonTrue = """
                {
                  "pearl": { "enabled": true },
                  "windCharge": { "enabled": false },
                  "endCrystal": { "enabled": true, "crystalPlaceMode": "TRY_PLACE" },
                  "afterUseBehavior": "RESTORE",
                  "requireHotbarOnly": true,
                  "cooldownMs": 150,
                  "showChatFeedback": true,
                  "allowWhileScreenOpen": false
                }
                """;

        QuickCastConfig.MigrationResult resultTrue = QuickCastConfig.loadAndMigrate(v1JsonTrue);
        assertTrue(resultTrue.migrated(), "Should be marked as migrated");
        assertEquals(1, resultTrue.originalVersion());
        QuickCastConfig configTrue = resultTrue.config();
        assertEquals(2, configTrue.configVersion);
        assertEquals(FeedbackStyle.ACTION_BAR, configTrue.feedbackStyle, "showChatFeedback=true should map to ACTION_BAR");
        assertEquals(150, configTrue.cooldownMs);
        assertFalse(configTrue.windCharge.enabled, "Existing field value should be preserved");
        assertEquals(250, configTrue.highPingGuardMs, "v1.0.1 field should get default");
        assertEquals(1, configTrue.lowStockWarningThreshold, "v1.0.1 field should get default");
        assertEquals(TriggerMode.PRESS, configTrue.pearl.triggerMode, "Action triggerMode should default to PRESS");
        assertEquals(-1, configTrue.pearl.cooldownOverrideMs, "Action cooldownOverrideMs should default to -1");

        // Test showChatFeedback = false
        String v1JsonFalse = """
                {
                  "pearl": { "enabled": true },
                  "cooldownMs": 120,
                  "showChatFeedback": false
                }
                """;
        QuickCastConfig.MigrationResult resultFalse = QuickCastConfig.loadAndMigrate(v1JsonFalse);
        assertTrue(resultFalse.migrated());
        assertEquals(FeedbackStyle.NONE, resultFalse.config().feedbackStyle, "showChatFeedback=false should map to NONE");
    }

    @Test
    @DisplayName("Per-action cooldownOverrideMs overrides only the designated action")
    void testPerActionCooldownOverride() {
        QuickCastConfig config = QuickCastConfig.get();
        config.cooldownMs = 120;
        config.pearl.cooldownOverrideMs = 300;
        config.windCharge.cooldownOverrideMs = -1; // Inherit

        assertEquals(300, config.getEffectiveCooldownMs(QuickCastAction.PEARL), "Pearl should use override 300ms");
        assertEquals(120, config.getEffectiveCooldownMs(QuickCastAction.WIND_CHARGE), "Wind charge should inherit global 120ms");
        assertEquals(120, config.getEffectiveCooldownMs(QuickCastAction.END_CRYSTAL), "End crystal should inherit global 120ms");
    }

    @Test
    @DisplayName("Total hotbar stock counts items across all 0..8 slots accurately")
    void testTotalHotbarStockCounting() {
        testInventory.setItemCount(1, QuickCastAction.PEARL, 16);
        testInventory.setItemCount(4, QuickCastAction.PEARL, 2);
        testInventory.setItemCount(6, QuickCastAction.WIND_CHARGE, 4);

        assertEquals(18, engine.countTotalHotbarStock(testInventory, QuickCastAction.PEARL));
        assertEquals(4, engine.countTotalHotbarStock(testInventory, QuickCastAction.WIND_CHARGE));
        assertEquals(0, engine.countTotalHotbarStock(testInventory, QuickCastAction.END_CRYSTAL));
    }

    @Test
    @DisplayName("Real pending hold expires after three seconds and restores its original slot")
    void testHoldAndReleaseTimeout() throws Exception {
        long start = 10_000_000_000L;
        setHoldField("isHolding", true);
        setHoldField("heldAction", QuickCastAction.PEARL);
        setHoldField("holdStartNs", start);
        setHoldField("holdOriginalSlot", 0);
        setHoldField("holdSwitchedSlot", 3);
        testInventory.setSelectedSlot(3);
        engine.tick(testInventory, start + 2_000_000_000L);
        assertTrue(engine.isHolding());
        engine.tick(testInventory, start + 3_500_000_000L);
        assertFalse(engine.isHolding());
        assertEquals(0, testInventory.getSelectedSlot());
    }

    private void setHoldField(String name, Object value) throws Exception {
        var field = QuickCastEngine.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(engine, value);
    }

    @Test
    @DisplayName("Profile name sanitization removes illegal filesystem characters")
    void testProfileNameSanitization() {
        assertEquals("pvp_test_1", ProfileManager.sanitizeName("pvp test #1"));
        assertEquals("ranked_pvp-2026.cfg", ProfileManager.sanitizeName("ranked_pvp-2026.cfg"));
        assertEquals("custom_profile", ProfileManager.sanitizeName("  custom/profile!  "));
    }

    @Test
    void negativeMonotonicOriginAndOverflowAreSupported() {
        CooldownTracker tracker = new CooldownTracker();
        assertTrue(tracker.canAct(-1_000_000_000L));
        tracker.triggerSuccess(Long.MAX_VALUE - 10_000_000L, 50);
        assertFalse(tracker.canAct(Long.MAX_VALUE - 1));
        assertTrue(tracker.canAct(Long.MIN_VALUE + 40_000_000L));
        tracker.reset();
        assertTrue(tracker.canAct(Long.MIN_VALUE));
    }

    @Test
    void completedRestoreClearsAllState() {
        engine.scheduleRestore(1, 4);
        testInventory.setSelectedSlot(4);
        engine.tick(testInventory);
        assertEquals(1, testInventory.getSelectedSlot());
        assertEquals(-1, engine.getPendingOriginalSlot());
        assertEquals(-1, engine.getExpectedSwitchedSlot());
        assertEquals(0, engine.getRestoreTickCountdown());
    }

    @Test
    void failedUseRestoresEvenWhenKeepNewSlotIsConfigured() {
        QuickCastConfig config = QuickCastConfig.get();
        config.afterUseBehavior = AfterUseBehavior.KEEP_NEW_SLOT;
        testInventory.setSelectedSlot(5);
        engine.finishAttempt(config, 2, 5, false, QuickCastAction.PEARL);
        assertTrue(engine.isPendingRestore());
        engine.tick(testInventory);
        assertEquals(2, testInventory.getSelectedSlot());
    }

    @Test
    void successfulKeepNewSlotDoesNotScheduleRestore() {
        QuickCastConfig config = QuickCastConfig.get();
        config.afterUseBehavior = AfterUseBehavior.KEEP_NEW_SLOT;
        engine.finishAttempt(config, 2, 5, true, QuickCastAction.PEARL);
        assertFalse(engine.isPendingRestore());
    }

    @Test
    void corruptProfilesCannotSilentlyReplaceActiveSettingsWithDefaults() {
        assertThrows(IllegalArgumentException.class, () -> QuickCastConfig.loadAndMigrate("{ broken :::: "));
        assertThrows(IllegalArgumentException.class, () -> QuickCastConfig.loadAndMigrate("null"));
        assertThrows(IllegalArgumentException.class, () -> QuickCastConfig.loadAndMigrate("[]"));
        assertThrows(IllegalArgumentException.class, () -> QuickCastConfig.loadAndMigrate(""));
    }

    @Test
    void failedProfileWriteIsReported() throws Exception {
        java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("quickcast-save-test");
        java.nio.file.Path blocker = dir.resolve("blocker");
        java.nio.file.Files.writeString(blocker, "existing");
        assertThrows(java.io.IOException.class, () -> QuickCastConfig.saveToFile(blocker.resolve("profile.json")));
        assertEquals("existing", java.nio.file.Files.readString(blocker));
    }

    /**
     * In-memory mock adapter for unit tests.
     */
    static class TestInventoryAdapter implements InventoryAdapter {
        private int selectedSlot;
        private final Map<Integer, QuickCastAction> items = new HashMap<>();
        private final Map<Integer, Integer> itemCounts = new HashMap<>();

        TestInventoryAdapter(int initialSlot) {
            this.selectedSlot = initialSlot;
        }

        void setItem(int slot, QuickCastAction action) {
            setItemCount(slot, action, 1);
        }

        void setItemCount(int slot, QuickCastAction action, int count) {
            items.put(slot, action);
            itemCounts.put(slot, count);
        }

        @Override
        public int getSelectedSlot() {
            return selectedSlot;
        }

        @Override
        public void setSelectedSlot(int slot) {
            this.selectedSlot = slot;
        }

        @Override
        public boolean isItemInSlot(int slot, QuickCastAction action) {
            return items.get(slot) == action && itemCounts.getOrDefault(slot, 0) > 0;
        }

        @Override
        public int getItemCountInSlot(int slot, QuickCastAction action) {
            return isItemInSlot(slot, action) ? itemCounts.getOrDefault(slot, 0) : 0;
        }
    }
}
