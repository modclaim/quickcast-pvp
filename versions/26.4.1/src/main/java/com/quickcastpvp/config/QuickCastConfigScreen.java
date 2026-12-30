package com.quickcastpvp.config;

import com.quickcastpvp.input.KeyConflictDetector;
import com.quickcastpvp.input.QuickCastKeybinds;
import com.quickcastpvp.logic.*;
import dev.isxander.yacl3.api.*;
import dev.isxander.yacl3.api.controller.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

public class QuickCastConfigScreen {

    private static String profileNameToSave = "default";
    private static String profileNameToLoad = "";

    public static Screen create(Screen parent) {
        QuickCastConfig config = QuickCastConfig.get();

        List<String> existingProfiles = ProfileManager.listProfiles();
        if (profileNameToLoad.isEmpty() && !existingProfiles.isEmpty()) {
            profileNameToLoad = existingProfiles.get(0);
        }

        YetAnotherConfigLib.Builder builder = YetAnotherConfigLib.createBuilder()
                .title(Component.translatable("quickcastpvp.config.title"))
                .save(QuickCastConfig::save);

        ConfigCategory.Builder generalCategory = ConfigCategory.createBuilder()
                .name(Component.translatable("quickcastpvp.category.general"))
                .tooltip(Component.translatable("quickcastpvp.category.general.desc"));

        // ─────────────────────────────────────────────────────────────
        // 0. Config Profiles Management Group
        // ─────────────────────────────────────────────────────────────
        OptionGroup.Builder profileGroup = OptionGroup.createBuilder()
                .name(Component.translatable("quickcastpvp.group.profiles"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.group.profiles.desc")));

        profileGroup.option(Option.<String>createBuilder()
                .name(Component.translatable("quickcastpvp.option.profile_name"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.option.profile_name.desc")))
                .binding("default", () -> profileNameToSave, val -> profileNameToSave = val)
                .controller(StringControllerBuilder::create)
                .build());

        profileGroup.option(ButtonOption.createBuilder()
                .name(Component.translatable("quickcastpvp.option.save_profile"))
                .text(Component.translatable("quickcastpvp.button.save_profile"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.option.save_profile.desc")))
                .action((yaclScreen, btn) -> {
                    if (ProfileManager.saveProfile(profileNameToSave)) {
                        Minecraft client = Minecraft.getInstance();
                        QuickCastEngine.showActionBarFeedback(client,
                                Component.translatable("quickcastpvp.command.profile.saved", profileNameToSave));
                    }
                })
                .build());

        if (!existingProfiles.isEmpty()) {
            profileGroup.option(Option.<String>createBuilder()
                    .name(Component.translatable("quickcastpvp.option.load_profile_select"))
                    .description(OptionDescription.of(Component.translatable("quickcastpvp.option.load_profile_select.desc")))
                    .binding(profileNameToLoad, () -> profileNameToLoad, val -> profileNameToLoad = val)
                    .controller(opt -> CyclingListControllerBuilder.create(opt).values(existingProfiles))
                    .build());

            profileGroup.option(ButtonOption.createBuilder()
                    .name(Component.translatable("quickcastpvp.option.load_profile_btn"))
                    .text(Component.translatable("quickcastpvp.button.load_profile"))
                    .description(OptionDescription.of(Component.translatable("quickcastpvp.option.load_profile_btn.desc")))
                    .action((yaclScreen, btn) -> {
                        if (ProfileManager.loadProfile(profileNameToLoad)) {
                            Minecraft client = Minecraft.getInstance();
                            QuickCastEngine.showActionBarFeedback(client,
                                    Component.translatable("quickcastpvp.command.profile.loaded", profileNameToLoad));
                            // Refresh screen with newly loaded config values
                            if (client != null) {
                                client.setScreenAndShow(QuickCastConfigScreen.create(parent));
                            }
                        }
                    })
                    .build());
        }

        generalCategory.group(profileGroup.build());

        // ─────────────────────────────────────────────────────────────
        // 1. Ender Pearl Group
        // ─────────────────────────────────────────────────────────────
        OptionGroup.Builder pearlGroup = OptionGroup.createBuilder()
                .name(Component.translatable("quickcastpvp.group.pearl"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.group.pearl.desc")));

        Component pearlConflict = KeyConflictDetector.getConflictBanner(QuickCastKeybinds.keyPearl);
        if (pearlConflict != null) {
            pearlGroup.option(LabelOption.create(pearlConflict));
        }

        pearlGroup.option(Option.<Boolean>createBuilder()
                .name(Component.translatable("quickcastpvp.option.pearl.enabled"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.option.pearl.enabled.desc")))
                .binding(true, () -> config.pearl.enabled, val -> config.pearl.enabled = val)
                .controller(TickBoxControllerBuilder::create)
                .build());

        pearlGroup.option(Option.<TriggerMode>createBuilder()
                .name(Component.translatable("quickcastpvp.option.trigger_mode"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.option.trigger_mode.desc")))
                .binding(TriggerMode.PRESS, () -> config.pearl.triggerMode, val -> config.pearl.triggerMode = val)
                .controller(opt -> EnumControllerBuilder.create(opt)
                        .enumClass(TriggerMode.class)
                        .formatValue(mode -> Component.translatable(mode.getTranslationKey())))
                .build());

        pearlGroup.option(Option.<Integer>createBuilder()
                .name(Component.translatable("quickcastpvp.option.cooldown_override"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.option.cooldown_override.desc")))
                .binding(-1, () -> config.pearl.cooldownOverrideMs, val -> config.pearl.cooldownOverrideMs = val)
                .controller(opt -> IntegerSliderControllerBuilder.create(opt)
                        .range(-1, 2000)
                        .step(10)
                        .formatValue(val -> val < 0
                                ? Component.translatable("quickcastpvp.option.cooldown_override.disabled")
                                : Component.literal(val + " ms")))
                .build());

        generalCategory.group(pearlGroup.build());

        // ─────────────────────────────────────────────────────────────
        // 2. Wind Charge Group
        // ─────────────────────────────────────────────────────────────
        OptionGroup.Builder windChargeGroup = OptionGroup.createBuilder()
                .name(Component.translatable("quickcastpvp.group.wind_charge"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.group.wind_charge.desc")));

        Component windConflict = KeyConflictDetector.getConflictBanner(QuickCastKeybinds.keyWindCharge);
        if (windConflict != null) {
            windChargeGroup.option(LabelOption.create(windConflict));
        }

        windChargeGroup.option(Option.<Boolean>createBuilder()
                .name(Component.translatable("quickcastpvp.option.wind_charge.enabled"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.option.wind_charge.enabled.desc")))
                .binding(true, () -> config.windCharge.enabled, val -> config.windCharge.enabled = val)
                .controller(TickBoxControllerBuilder::create)
                .build());

        windChargeGroup.option(Option.<TriggerMode>createBuilder()
                .name(Component.translatable("quickcastpvp.option.trigger_mode"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.option.trigger_mode.desc")))
                .binding(TriggerMode.PRESS, () -> config.windCharge.triggerMode, val -> config.windCharge.triggerMode = val)
                .controller(opt -> EnumControllerBuilder.create(opt)
                        .enumClass(TriggerMode.class)
                        .formatValue(mode -> Component.translatable(mode.getTranslationKey())))
                .build());

        windChargeGroup.option(Option.<Integer>createBuilder()
                .name(Component.translatable("quickcastpvp.option.cooldown_override"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.option.cooldown_override.desc")))
                .binding(-1, () -> config.windCharge.cooldownOverrideMs, val -> config.windCharge.cooldownOverrideMs = val)
                .controller(opt -> IntegerSliderControllerBuilder.create(opt)
                        .range(-1, 2000)
                        .step(10)
                        .formatValue(val -> val < 0
                                ? Component.translatable("quickcastpvp.option.cooldown_override.disabled")
                                : Component.literal(val + " ms")))
                .build());

        generalCategory.group(windChargeGroup.build());

        // ─────────────────────────────────────────────────────────────
        // 3. End Crystal Group
        // ─────────────────────────────────────────────────────────────
        OptionGroup.Builder endCrystalGroup = OptionGroup.createBuilder()
                .name(Component.translatable("quickcastpvp.group.end_crystal"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.group.end_crystal.desc")));

        Component crystalConflict = KeyConflictDetector.getConflictBanner(QuickCastKeybinds.keyEndCrystal);
        if (crystalConflict != null) {
            endCrystalGroup.option(LabelOption.create(crystalConflict));
        }

        endCrystalGroup.option(Option.<Boolean>createBuilder()
                .name(Component.translatable("quickcastpvp.option.end_crystal.enabled"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.option.end_crystal.enabled.desc")))
                .binding(true, () -> config.endCrystal.enabled, val -> config.endCrystal.enabled = val)
                .controller(TickBoxControllerBuilder::create)
                .build());

        endCrystalGroup.option(Option.<CrystalPlaceMode>createBuilder()
                .name(Component.translatable("quickcastpvp.option.end_crystal.mode"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.option.end_crystal.mode.desc")))
                .binding(CrystalPlaceMode.TRY_PLACE, () -> config.endCrystal.crystalPlaceMode, val -> config.endCrystal.crystalPlaceMode = val)
                .controller(opt -> EnumControllerBuilder.create(opt)
                        .enumClass(CrystalPlaceMode.class)
                        .formatValue(mode -> Component.translatable(mode.getTranslationKey())))
                .build());

        endCrystalGroup.option(Option.<TriggerMode>createBuilder()
                .name(Component.translatable("quickcastpvp.option.trigger_mode"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.option.trigger_mode.desc")))
                .binding(TriggerMode.PRESS, () -> config.endCrystal.triggerMode, val -> config.endCrystal.triggerMode = val)
                .controller(opt -> EnumControllerBuilder.create(opt)
                        .enumClass(TriggerMode.class)
                        .formatValue(mode -> Component.translatable(mode.getTranslationKey())))
                .build());

        endCrystalGroup.option(Option.<Integer>createBuilder()
                .name(Component.translatable("quickcastpvp.option.cooldown_override"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.option.cooldown_override.desc")))
                .binding(-1, () -> config.endCrystal.cooldownOverrideMs, val -> config.endCrystal.cooldownOverrideMs = val)
                .controller(opt -> IntegerSliderControllerBuilder.create(opt)
                        .range(-1, 2000)
                        .step(10)
                        .formatValue(val -> val < 0
                                ? Component.translatable("quickcastpvp.option.cooldown_override.disabled")
                                : Component.literal(val + " ms")))
                .build());

        generalCategory.group(endCrystalGroup.build());

        // ─────────────────────────────────────────────────────────────
        // 4. Behavior & Latency Group
        // ─────────────────────────────────────────────────────────────
        OptionGroup.Builder behaviorGroup = OptionGroup.createBuilder()
                .name(Component.translatable("quickcastpvp.group.behavior"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.group.behavior.desc")));

        behaviorGroup.option(Option.<AfterUseBehavior>createBuilder()
                .name(Component.translatable("quickcastpvp.option.after_use"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.option.after_use.desc")))
                .binding(AfterUseBehavior.RESTORE, () -> config.afterUseBehavior, val -> config.afterUseBehavior = val)
                .controller(opt -> EnumControllerBuilder.create(opt)
                        .enumClass(AfterUseBehavior.class)
                        .formatValue(behavior -> Component.translatable(behavior.getTranslationKey())))
                .build());

        behaviorGroup.option(Option.<Boolean>createBuilder()
                .name(Component.translatable("quickcastpvp.option.require_hotbar_only"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.option.require_hotbar_only.desc")))
                .binding(true, () -> config.requireHotbarOnly, val -> config.requireHotbarOnly = true)
                .controller(TickBoxControllerBuilder::create)
                .available(false)
                .build());

        behaviorGroup.option(Option.<Integer>createBuilder()
                .name(Component.translatable("quickcastpvp.option.cooldown_ms"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.option.cooldown_ms.desc")))
                .binding(120, () -> config.cooldownMs, val -> config.cooldownMs = val)
                .controller(opt -> IntegerSliderControllerBuilder.create(opt)
                        .range(0, 2000)
                        .step(10)
                        .formatValue(val -> Component.literal(val + " ms")))
                .build());

        behaviorGroup.option(Option.<Integer>createBuilder()
                .name(Component.translatable("quickcastpvp.option.high_ping_guard"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.option.high_ping_guard.desc")))
                .binding(250, () -> config.highPingGuardMs, val -> config.highPingGuardMs = val)
                .controller(opt -> IntegerSliderControllerBuilder.create(opt)
                        .range(0, 1000)
                        .step(10)
                        .formatValue(val -> val == 0
                                ? Component.translatable("quickcastpvp.option.high_ping_guard.disabled")
                                : Component.literal(val + " ms")))
                .build());

        behaviorGroup.option(Option.<FeedbackStyle>createBuilder()
                .name(Component.translatable("quickcastpvp.option.feedback_style"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.option.feedback_style.desc")))
                .binding(FeedbackStyle.ACTION_BAR, () -> config.feedbackStyle, val -> config.feedbackStyle = val)
                .controller(opt -> EnumControllerBuilder.create(opt)
                        .enumClass(FeedbackStyle.class)
                        .formatValue(style -> Component.translatable(style.getTranslationKey())))
                .build());

        behaviorGroup.option(Option.<Integer>createBuilder()
                .name(Component.translatable("quickcastpvp.option.low_stock_threshold"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.option.low_stock_threshold.desc")))
                .binding(1, () -> config.lowStockWarningThreshold, val -> config.lowStockWarningThreshold = val)
                .controller(opt -> IntegerSliderControllerBuilder.create(opt)
                        .range(0, 8)
                        .step(1)
                        .formatValue(val -> val == 0
                                ? Component.translatable("quickcastpvp.option.low_stock_threshold.disabled")
                                : Component.literal(String.valueOf(val))))
                .build());

        behaviorGroup.option(Option.<Boolean>createBuilder()
                .name(Component.translatable("quickcastpvp.option.allow_while_screen_open"))
                .description(OptionDescription.of(Component.translatable("quickcastpvp.option.allow_while_screen_open.desc")))
                .binding(false, () -> config.allowWhileScreenOpen, val -> config.allowWhileScreenOpen = val)
                .controller(TickBoxControllerBuilder::create)
                .build());

        generalCategory.group(behaviorGroup.build());

        builder.category(generalCategory.build());
        return builder.build().generateScreen(parent);
    }
}
