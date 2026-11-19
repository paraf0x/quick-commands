package dev.paraf0x.quickcommands.gametest;

import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.sounds.SoundSource;

/** Client gametest in a singleplayer superflat world. Scenario comes from -Pscenario. */
public final class GameTestEntry implements FabricClientGameTest {
    private static final List<String> SCENARIOS = List.of("smoke", "commands", "column", "edit");

    @Override
    public void runTest(ClientGameTestContext ctx) {
        String scenario = System.getProperty("quickcommands.gametest.scenario", "");
        int scale = Integer.parseInt(System.getProperty("quickcommands.gametest.guiScale", "2"));
        if (!SCENARIOS.contains(scenario)) {
            throw new IllegalArgumentException("unknown scenario '" + scenario + "'");
        }
        // Vanilla caps the GUI scale so the GUI stays at least 320x240: scale 4 needs a 960 px high window.
        if (scale == 4) {
            ctx.getInput().resizeWindow(1280, 960);
        }
        ctx.runOnClient(mc -> {
            mc.options.pauseOnLostFocus = false;
            mc.options.guiScale().set(scale);
            mc.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
        });
        try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
            sp.getConnection().waitForChunksDownload();
            ctx.waitTicks(10);
            switch (scenario) {
                case "smoke" -> { }
                case "commands" -> commands(ctx);
                case "column" -> column(ctx, scale);
                case "edit" -> edit(ctx, scale);
                default -> throw new IllegalStateException();
            }
        }
    }

    /** Counting: one count per Sender.send, none for the client command /shortcuts, which opens the settings screen. */
    private static void commands(ClientGameTestContext ctx) {
        ctx.runOnClient(mc -> {
            var usage = dev.paraf0x.quickcommands.client.ConfigHolder.get().usage();
            dev.paraf0x.quickcommands.client.Sender.send("/Warp  shop ");
            dev.paraf0x.quickcommands.client.Sender.send("warp shop");
            mc.getConnection().sendCommand("shortcuts");
            for (int i = 0; i < 12; i++) usage.record("tpa Steve" + (i % 4));
            usage.record("seed");
            dev.paraf0x.quickcommands.client.ConfigHolder.setShortcuts(List.of(new dev.paraf0x.quickcommands.core.Shortcut("Home", "home")));
        });
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> {
            var counts = dev.paraf0x.quickcommands.client.ConfigHolder.get().usage().counts();
            if (!Integer.valueOf(1).equals(counts.get("Warp shop")) || !Integer.valueOf(1).equals(counts.get("warp shop"))) {
                throw new AssertionError("expected one count each for 'Warp shop' and 'warp shop', got " + counts);
            }
            if (counts.keySet().stream().anyMatch(k -> k.startsWith("shortcuts"))) throw new AssertionError("/shortcuts was counted: " + counts);
            if (!(mc.gui.screen() instanceof dev.paraf0x.quickcommands.ui.SettingsScreen)) throw new AssertionError("/shortcuts did not open the screen: " + mc.gui.screen());
        });
        ctx.takeScreenshot("settings");
        if (Integer.parseInt(System.getProperty("quickcommands.gametest.guiScale", "2")) == 2) {
            // Click the "tpa {1}" header: a row appears on the left, the suggestion goes away.
            ctx.getInput().setCursorPos(700, 103);
            ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
            ctx.waitTicks(3);
            ctx.takeScreenshot("settings-added");
        }
        ctx.runOnClient(mc -> mc.gui.screen().onClose());
    }

    private static int guiScale(ClientGameTestContext ctx) {
        return ctx.computeOnClient(mc -> (int) mc.getWindow().getGuiScale());
    }

    private static void clickGui(ClientGameTestContext ctx, double gx, double gy) {
        int sc = guiScale(ctx);
        ctx.getInput().setCursorPos(gx * sc, gy * sc);
        ctx.waitTicks(2);
        ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
        ctx.waitTicks(3);
    }

    /**
     * Toggles the recipe book the way the vanilla button handler does (toggleVisibility, then leftPos from
     * updateScreenPosition). A synthetic click on the button is handled by the screen but did not toggle in this harness.
     */
    private static void toggleRecipeBook(ClientGameTestContext ctx) {
        ctx.runOnClient(mc -> {
            var screen = (net.minecraft.client.gui.screens.inventory.InventoryScreen) mc.gui.screen();
            var book = ((dev.paraf0x.quickcommands.mixin.AbstractRecipeBookScreenAccessor) screen).quickcommands$recipeBook();
            book.toggleVisibility();
            try {
                var f = net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class.getDeclaredField("leftPos");
                f.setAccessible(true);
                f.setInt(screen, book.updateScreenPosition(mc.getWindow().getGuiScaledWidth(), 176));
            } catch (ReflectiveOperationException ex) {
                throw new AssertionError(ex);
            }
        });
        ctx.waitTicks(3);
    }

    /** Inventory column: layout beside the panel and the recipe book, placeholder dialog, send, count. */
    private static void column(ClientGameTestContext ctx, int scale) {
        ctx.runOnClient(mc -> dev.paraf0x.quickcommands.client.ConfigHolder.setShortcuts(List.of(
            new dev.paraf0x.quickcommands.core.Shortcut("Home", "home"),
            new dev.paraf0x.quickcommands.core.Shortcut("Teleport request to a friend", "/tpa {name}"),
            new dev.paraf0x.quickcommands.core.Shortcut("Spawn", "spawn"))));
        ctx.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> {
            var rects = dev.paraf0x.quickcommands.ui.InventoryColumn.debugRects();
            if (rects.size() != 4) throw new AssertionError("expected 3 shortcuts + gear, got " + rects);
            int left = ((dev.paraf0x.quickcommands.mixin.AbstractContainerScreenAccessor) mc.gui.screen()).quickcommands$leftPos();
            for (var r : rects) if (r.right() > left - 2) throw new AssertionError("column overlaps panel: " + r + " leftPos " + left);
        });
        ctx.takeScreenshot("column-s" + scale);
        // Toggle the recipe book while the inventory stays open: the column must follow.
        toggleRecipeBook(ctx);
        ctx.runOnClient(mc -> {
            var rects = dev.paraf0x.quickcommands.ui.InventoryColumn.debugRects();
            var book = ((dev.paraf0x.quickcommands.mixin.AbstractRecipeBookScreenAccessor) mc.gui.screen()).quickcommands$recipeBook();
            if (!book.isVisible()) throw new AssertionError("recipe book did not open");
            int bookLeft = ((dev.paraf0x.quickcommands.mixin.RecipeBookComponentAccessor) book).quickcommands$xOrigin();
            // At GUI scale 4 the screen is 320 px wide and the open book leaves no room: the column hides instead of overlapping.
            if (rects.size() != 4 && !(scale >= 4 && rects.isEmpty())) throw new AssertionError("column wrong with book open: " + rects);
            for (var r : rects) if (r.right() > bookLeft) throw new AssertionError("column overlaps recipe book: " + r + " bookLeft " + bookLeft);
        });
        ctx.takeScreenshot("column-book-s" + scale);
        // Close the book again so the dialog is shown over the plain inventory.
        toggleRecipeBook(ctx);
        var tpa = ctx.computeOnClient(mc -> dev.paraf0x.quickcommands.ui.InventoryColumn.debugRects().get(1));
        // A held item must survive a click on a column button: the release must not reach the container (drop outside).
        var spawn = ctx.computeOnClient(mc -> dev.paraf0x.quickcommands.ui.InventoryColumn.debugRects().get(2));
        var before = carryDirt(ctx);
        clickGui(ctx, spawn.x() + spawn.w() / 2.0, spawn.y() + spawn.h() / 2.0);
        assertCarried(ctx, before, "column button");
        clickGui(ctx, tpa.x() + tpa.w() / 2.0, tpa.y() + tpa.h() / 2.0);
        ctx.runOnClient(mc -> {
            if (!dev.paraf0x.quickcommands.ui.InventoryColumn.debugDialogOpen()) throw new AssertionError("dialog did not open");
        });
        ctx.takeScreenshot("column-dialog-s" + scale);
        ctx.getInput().typeChars("Steve");
        ctx.waitTicks(2);
        ctx.runOnClient(mc -> {
            if (!(mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen)) throw new AssertionError("typing closed the inventory");
        });
        ctx.takeScreenshot("column-dialog-typed-s" + scale);
        ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN);
        ctx.waitTicks(3);
        ctx.runOnClient(mc -> {
            var counts = dev.paraf0x.quickcommands.client.ConfigHolder.get().usage().counts();
            if (!Integer.valueOf(1).equals(counts.get("tpa Steve"))) throw new AssertionError("expected one count for 'tpa Steve 1', got " + counts);
            if (dev.paraf0x.quickcommands.ui.InventoryColumn.debugDialogOpen()) throw new AssertionError("dialog still open after send");
            if (!(mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen)) throw new AssertionError("inventory closed after send: " + mc.gui.screen());
        });
        ctx.takeScreenshot("column-sent-s" + scale);
        // Same with the dialog's Send button.
        before = carryDirt(ctx);
        clickGui(ctx, tpa.x() + tpa.w() / 2.0, tpa.y() + tpa.h() / 2.0);
        ctx.getInput().typeChars("Alex");
        ctx.waitTicks(2);
        var send = ctx.computeOnClient(mc -> dev.paraf0x.quickcommands.ui.InventoryColumn.debugSendRect());
        if (send == null) throw new AssertionError("dialog not open for send click");
        clickGui(ctx, send.x() + send.w() / 2.0, send.y() + send.h() / 2.0);
        ctx.runOnClient(mc -> {
            if (dev.paraf0x.quickcommands.ui.InventoryColumn.debugDialogOpen()) throw new AssertionError("dialog still open after Send click");
            if (!Integer.valueOf(1).equals(dev.paraf0x.quickcommands.client.ConfigHolder.get().usage().counts().get("tpa Alex"))) throw new AssertionError("Send click did not send");
        });
        assertCarried(ctx, before, "dialog Send");
        ctx.runOnClient(mc -> mc.player.containerMenu.setCarried(net.minecraft.world.item.ItemStack.EMPTY));
    }

    private static dev.paraf0x.quickcommands.ui.SettingsScreen settings(net.minecraft.client.Minecraft mc) {
        if (!(mc.gui.screen() instanceof dev.paraf0x.quickcommands.ui.SettingsScreen s)) throw new AssertionError("settings screen not open: " + mc.gui.screen());
        return s;
    }

    private static void clickRect(ClientGameTestContext ctx, dev.paraf0x.quickcommands.ui.Rect r) {
        clickGui(ctx, r.x() + r.w() / 2.0, r.y() + r.h() / 2.0);
    }

    private static List<String> savedShortcuts(ClientGameTestContext ctx) {
        return ctx.computeOnClient(mc -> dev.paraf0x.quickcommands.client.ConfigHolder.get().shortcuts().stream()
            .map(sc -> sc.label() + "=" + sc.command()).toList());
    }

    private static String fileText(ClientGameTestContext ctx) {
        return ctx.computeOnClient(mc -> {
            try {
                return java.nio.file.Files.readString(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("quick-commands.json"));
            } catch (java.io.IOException ex) {
                throw new AssertionError(ex);
            }
        });
    }

    /** Edit flow with real input only: gear button, click into a box, type, add a row, Done; the edit must be saved. */
    private static void edit(ClientGameTestContext ctx, int scale) {
        ctx.runOnClient(mc -> dev.paraf0x.quickcommands.client.ConfigHolder.setShortcuts(List.of(
            new dev.paraf0x.quickcommands.core.Shortcut("Home", "home"),
            new dev.paraf0x.quickcommands.core.Shortcut("Spawn", "spawn"))));
        ctx.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        ctx.waitTicks(5);
        var gear = ctx.computeOnClient(mc -> {
            var rects = dev.paraf0x.quickcommands.ui.InventoryColumn.debugRects();
            return rects.get(rects.size() - 1);
        });
        clickRect(ctx, gear);
        ctx.waitTicks(3);
        ctx.runOnClient(mc -> settings(mc));
        ctx.takeScreenshot("edit-open-s" + scale);
        // Label of row 0: click into it, jump to the end, append.
        clickRect(ctx, ctx.computeOnClient(mc -> settings(mc).debugBox(0, 0)));
        ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_END);
        ctx.getInput().typeChars("2");
        ctx.waitTicks(2);
        // Command of row 1.
        clickRect(ctx, ctx.computeOnClient(mc -> settings(mc).debugBox(1, 1)));
        ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_END);
        ctx.getInput().typeChars("2");
        ctx.waitTicks(2);
        ctx.takeScreenshot("edit-typed-s" + scale);
        // New row: label, Tab, command.
        clickRect(ctx, ctx.computeOnClient(mc -> settings(mc).debugNewButton()));
        ctx.waitTicks(2);
        ctx.getInput().typeChars("Hi");
        ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_TAB);
        ctx.getInput().typeChars("list");
        ctx.waitTicks(2);
        ctx.takeScreenshot("edit-new-row-s" + scale);
        clickRect(ctx, ctx.computeOnClient(mc -> settings(mc).debugDoneButton()));
        ctx.waitTicks(3);
        ctx.runOnClient(mc -> {
            if (!(mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen)) throw new AssertionError("Done did not return to the inventory: " + mc.gui.screen());
        });
        var expected = List.of("Home2=home", "Spawn=spawn2", "Hi=list");
        var got = savedShortcuts(ctx);
        if (!expected.equals(got)) throw new AssertionError("edit not applied, expected " + expected + " got " + got);
        String file = fileText(ctx);
        if (!file.contains("Home2") || !file.contains("spawn2") || !file.contains("\"Hi\"")) throw new AssertionError("edit not on disk: " + file);
        ctx.runOnClient(mc -> {
            if (dev.paraf0x.quickcommands.ui.InventoryColumn.debugRects().size() != 4) throw new AssertionError("column did not pick up the edit: " + dev.paraf0x.quickcommands.ui.InventoryColumn.debugRects());
        });
        ctx.takeScreenshot("edit-saved-s" + scale);
    }

    /** Puts 32 dirt on the cursor and returns a snapshot of all slots. */
    private static List<String> carryDirt(ClientGameTestContext ctx) {
        return ctx.computeOnClient(mc -> {
            mc.player.containerMenu.setCarried(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIRT, 32));
            return slotSnapshot(mc);
        });
    }

    private static List<String> slotSnapshot(net.minecraft.client.Minecraft mc) {
        return mc.player.containerMenu.slots.stream().map(sl -> sl.getItem().toString()).toList();
    }

    private static void assertCarried(ClientGameTestContext ctx, List<String> before, String what) {
        ctx.runOnClient(mc -> {
            var c = mc.player.containerMenu.getCarried();
            if (c.getCount() != 32 || !c.is(net.minecraft.world.item.Items.DIRT)) throw new AssertionError(what + " click dropped the cursor item: " + c);
            if (!before.equals(slotSnapshot(mc))) throw new AssertionError(what + " click changed the inventory");
        });
    }
}
