# Changelog

All notable changes to **QuickCast PvP** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.4] - 2026-12-30

Credit to [@Vemppr](https://github.com/Vemppr) for submitting the following change in [#1](https://github.com/modclaim/quickcast-pvp/pull/1):
- Updated for Minecraft Java Edition `26.4.1` ("Deep Freeze - Hotfix") on Fabric Loader `0.20.1+` and Java `25`.

## [1.0.3] - 2026-10-24

- Preserve the 1.0.2 cached inventory adapter optimization and clear its player reference on disconnect.
- Handle hold/release taps completed between two client ticks.

- Preserve one full client tick before restoring hotbar selection.
- Prevent pending casts/holds from overwriting one another; recheck held casts on release and screen changes.
- Only claim local success when vanilla consumes the interaction; failures use a miss cooldown and restore selection.
- Revalidate the current crystal target and selected item on release.
- Support negative monotonic clock origins and deadline wraparound.
- Clear completed restore/session state.
- Write configs/profiles atomically, preserve corrupt files and report failed profile writes.
- Replace a vacuous hold-timeout test and expand regression coverage.
- Declare Minecraft 26.3, Java 25 and required dependencies accurately.

## [1.0.1] - 2026-09-19

### Added
- **Config Schema v2 & Automatic Migration**:
  - Incremented schema version to `configVersion: 2`.
  - Automatic, backward-compatible migration from v1.0.0 configurations (`showChatFeedback` boolean smoothly migrates to `feedbackStyle: ACTION_BAR` / `NONE`).
  - Corrupt JSON recovery with automatic `.corrupt.<timestamp>.bak` backup generation.
- **Keybind Conflict Detection**:
  - Generic conflict scanner across all vanilla and modded `KeyMapping` entries against QuickCast keys.
  - Startup logger warnings identifying conflicting keybindings.
  - In-game one-time action bar notice on first press when bound to a conflicting key.
  - Dynamic warning banners in the YACL config screen with direct conflict alerts.
- **Latency-Aware Safety Guard**:
  - `highPingGuardMs` option (default 250 ms, range 0..1000 ms, 0 = disabled) leveraging `PlayerInfo.getLatency()`.
  - Skips slot switch and casting when network latency is too high, preventing slot desynchronization during lag spikes.
  - Automatically bypassed in singleplayer and LAN worlds.
- **Customizable Feedback Styles & Low-Stock Alerts**:
  - `feedbackStyle` enum option: `NONE`, `ACTION_BAR`, `TITLE`, `SOUND`, or `ALL`.
  - `lowStockWarningThreshold` option (default 1 item, range 0..8, 0 = disabled) alerting players when hotbar supply is low after casting.
- **Per-Action Cooldown Overrides**:
  - Added `cooldownOverrideMs` (-1 = inherit global, range -1..2000 ms) for Pearl, Wind Charge, and End Crystal actions.
- **Per-Action Trigger Modes**:
  - Added `triggerMode` (`PRESS` vs `HOLD_AND_RELEASE`) per action.
  - Hold-and-release primes on keydown and casts on keyup, with a 3-second maximum hold window and cancel on manual slot switch.
- **Configuration Profile System**:
  - Multi-profile management storing profiles in `.minecraft/config/quickcastpvp/profiles/<name>.json`.
  - Client commands `/quickcastpvp profile save <name>`, `/quickcastpvp profile load <name>`, and `/quickcastpvp profile list`.
  - In-game YACL profile management controls allowing instant profile creation and loading.

### Changed
- Refactored `QuickCastEngine` and `QuickCastKeybinds` to decouple event handling, supporting press and release triggers cleanly.
- Updated `ru_ru.json` and `en_us.json` with comprehensive localization for all new options and banners.

## [1.0.0] - 2026-09-19

### Added
- **Initial release** for Minecraft Java Edition `26.3` ("Wilderness Bound") on Fabric Loader `0.19.5+` and Java `25`.
- **Three Independent Actions**:
  - `Quick Ender Pearl` (Default binding: Mouse Middle Click).
  - `Quick Wind Charge` (Default binding: Unbound).
  - `Quick End Crystal` (Default binding: Unbound).
- **Core State Machine**:
  - Hotbar scan across slots 0..8 preserving off-hand.
  - Temporary slot switch and vanilla right-click dispatch (`useItem` / `useItemOn`).
  - Next-tick slot restoration with player input protection (aborts restore if player manually scrolled or changed slots).
  - Configurable `afterUseBehavior` (`RESTORE` vs `KEEP_NEW_SLOT`).
- **End Crystal Placement Modes**:
  - `TRY_PLACE`: Direct attempt allowing server validation.
  - `PLACE_AT_CROSSHAIR_IF_POSSIBLE`: Client-side convenience filter checking for Obsidian/Bedrock, top face, air above, and empty entity bounding boxes.
- **Cooldown & Protection**:
  - Monotonic nanosecond timer (`System.nanoTime()`) for global cooldown (0–2000 ms, default 120 ms).
  - Short 50 ms miss cooldown to prevent scan spam on empty hotbars.
  - `allowWhileScreenOpen` setting with typing guard preventing casts in `ChatScreen` or focused `EditBox`es.
- **In-Game Configuration**:
  - Rich UI built with **YetAnotherConfigLib (YACL v3)**.
  - Soft **Mod Menu** integration via `com.terraformersmc.modmenu.api.ModMenuApi`.
  - Fallback client command `/quickcastpvp config` and dedicated config keybind.
  - Atomic JSON persistence in `.minecraft/config/quickcastpvp.json` with corruption self-healing.
- **Localization**:
  - Complete translations for English (`en_us`) and Russian (`ru_ru`).
