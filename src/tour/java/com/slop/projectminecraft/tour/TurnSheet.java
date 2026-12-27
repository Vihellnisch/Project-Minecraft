package com.slop.projectminecraft.tour;

import java.util.ArrayList;
import java.util.List;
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

/** Some mobs side by side, turning on the spot ({@link #turn} degrees), for turntable GIFs. */
public class TurnSheet extends Screen {
    private final List<Function<Level, LivingEntity>> make;
    private final List<LivingEntity> mobs = new ArrayList<>();
    /** Blocks tall the screen is; how fast they walk on the spot (0: stand). */
    private final float tall, walk;
    float turn;

    TurnSheet(float tall, float walk, List<Function<Level, LivingEntity>> make) {
        super(Component.literal("turn"));
        this.make = make;
        this.tall = tall;
        this.walk = walk;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        g.fill(0, 0, width, height, 0xFF7896AA);
    }

    @Override
    public void tick() {
        for (LivingEntity m : mobs) {
            m.tickCount++;
            m.walkAnimation.update(walk, 1);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        Minecraft mc = Minecraft.getInstance();
        if (mobs.isEmpty() && mc.level != null) make.forEach(f -> mobs.add(f.apply(mc.level)));
        float cw = width / (float) make.size(), scale = height / tall;
        for (int i = 0; i < mobs.size(); i++) {
            LivingEntity m = mobs.get(i);
            m.yRotO = m.yBodyRot = m.yBodyRotO = m.yHeadRot = m.yHeadRotO = 0;
            m.setYRot(0);
            m.setXRot(0);
            Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI).rotateX((float) Math.toRadians(-6)).rotateY((float) Math.toRadians(180 + turn));
            InventoryScreen.renderEntityInInventory(g, cw * (i + 0.5f), height * 0.9f, scale, new Vector3f(0, 0, 0), pose, null, m);
        }
    }
}
