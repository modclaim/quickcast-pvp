# QuickCast PvP API Notes (Minecraft 26.4.1 Mojang Mappings)

## 1. Hotbar Slot Selection & Synchronization
- **Setting slot**: `player.getInventory().setSelectedSlot(slotIndex)` (slotIndex: 0..8).
- **Network synchronization**:
  - `MultiPlayerGameMode` maintains `carriedIndex`.
  - In `MultiPlayerGameMode.useItem()` and `MultiPlayerGameMode.useItemOn()`, `ensureHasSentCarriedItem()` is called synchronously prior to dispatching the action packet. If `selectedSlot != carriedIndex`, it sends `ServerboundSetCarriedItemPacket(selectedSlot)`.
  - In `MultiPlayerGameMode.tick()`, `ensureHasSentCarriedItem()` is called every tick.
  - When switching slot and calling `useItem` / `useItemOn` within the client tick, the packet order dispatched over the network is:
    1. `ServerboundSetCarriedItemPacket(foundSlot)`
    2. `ServerboundUseItemPacket` / `ServerboundUseItemOnPacket`
  - Restoring the slot back to `originalSlot` in the following tick sends `ServerboundSetCarriedItemPacket(originalSlot)`.

## 2. Triggering Item Use (Right-Click Equivalent)
- **Method**: `client.gameMode.useItem(player, InteractionHand.MAIN_HAND)`
- **Return Type**: `InteractionResult`
- **Animation**:
  ```java
  InteractionResult result = client.gameMode.useItem(player, InteractionHand.MAIN_HAND);
  if (result instanceof InteractionResult.Success success) {
      if (success.swingSource() == InteractionResult.SwingSource.PREDICTED) {
          player.swing(InteractionHand.MAIN_HAND, stack.getInteractAnimation(), false);
      }
      player.itemUsed(InteractionHand.MAIN_HAND);
  }
  ```

## 3. Triggering Item Use on Block (End Crystal Placement)
- **Method**: `client.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, blockHitResult)`
- **Return Type**: `InteractionResult`
- **HitResult check**:
  ```java
  HitResult hitResult = client.hitResult;
  if (!(hitResult instanceof BlockHitResult blockHitResult) || hitResult.getType() != HitResult.Type.BLOCK) {
      // Crosshair not targeting a block -> treat as miss
  }
  ```
- **Validation in PLACE_AT_CROSSHAIR_IF_POSSIBLE mode**:
  - Target block state: `level.getBlockState(pos).is(Blocks.OBSIDIAN) || level.getBlockState(pos).is(Blocks.BEDROCK)`
  - Face: `blockHitResult.getDirection() == Direction.UP`
  - Block above: `pos.above()` must be empty (`level.isEmptyBlock(above)`)
  - Entity clearance: `AABB(above.getX(), above.getY(), above.getZ(), above.getX() + 1.0, above.getY() + 2.0, above.getZ() + 1.0)` has no colliding entities:
    `level.getEntities((Entity) null, aabb).isEmpty()`

## 4. Reading Current Crosshair HitResult
- `client.hitResult` (type `net.minecraft.world.phys.HitResult`)
- Subclasses: `BlockHitResult`, `EntityHitResult`
- Types: `HitResult.Type.BLOCK`, `HitResult.Type.ENTITY`, `HitResult.Type.MISS`

## 5. Screen & Typing Protection
- Current screen: `client.gui.screen()`
- If screen is open and `allowWhileScreenOpen` is `false` -> block execution.
- If `allowWhileScreenOpen` is `true`:
  - Check if screen is `ChatScreen` -> block.
  - Check if `screen.getFocused() instanceof EditBox` (or captures text input) -> block.

## 6. Action-Bar Feedback (Overlay Message)
- Method: `client.gui.hud.setOverlayMessage(Component message, boolean tinted)`
- Tinted: `false`
- Text format: `Component.translatable(key, ...)`

## 7. Key Mapping Registration
- Fabric Key Mapping API: `KeyMappingHelper.registerKeyMapping(KeyMapping)`
- Category: `KeyMapping.Category.register(Identifier.of("quickcastpvp", "keys"))`
- `consumeClick()` to read press edges.
