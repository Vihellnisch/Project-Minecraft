package com.slop.projectminecraft.tour;

import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A mob stood on a grey sheet from four sides (front, three quarters, side, back), for comparing with the reference art. */
public class MobSheet extends Screen {
    private static final float[] TURNS = {0, 35, 90, 180};
    private final Function<Level, LivingEntity> make;
    private final boolean walk;
    private float zoom = 1, swing = -1, focus = 1.25f;
    private LivingEntity mob;
    private java.util.function.Consumer<LivingEntity> each;

    MobSheet(Function<Level, LivingEntity> make) {
        this(make, false);
    }

    /** With {@code walk}, the mob is drawn mid-stride (its walk animation kept running). */
    MobSheet(Function<Level, LivingEntity> make, boolean walk) {
        super(Component.literal("sheet"));
        this.make = make;
        this.walk = walk;
    }

    /** Frozen mid-swing at {@code swing} (0 to 1). */
    MobSheet swing(float swing) {
        this.swing = swing;
        return this;
    }

    /** Framed this many blocks above the feet when zoomed (the chest by default). */
    MobSheet focus(float focus) {
        this.focus = focus;
        return this;
    }

    /** Called on the mob every frame before it's drawn (a tour stepping it through poses). */
    MobSheet each(java.util.function.Consumer<LivingEntity> each) {
        this.each = each;
        return this;
    }

    /** Closer: {@code zoom} times larger, framed on the chest. */
    MobSheet zoom(float zoom) {
        this.zoom = zoom;
        return this;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        g.fill(0, 0, width, height, 0xFF6B6B6B);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        Minecraft mc = Minecraft.getInstance();
        if (mob == null && mc.level != null) mob = make.apply(mc.level);
        if (mob == null) return;
        mob.tickCount = (int) (mc.level.getGameTime() % 100000);
        if (each != null) each.accept(mob);
        if (swing >= 0) {
            mob.attackAnim = swing;
            mob.oAttackAnim = swing;
        }
        if (walk) {
            mob.walkAnimation.setSpeed(0.9f);
            mob.walkAnimation.update(0, 0.4f);
        }
        float cw = width / (float) TURNS.length, scale = height * 0.68f / Math.max(1.95f, mob.getBbHeight()) * zoom;
        float feet = zoom == 1 ? height * 0.86f : height * 0.5f + focus * scale;
        for (int i = 0; i < TURNS.length; i++) {
            mob.setYRot(0);
            mob.yRotO = mob.yBodyRot = mob.yBodyRotO = mob.yHeadRot = mob.yHeadRotO = 0;
            mob.setXRot(0);
            Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI).rotateY((float) Math.toRadians(180 + TURNS[i]));
            InventoryScreen.renderEntityInInventory(g, cw * (i + 0.5f), feet, scale, new Vector3f(0, 0, 0), pose, null, mob);
        }
    }
}
