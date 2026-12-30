# QuickCast PvP v1.0.0 Codebase Audit

## 1. Class Layout
- `com.quickcastpvp.QuickCastPvP`: ClientModInitializer entrypoint, logs, initializes engine, keybinds, and `/quickcastpvp config` command.
- `com.quickcastpvp.config.QuickCastConfig`: Gson model with `pearl`, `windCharge`, `endCrystal`, `afterUseBehavior`, `requireHotbarOnly`, `cooldownMs`, `showChatFeedback`, `allowWhileScreenOpen`.
- `com.quickcastpvp.config.QuickCastConfigScreen`: YACL v3 screen builder for General category (Pearl, Wind Charge, End Crystal groups) and Behavior group.
- `com.quickcastpvp.input.QuickCastKeybinds`: Registers keymappings (`key.quickcastpvp.pearl`, `wind_charge`, `end_crystal`, `open_config`) under category `quickcastpvp:keys` and handles tick events.
- `com.quickcastpvp.logic.QuickCastAction`: Enum `PEARL`, `WIND_CHARGE`, `END_CRYSTAL` with translation keys and item suppliers.
- `com.quickcastpvp.logic.AfterUseBehavior`: Enum `RESTORE`, `KEEP_NEW_SLOT`.
- `com.quickcastpvp.logic.CrystalPlaceMode`: Enum `TRY_PLACE`, `PLACE_AT_CROSSHAIR_IF_POSSIBLE`.
- `com.quickcastpvp.logic.CooldownTracker`: Monotonic `System.nanoTime()` cooldown tracker with global and miss durations.
- `com.quickcastpvp.logic.InventoryAdapter`: Abstract interface for unit testability (`getSelectedSlot`, `setSelectedSlot`, `isItemInSlot`).
- `com.quickcastpvp.logic.QuickCastEngine`: Hotbar scanner (0..8), screen blocker check, crystal placement validator, execution dispatch, restore state machine (1-tick delay with manual switch conflict check).
- `com.quickcastpvp.integration.ModMenuIntegration`: Soft `ModMenuApi` implementation providing config screen factory.

## 2. Config Fields & Defaults (v1.0.0)
- `pearl.enabled`: `true`
- `windCharge.enabled`: `true`
- `endCrystal.enabled`: `true`
- `endCrystal.crystalPlaceMode`: `TRY_PLACE`
- `afterUseBehavior`: `RESTORE`
- `requireHotbarOnly`: `true` (visibly disabled in YACL)
- `cooldownMs`: `120`
- `showChatFeedback`: `false` (will be migrated to `feedbackStyle`)
- `allowWhileScreenOpen`: `false`

## 3. Keybind IDs & Defaults (v1.0.0)
- Category: `"key.categories.quickcastpvp"` (`quickcastpvp:keys`)
- `key.quickcastpvp.pearl`: `InputConstants.Type.MOUSE`, `InputConstants.MOUSE_BUTTON_MIDDLE` (Middle Click)
- `key.quickcastpvp.wind_charge`: `InputConstants.Type.KEYBOARD`, `InputConstants.UNKNOWN` (Unbound)
- `key.quickcastpvp.end_crystal`: `InputConstants.Type.KEYBOARD`, `InputConstants.UNKNOWN` (Unbound)
- `key.quickcastpvp.open_config`: `InputConstants.Type.KEYBOARD`, `InputConstants.UNKNOWN` (Unbound)

## 4. Pinned Dependencies Verification
- Minecraft: `26.4.1`
- Fabric Loader: `0.20.1`
- Fabric API: `0.170.1+26.4.1`
- YetAnotherConfigLib (YACL): `3.9.12+26.4-fabric`
- Mod Menu: `22.0.0-rc.3`
All dependencies remain the latest and fully compatible.
