package com.lombinaxmasson.ssite.client;

import com.lombinaxmasson.ssite.machine.ExoticProcessCatalog;
import com.lombinaxmasson.ssite.machine.ExoticProcessCore;
import com.lombinaxmasson.ssite.machine.ExoticProcessEngine;
import com.lombinaxmasson.ssite.machine.runtime.MachineMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/** Draws the reactor panel over the shared inventory slots and widgets. */
final class LargeProcessReactorScreen extends MachineScreen {
    private static final int SSITE_TEXT = 0xFFF1F6FA, SSITE_MUTED = 0xFFADBFCD,
            SSITE_FEED = 0xFF90E3E7, SSITE_OUTPUT = 0xFFFFC48B;

    LargeProcessReactorScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override protected void drawEnergy(GuiGraphics graphics) {}

    @Override public Rect2i titleBounds() {
        return new Rect2i(0, 0, 0, 0);
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        var machine = menu.machine();
        boolean formed = machine.getBoolean(ExoticProcessCore.K_FORMED);
        int status = formed ? (int) machine.getLong(ExoticProcessCore.K_STATUS) : ExoticProcessEngine.UNFORMED;
        Component state = Component.translatable("ssite.exotic.status." + status);
        graphics.drawString(font, title, 11, 7, SSITE_TEXT, false);
        int width = 214 - font.width(title);
        String summary = state.getString();
        if (font.width(summary) > width) summary = font.plainSubstrByWidth(summary, Math.max(0, width - 7)) + "…";
        int color = status == ExoticProcessEngine.WORKING ? SSITE_FEED : SSITE_OUTPUT;
        graphics.drawString(font, summary, 229 - font.width(summary), 7, color, false);

        metric(graphics, "temperature", formed ? machine.getLong(ExoticProcessCore.K_TEMPERATURE) + " °C" : "—", 13);
        metric(graphics, "pressure", formed ? pressure(machine.getLong(ExoticProcessCore.K_PRESSURE)) : "—", 85);
        metric(graphics, "energy", energy(menu.storedEnergy()), 161);
        label(graphics, "feed", 13, 54, SSITE_FEED);
        label(graphics, "utilities", 93, 54, SSITE_MUTED);
        label(graphics, "products", 163, 54, SSITE_OUTPUT);
        for (int offset : new int[]{0, 150}) {
            label(graphics, "solids", 13 + offset, 64, SSITE_MUTED);
            label(graphics, "fluids", 38 + offset, 64, SSITE_MUTED);
        }
        graphics.drawString(font, "Ar", 97, 64, SSITE_MUTED, false);
        graphics.drawString(font, "H₂O", 115, 64, SSITE_MUTED, false);

        graphics.drawString(font, playerInventoryTitle, 8, 135, SSITE_MUTED, false);
        label(graphics, "process", 182, 155, SSITE_MUTED);
        var recipe = ExoticProcessCatalog.recipe((int) machine.getLong(ExoticProcessCore.K_RECIPE));
        if (recipe == null) graphics.drawString(font, "—", 182, 167, SSITE_TEXT, false);
        else label(graphics, recipe.machine(), 182, 167, SSITE_TEXT);
        label(graphics, "progress", 182, 189, SSITE_MUTED);
        graphics.drawString(font, Math.round(menu.progress() * 100) + "%", 182, 201, SSITE_FEED, false);
    }

    private void label(GuiGraphics graphics, String name, int x, int y, int color) {
        graphics.drawString(font, Component.translatable("ssite.reactor.gui." + name), x, y, color, false);
    }

    private void metric(GuiGraphics graphics, String name, String value, int x) {
        label(graphics, name, x, 25, SSITE_MUTED);
        graphics.drawString(font, value, x, 35, SSITE_TEXT, false);
    }

    private static String pressure(long pa) {
        if (pa >= 1_000_000) return String.format(Locale.ROOT, "%.2f MPa", pa / 1_000_000D);
        if (pa >= 1_000) return String.format(Locale.ROOT, "%.1f kPa", pa / 1_000D);
        return pa + " Pa";
    }

    private static String energy(long eu) {
        if (eu >= 1_000_000) return String.format(Locale.ROOT, "%.2f MEU", eu / 1_000_000D);
        if (eu >= 1_000) return String.format(Locale.ROOT, "%.1f kEU", eu / 1_000D);
        return eu + " EU";
    }
}
