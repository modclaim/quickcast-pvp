package com.quickcastpvp;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.quickcastpvp.config.ProfileManager;
import com.quickcastpvp.config.QuickCastConfig;
import com.quickcastpvp.config.QuickCastConfigScreen;
import com.quickcastpvp.input.KeyConflictDetector;
import com.quickcastpvp.input.QuickCastKeybinds;
import com.quickcastpvp.logic.QuickCastEngine;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public class QuickCastPvP implements ClientModInitializer {
    public static final String MOD_ID = "quickcastpvp";
    public static final Logger LOGGER = LoggerFactory.getLogger("QuickCastPvP");

    private static QuickCastEngine engine;

    @Override
    public void onInitializeClient() {
        LOGGER.info("[QuickCast PvP] Initializing client mod v1.0.4...");

        // 1. Load configuration (handles v1 -> v2 migration automatically)
        QuickCastConfig.load();

        // 2. Instantiate core engine
        engine = new QuickCastEngine();

        // 3. Register keybindings and tick event listener
        QuickCastKeybinds.register(engine);

        // 4. Scan keybindings for conflicts and log warnings
        KeyConflictDetector.scanAndLogStartupConflicts();

        // 5. Register client commands: /quickcastpvp config, /quickcastpvp profile [save|load|list]
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommands.literal("quickcastpvp")
                    .then(ClientCommands.literal("config")
                            .executes(context -> {
                                Minecraft client = context.getSource().getClient();
                                client.execute(() -> {
                                    client.setScreenAndShow(QuickCastConfigScreen.create(client.gui != null ? client.gui.screen() : null));
                                });
                                return 1;
                            })
                    )
                    .then(ClientCommands.literal("profile")
                            .then(ClientCommands.literal("list")
                                    .executes(context -> {
                                        List<String> profiles = ProfileManager.listProfiles();
                                        if (profiles.isEmpty()) {
                                            context.getSource().sendFeedback(Component.translatable("quickcastpvp.command.profile.list_empty"));
                                        } else {
                                            context.getSource().sendFeedback(Component.translatable("quickcastpvp.command.profile.list_header", String.join(", ", profiles)));
                                        }
                                        return 1;
                                    })
                            )
                            .then(ClientCommands.literal("save")
                                    .then(ClientCommands.argument("name", StringArgumentType.word())
                                            .executes(context -> {
                                                String name = StringArgumentType.getString(context, "name");
                                                if (ProfileManager.saveProfile(name)) {
                                                    context.getSource().sendFeedback(Component.translatable("quickcastpvp.command.profile.saved", name));
                                                    return 1;
                                                } else {
                                                    context.getSource().sendError(Component.translatable("quickcastpvp.command.profile.save_failed", name));
                                                    return 0;
                                                }
                                            })
                                    )
                            )
                            .then(ClientCommands.literal("load")
                                    .then(ClientCommands.argument("name", StringArgumentType.word())
                                            .suggests((context, builder) -> {
                                                for (String p : ProfileManager.listProfiles()) {
                                                    builder.suggest(p);
                                                }
                                                return builder.buildFuture();
                                            })
                                            .executes(context -> {
                                                String name = StringArgumentType.getString(context, "name");
                                                if (ProfileManager.loadProfile(name)) {
                                                    context.getSource().sendFeedback(Component.translatable("quickcastpvp.command.profile.loaded", name));
                                                    return 1;
                                                } else {
                                                    context.getSource().sendError(Component.translatable("quickcastpvp.command.profile.load_failed", name));
                                                    return 0;
                                                }
                                            })
                                    )
                            )
                    )
            );
        });

        LOGGER.info("[QuickCast PvP] Initialization complete.");
    }

    public static QuickCastEngine getEngine() {
        return engine;
    }
}
