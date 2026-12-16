/* SPDX-License-Identifier: LGPL-3.0-or-later
 * Adapted from GregTech 6 Community Edition (cf23824fb676cc66f280537de606e03157b9619d).
 */

package com.lombinaxmasson.ssite.client;

import com.lombinaxmasson.ssite.machine.ReactorTier;
import com.lombinaxmasson.ssite.machine.LogisticsDevice;
import com.lombinaxmasson.ssite.machine.runtime.MachineDefinition;
import com.lombinaxmasson.ssite.machine.runtime.MachineGui;
import com.lombinaxmasson.ssite.machine.runtime.MachineMenu;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import gregtech.client.gui.FluidRecipeScreen;
import gregtech.client.gui.GuiTemplates;
import gregtech.client.gui.MachineContainerScreen;
import gregtech.client.gui.RecipeViewerNavigation;
import gregtech.content.registry.GTFluidType;
import gregtech.content.registry.GTFluids;
import gregtech.engine.fluid.FluidSlotAmountOverlay;
import gregtech.engine.fluid.FluidUnits;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
//? if >=1.21.1 {
/*import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;
*///?} else {
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.fluids.FluidStack;
//?}

import java.util.ArrayList;
import java.util.List;

/** Draws a machine from its definition and GUI sheet. */
public class MachineScreen extends MachineContainerScreen<MachineMenu> implements FluidRecipeScreen {
    @Override public FluidStack fluidAt(int mouseX, int mouseY) {
        for (int i = 0; i < declaration.fluids().size(); i++) {
            var tank = declaration.fluids().get(i);
            if (mouseX >= leftPos + tank.x() && mouseX < leftPos + tank.x() + MachineGui.TANK_WIDTH
                    && mouseY >= topPos + tank.y() && mouseY < topPos + tank.y() + MachineGui.TANK_HEIGHT)
                return menu.tankFluid(i).copy();
        }
        return FluidStack.EMPTY;
    }
    private final ResourceLocation texture;
    private final MachineDefinition declaration;
    private final List<Hover> hovers = new ArrayList<>();
    private final List<ToggleButton> toggles = new ArrayList<>();
    private final MachineProgressRenderer progressRenderer = new MachineProgressRenderer();

    public static MachineScreen create(MachineMenu menu, Inventory inventory, Component title) {
        var device = LogisticsDevice.find(menu.machine().machineType());
        if (device != null) return new MachineLogisticsScreen(menu, inventory, title, device);
        if (ReactorTier.of(menu.machine().machineType()) != null)
            return new LargeProcessReactorScreen(menu, inventory, title);
        return new MachineScreen(menu, inventory, title);
    }

    protected MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.declaration = menu.machine().declaration();
        this.imageWidth = declaration.guiWidth();
        this.imageHeight = declaration.guiHeight();
        this.inventoryLabelY = imageHeight - 94;
        this.texture = ResourceLocation.tryParse(declaration.gui());
    }

    @Override
    protected ItemStack titleIcon() {
        return new ItemStack(menu.machine().getBlockState().getBlock());
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        toggles.clear();
        if (texture != null) GuiTemplates.background(graphics, texture, leftPos, topPos, imageWidth, imageHeight, menu.slots);
        for (int i = 0; i < menu.machineSlotCount(); i++) {
            Slot slot = menu.slots.get(i);
            blit(graphics, leftPos + slot.x - 1, topPos + slot.y - 1,
                    MachineGui.UV_SLOT_U, MachineGui.UV_SLOT_V,
                    MachineGui.SLOT, MachineGui.SLOT);
        }
        drawGauges(graphics);
        drawProgress(graphics);
        for (int toggle = 0; toggle < declaration.toggles().size(); toggle++) drawToggle(graphics, toggle);
    }

    protected void drawGauges(GuiGraphics graphics) {
        hovers.clear();
        drawEnergy(graphics);
        for (int tank = 0; tank < declaration.fluids().size(); tank++) drawTank(graphics, tank);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        for (Hover hover : hovers) {
//? if >=1.21.1 {
/*            if (hover.contains(mouseX, mouseY))
                graphics.renderTooltip(font, hover.lines, java.util.Optional.empty(), mouseX, mouseY);
*///?} else {
            if (hover.contains(mouseX, mouseY)) graphics.renderComponentTooltip(font, hover.lines, mouseX, mouseY);
//?}
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (ToggleButton toggle : toggles) {
                if (toggle.area.contains(mouseX, mouseY)) {
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, toggle.id);
                    minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F));
                    return true;
                }
            }
            if (overProgress(mouseX - leftPos, mouseY - topPos)) {
                for (String key : declaration.recipeMaps())
                    if (RecipeViewerNavigation.open(gregtech.engine.recipe.RecipeMap.RECIPE_MAPS.get(key))) return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    protected void drawEnergy(GuiGraphics graphics) {
        if (declaration.energy() == null && !declaration.emitsEnergy()) return;
        var type = declaration.energy() == null ? declaration.output().type() : declaration.energy().type();
        int left = leftPos + declaration.energyX();
        int top = topPos + declaration.energyY();
        long max = menu.machine().energyBarMax();
        drawEnergyBar(graphics, left, top, menu.storedEnergy(), max);
        hovers.add(new Hover(left, top, MachineGui.ENERGY_WIDTH, MachineGui.ENERGY_HEIGHT,
                energyTooltip(Component.translatable("gui.ssite.machine.energy", menu.storedEnergy(), max, type.name()))));
    }

    protected void drawEnergyBar(GuiGraphics graphics, int left, int top, long amount, long max) {
        blit(graphics, left, top, MachineGui.UV_ENERGY_U, MachineGui.UV_ENERGY_V,
                MachineGui.ENERGY_WIDTH, MachineGui.ENERGY_HEIGHT);
        int filled = scaled(amount, max, MachineGui.ENERGY_HEIGHT);
        blit(graphics, left, top + MachineGui.ENERGY_HEIGHT - filled,
                MachineGui.UV_ENERGY_FULL_U, MachineGui.ENERGY_HEIGHT - filled,
                MachineGui.ENERGY_WIDTH, filled);
    }

    protected List<Component> energyTooltip(Component stored) { return List.of(stored); }

    protected boolean showFluidAmounts() { return true; }

    /** Dedicated meters may replace the fluid sprite while retaining fluid lookup and tooltips. */
    protected boolean drawTankMeter(GuiGraphics g, int tank, int left, int top, int amount, int capacity) {
        return false;
    }

    private void drawTank(GuiGraphics graphics, int tank) {
        var slot = declaration.fluids().get(tank);
        int left = leftPos + slot.x();
        int top = topPos + slot.y();
        FluidStack fluid = menu.tankFluid(tank);
        int amount = menu.tankAmount(tank);
        hovers.add(new Hover(left, top, MachineGui.TANK_WIDTH, MachineGui.TANK_HEIGHT,
                fluidTooltip(fluid, amount, slot.capacity())));
        if (drawTankMeter(graphics, tank, left, top, amount, slot.capacity())) return;
        blit(graphics, left, top, MachineGui.UV_TANK_U, MachineGui.UV_TANK_V,
                MachineGui.TANK_WIDTH, MachineGui.TANK_HEIGHT);
        int filled = scaled(amount, slot.capacity(), MachineGui.TANK_HEIGHT - 2);
        if (filled > 0 && !fluid.isEmpty())
            drawTankFill(graphics, fluid, left + 1, top + MachineGui.TANK_HEIGHT - 1, filled);
        blit(graphics, left, top, MachineGui.UV_TANK_MARKS_U, MachineGui.UV_TANK_V,
                MachineGui.TANK_WIDTH, MachineGui.TANK_HEIGHT);
        if (showFluidAmounts()) {
            drawFluidAmount(graphics, font, amount, left + 1, top + 1,
                    MachineGui.TANK_WIDTH - 2, MachineGui.TANK_HEIGHT - 2);
        }
    }

    private void drawTankFill(GuiGraphics graphics, FluidStack fluid, int x, int bottom, int filled) {
        IClientFluidTypeExtensions extensions = IClientFluidTypeExtensions.of(fluid.getFluid());
//? if >=1.21.1 {
/*        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(extensions.getStillTexture(fluid));
        int tint = extensions.getTintColor(fluid);
        float red = ((tint >> 16) & 0xFF) / 255.0F;
        float green = ((tint >> 8) & 0xFF) / 255.0F;
        float blue = (tint & 0xFF) / 255.0F;
*///?} else {
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(extensions.getStillTexture());
        int tint = extensions.getTintColor();
        graphics.setColor(((tint >> 16) & 0xFF) / 255.0F, ((tint >> 8) & 0xFF) / 255.0F, (tint & 0xFF) / 255.0F, 1.0F);
//?}
        for (int drawn = 0; drawn < filled; drawn += 16) {
            int height = Math.min(16, filled - drawn);
//? if >=1.21.1 {
/*            graphics.blit(x, bottom - drawn - height, 0, MachineGui.TANK_WIDTH - 2, height,
                    sprite, red, green, blue, 1.0F);
*///?} else {
            graphics.blit(x, bottom - drawn - height, 0, MachineGui.TANK_WIDTH - 2, height, sprite);
//?}
        }
//? if <1.21.1 {
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
//?}
    }

    protected boolean overProgress(double x, double y) {
        var arrow = declaration.progress();
        return x >= arrow.x() && x < arrow.x() + MachineGui.PROGRESS_WIDTH
                && y >= arrow.y() && y < arrow.y() + MachineGui.PROGRESS_HEIGHT;
    }

    protected void drawProgress(GuiGraphics graphics) {
        int left = leftPos + declaration.progress().x();
        int top = topPos + declaration.progress().y();
        blit(graphics, left, top, MachineGui.UV_ARROW_U, MachineGui.UV_ARROW_V,
                MachineGui.PROGRESS_WIDTH, MachineGui.PROGRESS_HEIGHT);
        progressRenderer.draw(graphics, texture, left, top, MachineGui.UV_ARROW_U, MachineGui.UV_ARROW_FULL_V,
                MachineGui.PROGRESS_WIDTH, MachineGui.PROGRESS_HEIGHT, menu.progress());
        hovers.add(new Hover(left, top, MachineGui.PROGRESS_WIDTH, MachineGui.PROGRESS_HEIGHT,
                List.of(Component.translatable("gui.ssite.machine.progress", Math.round(menu.progress() * 100)))));
    }

    private void drawToggle(GuiGraphics graphics, int toggle) {
        var placed = declaration.toggles().get(toggle);
        int left = leftPos + placed.x();
        int top = topPos + placed.y();
        boolean on = menu.isOn(toggle);
        blit(graphics, left, top, on ? MachineGui.UV_TOGGLE_ON_U : MachineGui.UV_TOGGLE_OFF_U,
                MachineGui.UV_TOGGLE_V, MachineGui.SLOT, MachineGui.SLOT);
        Hover area = new Hover(left, top, MachineGui.SLOT, MachineGui.SLOT, List.of(
                Component.translatable(placed.translationKey()),
                Component.translatable(on ? "gui.ssite.machine.on" : "gui.ssite.machine.off")));
        hovers.add(area);
        toggles.add(new ToggleButton(area, toggle));
    }

    protected final void blit(GuiGraphics graphics, int x, int y, int u, int v, int width, int height) {
        if (texture != null && width > 0 && height > 0) graphics.blit(texture, x, y, u, v, width, height);
    }

    private static int scaled(long value, long max, int size) {
        if (value <= 0 || max <= 0) return 0;
        return (int) Math.max(1, Math.min(size, (double) value / max * size));
    }

    private record Hover(int x, int y, int width, int height, List<Component> lines) {
        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    private record ToggleButton(Hover area, int id) {}

    private static List<Component> fluidTooltip(FluidStack fluid, long amount, long capacity) {
        if (fluid.isEmpty()) return List.of(Component.translatable("gui.gt6ce.empty")
                .append("/" + (capacity == Long.MAX_VALUE ? "∞" : Long.toString(capacity)) + FluidUnits.unit()));
        var result = new ArrayList<Component>();
        var entry = GTFluids.entryForFluid(fluid.getFluid());
        if (entry != null) result.add(GTFluidType.describe(entry, GTFluids.sanitizePath(entry.registryName())));
//? if >=1.21.1 {
/*        else result.add(fluid.getHoverName());
*///?} else {
        else result.add(fluid.getDisplayName());
//?}
        result.addAll(GTFluidType.describeTooltip(fluid, amount, capacity, false));
        return result;
    }

    private static void drawFluidAmount(GuiGraphics graphics, Font font, long liters, int x, int y, int width, int height) {
        String text = FluidUnits.compact(liters);
        if (text.isEmpty()) return;
        float scale = Math.min(1.0F, (width - 1.0F) / Math.max(1, font.width(text)));
        graphics.pose().pushPose();
        graphics.pose().translate(FluidSlotAmountOverlay.x(x, font.width(text)), y + height - font.lineHeight * scale, 200);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, text, 0, 0, 0xFFFFFF, true);
        graphics.pose().popPose();
    }

    /** Fractional texture clipping and a one-tick transition between authoritative progress samples. */
    private static final class MachineProgressRenderer {
        private float from, target;
        private long changedAt = -1;

        float sample(float progress) {
            long now = Util.getMillis();
            progress = Math.max(0, Math.min(1, progress));
            // A new recipe or reset must never interpolate backwards through the completed batch.
            if (changedAt < 0 || progress < target || progress == 0 || progress == 1) {
                from = target = progress;
                changedAt = now;
            } else if (progress != target) {
                from = interpolated(now);
                target = progress;
                changedAt = now;
            }
            return interpolated(now);
        }

        private float interpolated(long now) {
            float fraction = Math.max(0, Math.min(1, (now - changedAt) / 50.0F));
            return from + (target - from) * fraction;
        }

        void draw(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v,
                  int width, int height, float progress) {
            drawFraction(graphics, texture, x, y, u, v, width, height, 256, 256, sample(progress));
        }

        static void drawFraction(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v,
                                 int width, int height, int textureWidth, int textureHeight, float progress) {
            float filled = width * Math.max(0, Math.min(1, progress));
            if (texture == null || filled <= 0) return;
            // Integer GuiGraphics.blit/scissor bounds snap to GUI pixels. Clip geometry and UVs together instead.
            graphics.flush();
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderTexture(0, texture);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            var pose = graphics.pose().last().pose();
            float right = x + filled, bottom = y + height;
            float u0 = u / (float) textureWidth, u1 = (u + filled) / textureWidth;
            float v0 = v / (float) textureHeight, v1 = (v + height) / (float) textureHeight;
//? if >=1.21.1 {
            /*var buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            buffer.addVertex(pose, x, y, 0).setUv(u0, v0);
            buffer.addVertex(pose, x, bottom, 0).setUv(u0, v1);
            buffer.addVertex(pose, right, bottom, 0).setUv(u1, v1);
            buffer.addVertex(pose, right, y, 0).setUv(u1, v0);
            BufferUploader.drawWithShader(buffer.buildOrThrow());
*///?} else {
            var buffer = Tesselator.getInstance().getBuilder();
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            buffer.vertex(pose, x, y, 0).uv(u0, v0).endVertex();
            buffer.vertex(pose, x, bottom, 0).uv(u0, v1).endVertex();
            buffer.vertex(pose, right, bottom, 0).uv(u1, v1).endVertex();
            buffer.vertex(pose, right, y, 0).uv(u1, v0).endVertex();
            BufferUploader.drawWithShader(buffer.end());
//?}
            RenderSystem.disableBlend();
        }
    }
}
