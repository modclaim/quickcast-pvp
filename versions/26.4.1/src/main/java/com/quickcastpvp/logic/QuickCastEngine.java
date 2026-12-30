package com.quickcastpvp.logic;

import com.quickcastpvp.config.QuickCastConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public class QuickCastEngine {
    private final MinecraftInventoryAdapter cachedAdapter = new MinecraftInventoryAdapter(null);

    private MinecraftInventoryAdapter getAdapter(net.minecraft.client.player.LocalPlayer player) {
        cachedAdapter.player = player;
        return cachedAdapter;
    }

    public static final long MAX_HOLD_DURATION_NS = 3_000_000_000L; // 3 seconds max hold window

    private final CooldownTracker cooldownTracker;
    private Object sessionPlayer;

    // State machine for slot restore
    private boolean pendingRestore = false;
    private int pendingOriginalSlot = -1;
    private int expectedSwitchedSlot = -1;
    private int restoreTickCountdown = 0;

    // State machine for HOLD_AND_RELEASE trigger mode
    private boolean isHolding = false;
    private QuickCastAction heldAction = null;
    private long holdStartNs = 0L;
    private int holdOriginalSlot = -1;
    private int holdSwitchedSlot = -1;
    private BlockHitResult holdCrystalTarget = null;

    public QuickCastEngine() {
        this(new CooldownTracker());
    }

    public QuickCastEngine(CooldownTracker cooldownTracker) {
        this.cooldownTracker = cooldownTracker;
    }

    public CooldownTracker getCooldownTracker() {
        return cooldownTracker;
    }

    public boolean isPendingRestore() {
        return pendingRestore;
    }

    public int getPendingOriginalSlot() {
        return pendingOriginalSlot;
    }

    public int getExpectedSwitchedSlot() {
        return expectedSwitchedSlot;
    }

    public int getRestoreTickCountdown() {
        return restoreTickCountdown;
    }

    public boolean isHolding() {
        return isHolding;
    }

    public QuickCastAction getHeldAction() {
        return heldAction;
    }

    public long getHoldStartNs() {
        return holdStartNs;
    }

    public void scheduleRestore(int originalSlot, int switchedSlot) {
        this.pendingRestore = true;
        this.pendingOriginalSlot = originalSlot;
        this.expectedSwitchedSlot = switchedSlot;
        this.restoreTickCountdown = 1;
    }

    public void resetRestoreState() {
        this.pendingRestore = false;
        this.pendingOriginalSlot = -1;
        this.expectedSwitchedSlot = -1;
        this.restoreTickCountdown = 0;
    }

    public void cancelHold(InventoryAdapter inventory, boolean restoreSlot) {
        if (!isHolding) return;
        isHolding = false;
        heldAction = null;
        holdCrystalTarget = null;
        if (restoreSlot && inventory != null && holdOriginalSlot >= 0) {
            int currentSlot = inventory.getSelectedSlot();
            if (currentSlot == holdSwitchedSlot) {
                inventory.setSelectedSlot(holdOriginalSlot);
            }
        }
        holdOriginalSlot = -1;
        holdSwitchedSlot = -1;
    }

    /**
     * Ticks the restore and hold state machines using an abstract inventory adapter.
     */
    public void tick(InventoryAdapter inventory) {
        tick(inventory, System.nanoTime());
    }

    public void tick(InventoryAdapter inventory, long nowNs) {
        // 1. Check hold timeout (3 seconds) and manual slot switch mid-hold
        if (isHolding) {
            if (inventory != null) {
                int currentSlot = inventory.getSelectedSlot();
                if (currentSlot != holdSwitchedSlot) {
                    // Player manually scrolled or pressed hotbar number key mid-hold -> cancel hold without fighting input
                    cancelHold(inventory, false);
                } else if (nowNs - holdStartNs > MAX_HOLD_DURATION_NS) {
                    // Exceeded 3-second hold window -> cancel hold and restore original slot
                    cancelHold(inventory, true);
                }
            } else {
                cancelHold(null, false);
            }
        }

        // 2. Drive restore state machine
        if (!pendingRestore) {
            return;
        }

        restoreTickCountdown--;
        if (restoreTickCountdown <= 0) {
            int originalSlot = pendingOriginalSlot;
            int switchedSlot = expectedSwitchedSlot;
            resetRestoreState();
            if (inventory != null) {
                int currentSlot = inventory.getSelectedSlot();
                // Avoid fighting player's own input:
                // Only restore if the player hasn't manually selected another slot
                if (currentSlot == switchedSlot) {
                    inventory.setSelectedSlot(originalSlot);
                }
            }
        }
    }

    /**
     * Searches hotbar slots 0..8 in order for the first matching item.
     * Off-hand is never scanned or touched.
     */
    public int findHotbarSlot(InventoryAdapter inventory, QuickCastAction action) {
        if (inventory == null || action == null) {
            return -1;
        }
        for (int slot = 0; slot < 9; slot++) {
            if (inventory.isItemInSlot(slot, action)) {
                return slot;
            }
        }
        return -1;
    }

    /**
     * Counts the total remaining count of the target action item across hotbar slots 0..8.
     */
    public int countTotalHotbarStock(InventoryAdapter inventory, QuickCastAction action) {
        if (inventory == null || action == null) {
            return 0;
        }
        int total = 0;
        for (int slot = 0; slot < 9; slot++) {
            total += inventory.getItemCountInSlot(slot, action);
        }
        return total;
    }

    /**
     * Precedence 1: Check if an open screen blocks execution.
     */
    public static boolean isScreenBlocking(Minecraft client, boolean allowWhileScreenOpen) {
        if (client == null || client.gui == null) {
            return false;
        }

        Screen screen = client.gui.screen();
        if (screen == null) {
            return false;
        }

        if (!allowWhileScreenOpen) {
            return true;
        }

        if (screen instanceof ChatScreen) {
            return true;
        }

        GuiEventListener focused = screen.getFocused();
        if (focused instanceof EditBox) {
            return true;
        }

        return false;
    }

    /**
     * Obtains the player's round-trip latency in milliseconds, returning 0 on local/integrated server.
     */
    public static int getPlayerLatencyMs(Minecraft client) {
        if (client == null || client.isLocalServer() || client.player == null) {
            return 0;
        }
        ClientPacketListener conn = client.getConnection();
        if (conn == null) {
            return 0;
        }
        PlayerInfo info = conn.getPlayerInfo(client.player.getUUID());
        return info != null ? Math.max(0, info.getLatency()) : 0;
    }

    /**
     * Pre-check for End Crystal placement validity when mode is PLACE_AT_CROSSHAIR_IF_POSSIBLE.
     */
    public static boolean canPlaceEndCrystal(Minecraft client, BlockHitResult bhr, CrystalPlaceMode mode) {
        if (mode == CrystalPlaceMode.TRY_PLACE) {
            return true;
        }

        if (client == null || client.level == null || bhr == null) {
            return false;
        }

        if (bhr.getDirection() != Direction.UP) {
            return false;
        }

        BlockPos pos = bhr.getBlockPos();
        BlockState state = client.level.getBlockState(pos);
        if (!state.is(Blocks.OBSIDIAN) && !state.is(Blocks.BEDROCK)) {
            return false;
        }

        BlockPos above = pos.above();
        if (!client.level.isEmptyBlock(above)) {
            return false;
        }

        AABB aabb = new AABB(
                above.getX(), above.getY(), above.getZ(),
                above.getX() + 1.0, above.getY() + 2.0, above.getZ() + 1.0
        );
        return client.level.getEntities((Entity) null, aabb).isEmpty();
    }

    /**
     * Handles key-down edge according to the action's configured triggerMode.
     */
    public void onKeyDown(Minecraft client, QuickCastAction action) {
        QuickCastConfig config = QuickCastConfig.get();
        TriggerMode mode = config.getTriggerMode(action);
        if (mode == TriggerMode.HOLD_AND_RELEASE) {
            startHold(client, action);
        } else {
            execute(client, action);
        }
    }

    /**
     * Handles key-up edge for actions configured in HOLD_AND_RELEASE mode.
     */
    public void onKeyUp(Minecraft client, QuickCastAction action) {
        QuickCastConfig config = QuickCastConfig.get();
        if (config.getTriggerMode(action) == TriggerMode.HOLD_AND_RELEASE) {
            releaseHold(client, action);
        }
    }

    /**
     * Initiates the HOLD_AND_RELEASE sequence (slot switch and hold without immediate use).
     */
    public void startHold(Minecraft client, QuickCastAction action) {
        QuickCastConfig config = QuickCastConfig.get();

        if (client == null || action == null || isHolding || pendingRestore) return;
        if (isScreenBlocking(client, config.allowWhileScreenOpen)) return;
        if (!config.isActionEnabled(action)) return;
        if (client.player == null || client.level == null || client.gameMode == null) return;
        if (client.player.isSpectator() || !client.player.isAlive() || client.player.isUsingItem()) return;
        if (!cooldownTracker.canAct()) return;

        // Latency Guard check
        int latency = getPlayerLatencyMs(client);
        if (config.highPingGuardMs > 0 && latency > config.highPingGuardMs) {
            cooldownTracker.triggerMiss();
            dispatchFeedback(client, Component.translatable("quickcastpvp.feedback.high_ping", latency), false);
            return;
        }

        InventoryAdapter adapter = getAdapter(client.player);
        int foundSlot = findHotbarSlot(adapter, action);
        if (foundSlot == -1) {
            cooldownTracker.triggerMiss();
            dispatchFeedback(client, Component.translatable(action.getNotFoundMessageKey()), false);
            return;
        }

        BlockHitResult crystalTarget = null;
        if (action == QuickCastAction.END_CRYSTAL) {
            HitResult hit = client.hitResult;
            if (!(hit instanceof BlockHitResult bhr) || hit.getType() != HitResult.Type.BLOCK) {
                cooldownTracker.triggerMiss();
                dispatchFeedback(client, Component.translatable(action.getNotFoundMessageKey()), false);
                return;
            }
            if (!canPlaceEndCrystal(client, bhr, config.endCrystal.crystalPlaceMode)) {
                cooldownTracker.triggerMiss();
                dispatchFeedback(client, Component.translatable(action.getNotFoundMessageKey()), false);
                return;
            }
            crystalTarget = bhr;
        }

        int originalSlot = adapter.getSelectedSlot();
        if (originalSlot != foundSlot) {
            adapter.setSelectedSlot(foundSlot);
        }

        // Set hold state
        this.isHolding = true;
        this.heldAction = action;
        this.holdStartNs = System.nanoTime();
        this.holdOriginalSlot = originalSlot;
        this.holdSwitchedSlot = foundSlot;
        this.holdCrystalTarget = crystalTarget;
    }

    /**
     * Releases hold and triggers the action if within the 3.0s window.
     */
    public void releaseHold(Minecraft client, QuickCastAction action) {
        if (!isHolding || heldAction != action) {
            return;
        }

        QuickCastConfig config = QuickCastConfig.get();
        long now = System.nanoTime();

        if (client == null || client.player == null || client.level == null || client.gameMode == null) {
            cancelHold(null, false);
            return;
        }

        InventoryAdapter adapter = getAdapter(client.player);
        int currentSlot = adapter.getSelectedSlot();

        // Check if player changed slots mid-hold or timed out
        if (currentSlot != holdSwitchedSlot || now - holdStartNs > MAX_HOLD_DURATION_NS) {
            cancelHold(adapter, currentSlot == holdSwitchedSlot);
            return;
        }

        if (isScreenBlocking(client, config.allowWhileScreenOpen) || !config.isActionEnabled(action)
                || client.player.isSpectator() || !client.player.isAlive() || client.player.isUsingItem()
                || !cooldownTracker.canAct()
                || (config.highPingGuardMs > 0 && getPlayerLatencyMs(client) > config.highPingGuardMs)
                || !adapter.isItemInSlot(holdSwitchedSlot, action)) {
            cancelHold(adapter, true);
            return;
        }
        // Revalidate the current crosshair instead of using a stale block captured seconds ago.
        if (action == QuickCastAction.END_CRYSTAL) {
            if (!(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                    || !canPlaceEndCrystal(client, hit, config.endCrystal.crystalPlaceMode)) {
                cancelHold(adapter, true);
                return;
            }
            holdCrystalTarget = hit;
        }

        // Trigger action
        int targetSlot = holdSwitchedSlot;
        int origSlot = holdOriginalSlot;
        BlockHitResult crystalTarget = holdCrystalTarget;
        isHolding = false;
        heldAction = null;
        holdCrystalTarget = null;

        performUseAndFinalize(client, adapter, action, config, origSlot, targetSlot, crystalTarget);
    }

    /**
     * Executes the quickcast action immediately (PRESS mode).
     */
    public void execute(Minecraft client, QuickCastAction action) {
        QuickCastConfig config = QuickCastConfig.get();

        if (client == null || action == null || isHolding || pendingRestore) return;

        // 1. Screen check
        if (isScreenBlocking(client, config.allowWhileScreenOpen)) {
            return;
        }

        // 2. Action enabled check
        if (!config.isActionEnabled(action)) {
            return;
        }

        // 3. Player/world/gamemode existence check & spectator mode check
        if (client.player == null || client.level == null || client.gameMode == null) {
            return;
        }
        if (client.player.isSpectator() || !client.player.isAlive() || client.player.isUsingItem()) {
            return;
        }

        // 4. Monotonic cooldown check
        if (!cooldownTracker.canAct()) {
            return;
        }

        // 5. Latency Guard check
        int latency = getPlayerLatencyMs(client);
        if (config.highPingGuardMs > 0 && latency > config.highPingGuardMs) {
            cooldownTracker.triggerMiss();
            dispatchFeedback(client, Component.translatable("quickcastpvp.feedback.high_ping", latency), false);
            return;
        }

        // 6. Hotbar search (slots 0..8 only)
        InventoryAdapter adapter = getAdapter(client.player);
        int foundSlot = findHotbarSlot(adapter, action);
        if (foundSlot == -1) {
            cooldownTracker.triggerMiss();
            dispatchFeedback(client, Component.translatable(action.getNotFoundMessageKey()), false);
            return;
        }

        // 7. Action-specific pre-flight (End Crystal block target)
        BlockHitResult crystalTarget = null;
        if (action == QuickCastAction.END_CRYSTAL) {
            HitResult hit = client.hitResult;
            if (!(hit instanceof BlockHitResult bhr) || hit.getType() != HitResult.Type.BLOCK) {
                cooldownTracker.triggerMiss();
                dispatchFeedback(client, Component.translatable(action.getNotFoundMessageKey()), false);
                return;
            }

            if (!canPlaceEndCrystal(client, bhr, config.endCrystal.crystalPlaceMode)) {
                cooldownTracker.triggerMiss();
                dispatchFeedback(client, Component.translatable(action.getNotFoundMessageKey()), false);
                return;
            }
            crystalTarget = bhr;
        }

        // 8. Temporary slot switch -> use/place
        int originalSlot = adapter.getSelectedSlot();
        if (originalSlot != foundSlot) {
            adapter.setSelectedSlot(foundSlot);
        }

        performUseAndFinalize(client, adapter, action, config, originalSlot, foundSlot, crystalTarget);
    }

    private void performUseAndFinalize(
            Minecraft client,
            InventoryAdapter adapter,
            QuickCastAction action,
            QuickCastConfig config,
            int originalSlot,
            int targetSlot,
            BlockHitResult crystalTarget
    ) {
        ItemStack heldStack = client.player.getInventory().getItem(targetSlot);
        InteractionResult result;

        if (action == QuickCastAction.END_CRYSTAL) {
            result = client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND, crystalTarget);
            if (result instanceof InteractionResult.Success success) {
                if (success.swingSource() == InteractionResult.SwingSource.PREDICTED) {
                    client.player.swing(InteractionHand.MAIN_HAND, heldStack.getInteractAnimation(), false);
                }
            }
        } else {
            result = client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
            if (result instanceof InteractionResult.Success success) {
                if (success.swingSource() == InteractionResult.SwingSource.PREDICTED) {
                    client.player.swing(InteractionHand.MAIN_HAND, heldStack.getInteractAnimation(), false);
                }
                client.player.itemUsed(InteractionHand.MAIN_HAND);
            }
        }

        boolean accepted = result.consumesAction();
        finishAttempt(config, originalSlot, targetSlot, accepted, action);
        if (!accepted) {
            dispatchFeedback(client, Component.translatable("quickcastpvp.feedback.use_failed"), false);
            return;
        }

        // Success feedback
        dispatchFeedback(client, Component.translatable(action.getSuccessMessageKey()), true);

        // Low stock warning check (fires only on successful use when remaining count <= threshold)
        if (config.lowStockWarningThreshold > 0) {
            int remaining = countTotalHotbarStock(adapter, action);
            if (remaining <= config.lowStockWarningThreshold) {
                Component lowStockMsg = Component.translatable(
                        "quickcastpvp.feedback.low_stock",
                        Component.translatable(action.getDisplayNameKey()),
                        remaining
                );
                dispatchFeedback(client, lowStockMsg, true);
            }
        }

    }

    /** Shared completion policy: failed vanilla interactions never claim success. */
    public void finishAttempt(QuickCastConfig config, int originalSlot, int targetSlot,
                              boolean accepted, QuickCastAction action) {
        if (accepted) cooldownTracker.triggerSuccess(config.getEffectiveCooldownMs(action));
        else cooldownTracker.triggerMiss();
        if ((!accepted || config.afterUseBehavior == AfterUseBehavior.RESTORE) && originalSlot != targetSlot) {
            scheduleRestore(originalSlot, targetSlot);
        } else {
            resetRestoreState();
        }
    }

    public void onClientTick(Minecraft client) {
        if (client == null || client.player == null || client.level == null) {
            resetRestoreState();
            cancelHold(null, false);
            cooldownTracker.reset();
            sessionPlayer = null;
            cachedAdapter.player = null;
            return;
        }
        if (sessionPlayer != client.player) {
            resetRestoreState();
            cancelHold(null, false);
            cooldownTracker.reset();
            sessionPlayer = client.player;
        }
        InventoryAdapter inventory = getAdapter(client.player);
        if (isHolding && (isScreenBlocking(client, QuickCastConfig.get().allowWhileScreenOpen)
                || !client.player.isAlive() || client.player.isSpectator())) {
            cancelHold(inventory, true);
        }
        tick(inventory);
    }

    public static void showActionBarFeedback(Minecraft client, Component message) {
        if (client != null && client.gui != null && client.gui.hud != null && message != null) {
            client.gui.hud.setOverlayMessage(message, false);
        }
    }

    public static void dispatchFeedback(Minecraft client, Component textMessage, boolean isSuccess) {
        if (client == null || textMessage == null) return;
        FeedbackStyle style = QuickCastConfig.get().feedbackStyle;
        if (style == null || style == FeedbackStyle.NONE) return;

        if (style.hasActionBar()) {
            showActionBarFeedback(client, textMessage);
        }

        if (style.hasTitle() && client.gui != null && client.gui.hud != null) {
            client.gui.hud.setTimes(5, 20, 5);
            client.gui.hud.setTitle(textMessage);
        }

        if (style.hasSound()) {
            try {
                if (isSuccess) {
                    client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f, 0.25f));
                } else {
                    client.getSoundManager().play(SimpleSoundInstance.forUI(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.DISPENSER_FAIL), 1.2f, 0.25f));
                }
            } catch (Throwable ignored) {}
        }
    }

    /**
     * Live Minecraft InventoryAdapter delegating to LocalPlayer.
     */
    public static class MinecraftInventoryAdapter implements InventoryAdapter {
        private net.minecraft.client.player.LocalPlayer player;

        public MinecraftInventoryAdapter(net.minecraft.client.player.LocalPlayer player) {
            this.player = player;
        }

        @Override
        public int getSelectedSlot() {
            return player.getInventory().getSelectedSlot();
        }

        @Override
        public void setSelectedSlot(int slot) {
            player.getInventory().setSelectedSlot(slot);
        }

        @Override
        public boolean isItemInSlot(int slot, QuickCastAction action) {
            if (slot < 0 || slot >= 9) {
                return false;
            }
            ItemStack stack = player.getInventory().getItem(slot);
            return !stack.isEmpty() && stack.is(action.getItem());
        }

        @Override
        public int getItemCountInSlot(int slot, QuickCastAction action) {
            if (slot < 0 || slot >= 9) {
                return 0;
            }
            ItemStack stack = player.getInventory().getItem(slot);
            return (!stack.isEmpty() && stack.is(action.getItem())) ? stack.getCount() : 0;
        }
    }
}
