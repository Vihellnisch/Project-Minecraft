package com.slop.projectminecraft.client.abno;

import com.slop.projectminecraft.abno.dreaming.DreamingGear;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Ecstasy's dash, on your own client (which is what moves you): for its ticks your speed is held at
 * {@link DreamingGear#DASH_SPEED} where you dashed, flat (you don't sink mid-dash), so it always covers its 5 blocks whatever
 * you were doing; ledges step up and walls slide you along as any movement does. Then you carry {@link DreamingGear#DASH_EXIT}
 * on and glide out of it instead of stopping dead.
 */
public final class DashClient {
    private DashClient() {}

    static Vec3 dir = Vec3.ZERO;
    static int left;

    public static void start(Vec3 d, int ticks) {
        dir = new Vec3(d.x, 0, d.z).normalize();
        left = ticks;
    }

    /** Before the player moves this tick. */
    @SubscribeEvent
    public static void onTick(ClientTickEvent.Pre e) {
        if (left <= 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.isPaused()) return;
        if (--left > 0) mc.player.setDeltaMovement(dir.x * DreamingGear.DASH_SPEED, 0, dir.z * DreamingGear.DASH_SPEED);
        else {
            // the last push, then the momentum it leaves
            mc.player.setDeltaMovement(dir.x * DreamingGear.DASH_SPEED, 0, dir.z * DreamingGear.DASH_SPEED);
            exit = true;
        }
    }

    static boolean exit;

    /** After the last push has moved you: the speed you carry on with. */
    @SubscribeEvent
    public static void onTickPost(ClientTickEvent.Post e) {
        if (!exit) return;
        exit = false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.setDeltaMovement(dir.x * DreamingGear.DASH_EXIT, mc.player.getDeltaMovement().y, dir.z * DreamingGear.DASH_EXIT);
    }
}
