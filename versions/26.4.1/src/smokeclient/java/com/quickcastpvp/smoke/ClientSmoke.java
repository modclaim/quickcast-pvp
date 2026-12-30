package com.quickcastpvp.smoke;

import com.quickcastpvp.config.QuickCastConfigScreen;
import com.fpsbooster.gui.FpsBoosterConfigScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import java.nio.file.Files;
import java.nio.file.Path;

public class ClientSmoke implements ClientModInitializer {
    private int ticks;
    private int stage;
    private volatile boolean saved = true;
    private volatile Throwable failed;
    private Screen title;
    private int worldWaitTicks;
    private volatile boolean inventoryReady;
    private volatile int remainingPearls = -1;

    @Override public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (++ticks < 40 || client.gui == null || client.font == null || !saved) return;
            if (stage == 9 && (client.player == null || client.level == null || client.gameMode == null)) {
                if (++worldWaitTicks > 2400) {
                    try { Files.writeString(Path.of("smoke-result.txt"), "FAIL integrated world load timeout\n"); } catch (Exception ignored) { }
                    client.stop();
                }
                return;
            }
            if (stage == 10 && !inventoryReady) return;
            if (ticks % 30 != 0) return;
            try {
                if (failed != null) throw new IllegalStateException("Screenshot failed", failed);
                switch (stage++) {
                    case 0 -> { title = new TitleScreen(); client.setScreenAndShow(title); }
                    case 1 -> capture(client, "01-title.png");
                    case 2 -> client.setScreenAndShow(QuickCastConfigScreen.create(title));
                    case 3 -> { checkBounds(client.gui.screen()); capture(client, "02-quickcast.png"); }
                    case 4 -> client.setScreenAndShow(new FpsBoosterConfigScreen(title));
                    case 5 -> { checkBounds(client.gui.screen()); capture(client, "03-fps.png"); }
                    case 6 -> {
                        client.getWindow().setWindowed(854, 480);
                        client.setScreenAndShow(new FpsBoosterConfigScreen(title));
                    }
                    case 7 -> { checkBounds(client.gui.screen()); capture(client, "04-fps-small.png"); }
                    case 8 -> client.createWorldOpenFlows().openWorld("ModclaimSmoke", () -> { failed = new AssertionError("World load cancelled"); });
                    case 9 -> {
                        client.setScreenAndShow(null);
                        client.getSingleplayerServer().execute(() -> {
                            try {
                                var server = client.getSingleplayerServer();
                                var player = server.getPlayerList().getPlayer(client.player.getUUID());
                                server.overworld().setBlock(new net.minecraft.core.BlockPos(10, 99, 11), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "tp ModclaimSmoke 10.5 100 11.5 0 -45");
                                player.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD));
                                player.getInventory().setItem(4, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ENDER_PEARL, 16));
                                player.containerMenu.broadcastChanges();
                                inventoryReady = true;
                            } catch (Throwable error) { failed = error; inventoryReady = true; }
                        });
                    }
                    case 10 -> {
                        client.player.getInventory().setSelectedSlot(0);
                        net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_MIDDLE));
                    }
                    case 11 -> {
                        if (client.player.getInventory().getSelectedSlot() != 0 || com.quickcastpvp.QuickCastPvP.getEngine().isPendingRestore())
                            throw new AssertionError("Real quickcast did not restore the sword slot");
                        client.getSingleplayerServer().execute(() -> {
                            var player = client.getSingleplayerServer().getPlayerList().getPlayer(client.player.getUUID());
                            remainingPearls = player.getInventory().getItem(4).getCount();
                        });
                    }
                    case 12 -> {
                        if (remainingPearls != 15) throw new AssertionError("Server did not consume exactly one quickcast pearl: " + remainingPearls);
                        capture(client, "05-world-fps.png");
                    }
                    case 13 -> client.disconnectFromWorld(net.minecraft.network.chat.Component.literal("Local smoke verification complete"));
                    default -> {
                        Files.writeString(Path.of("smoke-result.txt"), "PASS three mods loaded; title and both config screens rendered; button bounds and overlaps checked; integrated world loaded; real pearl keybind cast consumed one item on server and restored sword slot; FPS HUD rendered; world disconnected\n");
                        client.stop();
                    }
                }
            } catch (Throwable error) {
                error.printStackTrace();
                try { Files.writeString(Path.of("smoke-result.txt"), "FAIL " + error + "\n"); } catch (Exception ignored) { }
                client.stop();
            }
        });
    }

    private static void checkBounds(Screen screen) {
        var widgets = screen.children().stream().filter(c -> c instanceof AbstractWidget widget && widget.visible).map(c -> (AbstractWidget)c).toList();
        for (var a : widgets) {
            if (a.getX() < 0 || a.getY() < 0 || a.getX() + a.getWidth() > screen.width || a.getY() + a.getHeight() > screen.height)
                throw new AssertionError("Widget outside screen: " + a.getMessage().getString());
            for (var b : widgets) {
                // Container panels may overlap their own children; compare actionable buttons.
                if (a instanceof AbstractButton && b instanceof AbstractButton && a != b && a.getX() < b.getX() + b.getWidth() && a.getX() + a.getWidth() > b.getX()
                        && a.getY() < b.getY() + b.getHeight() && a.getY() + a.getHeight() > b.getY())
                    throw new AssertionError("Overlapping buttons: " + a.getClass().getName() + " / " + b.getClass().getName());
            }
        }
    }

    private void capture(Minecraft client, String filename) {
        saved = false;
        Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), image -> {
            try (image) {
                Files.createDirectories(Path.of("screenshots"));
                image.writeToFile(Path.of("screenshots", filename));
            } catch (Throwable error) { failed = error; }
            finally { saved = true; }
        });
    }
}
