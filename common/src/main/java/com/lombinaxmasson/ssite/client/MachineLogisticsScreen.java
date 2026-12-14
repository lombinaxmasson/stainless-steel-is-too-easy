package com.lombinaxmasson.ssite.client;

import com.lombinaxmasson.ssite.machine.LogisticsDevice;
import com.lombinaxmasson.ssite.machine.runtime.MachineMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;

import static com.lombinaxmasson.ssite.machine.LogisticsDevice.*;
import static com.lombinaxmasson.ssite.machine.LogisticsSettings.*;

/** Local button ids encode signed increments, never an arbitrary replacement value. */
final class MachineLogisticsScreen extends MachineScreen {
    private static final int LIGHT = 0xFFF4F6F9, DIM = 0xFFB0C3CD, AQUA = 0xFF7CE5D5, GOLD = 0xFFFFC673;
    private final LogisticsDevice device;

    MachineLogisticsScreen(MachineMenu menu, Inventory inventory, Component title, LogisticsDevice device) {
        super(menu, inventory, title);
        this.device = device;
    }

    @Override public Rect2i titleBounds() { return new Rect2i(0, 0, 0, 0); }

    @Override protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF101921);
        g.fill(x + 2, y + 2, x + imageWidth - 2, y + imageHeight - 2, 0xFF263642);
        g.fill(x + 2, y + 2, x + imageWidth - 2, y + 17, 0xFF15242F);
        for (var slot : menu.slots) {
            int sx = x + slot.x, sy = y + slot.y;
            g.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF596D78);
            g.fill(sx, sy, sx + 16, sy + 16, 0xFF17252F);
        }
        drawGauges(g);
    }

    private String tr(String key, Object... args) {
        return Component.translatable("ssite.flow." + key, args).getString();
    }

    private String fit(String text, int width) {
        return font.width(text) <= width ? text : font.plainSubstrByWidth(text, width - 7) + "…";
    }

    private int value(int field) { return menu.logisticsValue(field); }

    private String fieldName(int row) {
        if (device == PROCESS_INTERLOCK) {
            int id = value(SAMPLE_A + row);
            if (id > 0) {
                if (row == THIRD) return BuiltInRegistries.ITEM.byId(id).getDefaultInstance().getHoverName().getString();
                return BuiltInRegistries.FLUID.byId(id).getFluidType().getDescription().getString();
            }
        }
        return tr(device.family() + ".field." + row);
    }

    private String action() {
        if (device.pump() && (value(PROGRAM) != 1 || value(ARMED) == 1)) return "";
        if (device.buffer() && value(LOCKED) == 1) return tr("unlock");
        if (device.buffer() && menu.tankAmount(0) == 0) return "";
        if (device == PROCESS_INTERLOCK && value(PROGRAM) == 3) return tr("level_valve.action");
        if (device == PROCESS_INTERLOCK && value(SAMPLE_A) + value(SAMPLE_ITEM) > 0) return tr("clear");
        return tr(device.family() + ".action");
    }

    private void button(GuiGraphics g, int x, int y, int width, String label, int mx, int my) {
        boolean hover = mx >= x && mx < x + width && my >= y && my < y + 13;
        g.fill(x, y, x + width, y + 13, hover && !label.isEmpty() ? 0xFF387D82 : 0xFF425863);
        String text = fit(label, width - 2);
        g.drawString(font, text, x + (width - font.width(text)) / 2, y + 3, LIGHT, false);
    }

    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        int mx = mouseX - leftPos, my = mouseY - topPos;
        int status = value(STATUS);
        String state = fit(tr("status." + status), 93);
        g.drawString(font, fit(title.getString(), 129), 7, 6, LIGHT, false);
        g.drawString(font, state, 225 - font.width(state), 6, status == WORK || status == READY ? AQUA : GOLD, false);
        button(g, 7, 20, 98, tr(device.family() + ".mode." + value(PROGRAM)), mx, my);
        String action = action();
        if (!action.isEmpty()) button(g, 108, 20, 63, action, mx, my);
        button(g, 174, 20, 51, tr(value(STOPPED) == 1 ? "resume" : "pause"), mx, my);
        for (int row = 0; row < fields(device); row++) {
            int y = 38 + 29 * row;
            String number = String.valueOf(value(row));
            g.drawString(font, fit(fieldName(row), 142), 8, y, DIM, false);
            g.drawString(font, number, 199 - font.width(number), y, AQUA, false);
            for (int col = 0; col < 5; col++) {
                if (step(col) < device.quantum()) continue;
                button(g, 7 + col * 39, y + 10, 37, Integer.toString(step(col)), mx, my);
            }
        }
        if (fields(device) == 2) {
            var count = tr(device == BATCH_DIVERTER ? "priority" : "count", value(COUNT));
            g.drawString(font, fit(count, 192), 8, 103, GOLD, false);
        }
        g.drawString(font, fit(tr("adjust"), 192), 8, 124, DIM, false);
        g.drawString(font, fit(tr(device.family() + ".ports"), 192), 8, 138, LIGHT, false);
        if (device != PROCESS_INTERLOCK) {
            boolean measured = device == LEVEL_VALVE || device == BATCH_DIVERTER && value(PROGRAM) == 1;
            int amount = measured ? value(SENSED) : menu.tankAmount(0);
            g.drawString(font, measured ? tr("level") : "mB", 178, 159, DIM, false);
            String reading = amount < 0 ? "—" : Integer.toString(amount);
            g.drawString(font, reading, Math.min(178, 227 - font.width(reading)), 171, AQUA, false);
            if (device.pump()) {
                g.drawString(font, device.power + (device == METERING_PUMP_TITANIUM ? " EU" : " RU"),
                        178, 192, GOLD, false);
            }
            if (device.buffer()) {
                g.drawString(font, tr("batches"), 181, 192, DIM, false);
                g.drawString(font, String.valueOf(menu.tankAmount(0) / Math.max(1, value(THIRD))), 181, 205, GOLD, false);
            }
        }
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int x = (int) mouseX - leftPos, y = (int) mouseY - topPos;
        int command = -1;
        if (button == 0 && y >= 20 && y < 33) {
            if (x >= 7 && x < 105) command = MODE;
            if (x >= 108 && x < 171 && !action().isEmpty()) command = ACTION;
            if (x >= 174 && x < 225) command = PAUSE;
        }
        if ((button == 0 || button == 1) && x >= 7 && x < 202 && y >= 48) {
            int row = (y - 48) / 29, col = (x - 7) / 39;
            if (row < fields(device) && (y - 48) % 29 < 13 && (x - 7) % 39 < 37 && step(col) >= device.quantum())
                command = ADJUST + row * 10 + col + (button == 0 ? 5 : 0);
        }
        if (command < 0) return super.mouseClicked(mouseX, mouseY, button);
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, command);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F));
        return true;
    }
}
