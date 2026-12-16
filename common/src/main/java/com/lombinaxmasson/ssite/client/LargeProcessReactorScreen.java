package com.lombinaxmasson.ssite.client;

import com.lombinaxmasson.ssite.machine.ExoticProcessCatalog;
import com.lombinaxmasson.ssite.machine.ExoticProcessCore;
import com.lombinaxmasson.ssite.machine.ExoticProcessEngine;
import com.lombinaxmasson.ssite.machine.ReactorTier;
import com.lombinaxmasson.ssite.machine.runtime.MachineMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;
import java.util.Locale;

import static com.lombinaxmasson.ssite.machine.LargeProcessReactorPanel.*;

/** Both wings share the controller menu. Only the parallel selector sends a server request. */
final class LargeProcessReactorScreen extends MachineScreen {
    private static final int WHITE = 0xFFEEEFE9, DARK = 0xFF383838, CAPTION = 0xFFAFB1AA,
            RUN = 0xFFB5D88A, RED = 0xFFFF8366, AMBER = 0xFFE6BD71, TRACK = 0xFF343731;
    private static final int POWER = 0xFFC9A765, ARGON = 0xFFA3AAA4, WATER = 0xFF739EBA;
    private static final int METER_HEIGHT = 40, DIGITS_V = 36;
    private static final int[] PARALLELS = {4, 8, 16};
    private static final String[] KEY_HINTS = {"overflow_hint", "separation_hint", "batch_hint", "lock_hint"};
    private static final int LIST_Y = KEYS_Y + 19;
    private boolean choosing;

    LargeProcessReactorScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override protected boolean showFluidAmounts() { return false; }

    @Override protected void drawEnergyBar(GuiGraphics g, int left, int top, long amount, long max) {
        meter(g, left + 5, top, amount, max, POWER);
    }

    @Override protected boolean drawTankMeter(GuiGraphics g, int tank, int left, int top, int amount, int capacity) {
        if (tank != ExoticProcessCore.ARGON_TANK && tank != ExoticProcessCore.COOLANT_TANK) return false;
        meter(g, left + 9, top, amount, capacity, tank == ExoticProcessCore.ARGON_TANK ? ARGON : WATER);
        return true;
    }

    private void meter(GuiGraphics g, int center, int top, long amount, long capacity, int color) {
        long level = Math.max(0, Math.min(capacity, amount));
        int bottom = top + 2 + METER_HEIGHT;
        int filled = level > 0 ? Math.max(1, (int) (level * METER_HEIGHT / capacity)) : 0;
        g.fill(center - 5, bottom - METER_HEIGHT, center + 2, bottom, TRACK);
        if (filled > 0) g.fill(center - 5, bottom - filled, center + 2, bottom, color);
        // Only a full tank should read 100%. The exact quantities remain on hover.
        int percent = level > 0 ? (int) (level * 100 / capacity) : 0;
        int count = percent == 100 ? 3 : percent >= 10 ? 2 : 1;
        int x = center + (count - 1) * 2;
        blit(g, x, bottom + 3, 40, DIGITS_V, 4, 5);
        do {
            x -= 4;
            blit(g, x, bottom + 3, percent % 10 * 4, DIGITS_V, 3, 5);
            percent /= 10;
        } while (percent > 0);
    }

    @Override public Rect2i titleBounds() {
        return new Rect2i(leftPos + WING, topPos, 118, 15);
    }

    private static Component label(String name, Object... args) {
        return Component.translatable("ssite.reactor.gui." + name, args);
    }

    private void centered(GuiGraphics g, String text, int center, int y, int color) {
        g.drawString(font, text, center - font.width(text) / 2, y, color, false);
    }

    private void fit(GuiGraphics g, String text, int x, int y, int width, int color) {
        if (font.width(text) > width) text = font.plainSubstrByWidth(text, width - font.width("…")) + "…";
        g.drawString(font, text, x, y, color, false);
    }

    private void row(GuiGraphics g, int y, String key, String value) {
        String text = label(key).getString();
        int right = WING + 107;
        int width = Math.min(61, font.width(value));
        fit(g, text, WING + 12, y, 92 - width, CAPTION);
        fit(g, value, right - width, y, width, WHITE);
    }

    private int status() {
        var m = menu.machine();
        return m.getBoolean(ExoticProcessCore.K_FORMED)
                ? (int) m.getLong(ExoticProcessCore.K_STATUS) : ExoticProcessEngine.UNFORMED;
    }

    private int recipeId() { return (int) menu.machine().getLong(ExoticProcessCore.K_RECIPE); }

    private int portions() {
        return (int) menu.machine().getLong(recipeId() == 0 ? ExoticProcessCore.K_SELECTED : ExoticProcessCore.K_PORTIONS);
    }

    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        var m = menu.machine();
        int status = status();
        boolean external = m.getBoolean(ExoticProcessCore.K_EXTERNAL);
        g.pose().pushPose();
        g.pose().translate(WING + 4, 2, 0);
        g.pose().scale(0.7F, 0.7F, 1);
        g.renderItem(titleIcon(), 0, 0);
        g.pose().popPose();
        fit(g, title.getString(), WING + 18, 4, 96, DARK);
        centered(g, label("feed").getString(), WING / 2, 29, DARK);
        centered(g, label("products").getString(), WIDTH - WING / 2, 29, DARK);
        centered(g, "EU", EU_X, 25, status == ExoticProcessEngine.NO_ENERGY ? RED : CAPTION);
        centered(g, "Ar", ARGON_X, 25, status == ExoticProcessEngine.ARGON ? RED : CAPTION);
        centered(g, "H₂O", WATER_X, 25, status == ExoticProcessEngine.COOLANT ? RED : CAPTION);

        Component summary = Component.translatable("ssite.exotic.status." + status);
        if (status == ExoticProcessEngine.INPUT) summary = label("ready");
        if (external && status == ExoticProcessEngine.WORKING) summary = label("external");
        int color = switch (status) {
            case ExoticProcessEngine.WORKING, ExoticProcessEngine.DONE -> RUN;
            case ExoticProcessEngine.IDLE, ExoticProcessEngine.INPUT -> CAPTION;
            case ExoticProcessEngine.HEATING, ExoticProcessEngine.PRESSURE -> AMBER;
            default -> RED;
        };
        fit(g, summary.getString(), WING + 12, 25, 95, color);
        if (status == ExoticProcessEngine.UNFORMED) {
            String tier = switch ((int) m.getLong(ExoticProcessCore.K_LOWEST)) {
                case 5 -> "IV"; case 6 -> "LuV"; case 7 -> "ZPM"; case 8 -> "UV"; default -> "—";
            };
            row(g, 39, "lowest", tier);
            fit(g, label("replace").getString(), WING + 12, 51, 95, WHITE);
            fit(g, m.getString(ExoticProcessCore.K_MISSING), WING + 12, 63, 95, AMBER);
        } else if (external) {
            control(g, true, 39);
            control(g, false, 63);
        } else {
            var recipe = ExoticProcessCatalog.recipe(recipeId());
            String process = recipe == null ? "idle" : recipeId() == ExoticProcessCatalog.TRIAL ? "trial" : recipe.machine();
            row(g, 39, "process", label(process).getString());
            row(g, 51, "temp_short", m.getLong(ExoticProcessCore.K_TEMPERATURE) + " °C");
            row(g, 63, "pressure_short", pressure(m.getLong(ExoticProcessCore.K_PRESSURE)));
            if (recipe != null && ExoticProcessCatalog.DEPOSITION.equals(recipe.machine()))
                row(g, 75, "core", m.getLong(ExoticProcessCore.K_HOT) + " °C");
            else row(g, 75, "energy_short", energy(menu.storedEnergy()));
        }
        boolean locked = recipeId() != 0;
        if (locked || choosing) blit(g, BAR_X + 36, KEYS_Y, locked ? 0 : 18, 0, 18, 18);
        blit(g, BATCH_X + BATCH_WIDTH - 14, KEYS_Y + 2, locked ? 26 : choosing ? 13 : 0, 18, 13, 14);
        centered(g, label("portions", portions()).getString(), BATCH_X + (BATCH_WIDTH - 13) / 2, KEYS_Y + 5,
                locked ? CAPTION : WHITE);
    }

    private void control(GuiGraphics g, boolean temperature, int y) {
        var m = menu.machine();
        long trend = m.getLong(temperature ? ExoticProcessCore.K_DX : ExoticProcessCore.K_DY);
        int signal = ExoticProcessEngine.signal((int) m.getLong(temperature ? ExoticProcessCore.K_X : ExoticProcessCore.K_Y));
        String value = temperature ? String.format(Locale.ROOT, "%.2f °C", 200 + m.getLong(ExoticProcessCore.K_X) * 0.05)
                : pressure(m.getLong(ExoticProcessCore.K_PRESSURE));
        String reading = (temperature ? "T " : "P ") + value + (trend == 0 ? " → " : trend > 0 ? " ↑ " : " ↓ ") + signal;
        fit(g, reading, WING + 12, y, 95, WHITE);
        boolean open = (m.getLong(ExoticProcessCore.K_COMMANDS) & (temperature ? 1 : 2)) != 0;
        long actual = m.getLong(temperature ? ExoticProcessCore.K_COOLING : ExoticProcessCore.K_VENT);
        g.drawString(font, label(temperature ? "cool" : "vent", open ? "+" : "−", actual),
                WING + 12, y + 12, CAPTION, false);
    }

    @Override protected List<Component> energyTooltip(Component stored) {
        var recipe = ExoticProcessCatalog.recipe(recipeId());
        int n = portions();
        if (recipe != null && (n == 1 || n == 4 || n == 8 || n == 16))
            return List.of(stored, Component.literal(ExoticProcessCatalog.scaled(recipe, n).euPerTick() + " EU/t  ·  "
                    + ExoticProcessCatalog.heat(recipe, n) + " HU/t  ·  " + ExoticProcessCatalog.kinetic(recipe, n) + " KU/t"));
        ReactorTier tier = ReactorTier.of(menu.machine().machineType());
        return List.of(stored, Component.literal((tier == ReactorTier.IV ? 1 : tier.voltage() / 4 + 1) + "–"
                + tier.voltage() + " V  ·  " + tier.heatLimit() + " HU/t  ·  " + tier.kineticLimit() + " KU/t"));
    }

    @Override protected boolean overProgress(double x, double y) {
        return x >= BAR_X && x < BAR_X + BAR_WIDTH && y >= BAR_Y && y < BAR_Y + BAR_HEIGHT;
    }

    @Override protected void drawProgress(GuiGraphics g) {
        float progress = menu.progress();
        boolean held = progress > 0 && status() != ExoticProcessEngine.WORKING;
        String readout = label("progress", Math.round(progress * 100)).getString();
        centered(g, readout, leftPos + BAR_X + BAR_WIDTH / 2, topPos + BAR_Y + 2, held ? AMBER : RUN);
    }

    private boolean available(int portions) {
        return ExoticProcessCatalog.RECIPES.stream().anyMatch(r ->
                ExoticProcessCatalog.canStart(menu.machine().machineType(), r, portions));
    }

    private int key(double x, double y) {
        if (y < KEYS_Y || y >= KEYS_Y + 18) return -1;
        if (x >= BATCH_X && x < BATCH_X + BATCH_WIDTH) return 2;
        return x >= BAR_X && x < BAR_X + 72 ? (int) (x - BAR_X) / 18 : -1;
    }

    private int option(double x, double y) {
        if (x < BATCH_X || x >= BATCH_X + BATCH_WIDTH || y < LIST_Y || y >= LIST_Y + 16 * PARALLELS.length) return -1;
        return (int) (y - LIST_Y) / 16;
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        double u = x - leftPos, v = y - topPos;
        if (choosing) {
            choosing = false;
            int i = option(u, v);
            if (i >= 0 && button == 0 && recipeId() == 0 && available(PARALLELS[i]))
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, PARALLELS[i]);
            return true;
        }
        if (button == 0 && key(u, v) == 2 && menu.getCarried().isEmpty()) {
            choosing = recipeId() == 0;
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (choosing) {
            if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) choosing = false;
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override public void render(GuiGraphics g, int x, int y, float partialTick) {
        if (recipeId() != 0) choosing = false;
        int u = x - leftPos, v = y - topPos;
        if (choosing) {
            // The popup covers real inventory slots. Suppress their hover and tooltip while open.
            super.render(g, -1, -1, partialTick);
            int left = leftPos + BATCH_X, top = topPos + LIST_Y;
            g.pose().pushPose();
            g.pose().translate(0, 0, 500);
            g.fill(left, top - 2, left + BATCH_WIDTH, top + 16 * PARALLELS.length + 2, 0xFF121212);
            for (int i = 0; i < PARALLELS.length; i++) {
                int row = top + i * 16;
                boolean enabled = available(PARALLELS[i]);
                boolean selected = portions() == PARALLELS[i];
                g.fill(left + 2, row, left + BATCH_WIDTH - 2, row + 16,
                        enabled && option(u, v) == i ? 0xFF484848 : 0xFF292929);
                if (selected) g.drawString(font, "✓", left + 4, row + 4, RUN, false);
                centered(g, label("portions", PARALLELS[i]).getString(), left + BATCH_WIDTH / 2 + 4, row + 4,
                        !enabled ? 0xFF888888 : selected ? RUN : WHITE);
            }
            g.pose().popPose();
            return;
        }
        super.render(g, x, y, partialTick);
        Component hint = null;
        int key = key(u, v);
        if (key == 2 && recipeId() != 0) hint = label("parallel_locked", portions());
        else if (key >= 0) hint = label(KEY_HINTS[key]);
        else if (titleBounds().contains(x, y)) hint = title;
        else if (u >= WING + 7 && u < WING + 111 && v >= 20 && v < 87) {
            if (v < 35) hint = Component.translatable("ssite.exotic.status." + status());
            else if (menu.machine().getBoolean(ExoticProcessCore.K_EXTERNAL)) hint = label("control_hint");
            else if (status() == ExoticProcessEngine.UNFORMED) hint = label("mismatch_hint");
        }
        if (hint != null) g.renderTooltip(font, hint, x, y);
    }

    private static String pressure(long pa) {
        if (pa >= 1_000_000) return String.format(Locale.ROOT, "%.5f MPa", pa / 1_000_000D);
        if (pa >= 1_000) return String.format(Locale.ROOT, "%.1f kPa", pa / 1_000D);
        return pa + " Pa";
    }

    private static String energy(long eu) {
        if (eu >= 1_000_000) return String.format(Locale.ROOT, "%.2f MEU", eu / 1_000_000D);
        if (eu >= 1_000) return String.format(Locale.ROOT, "%.1f kEU", eu / 1_000D);
        return eu + " EU";
    }
}
