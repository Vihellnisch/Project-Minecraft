package com.slop.projectminecraft.client.identity;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.arsenal.GloveClient;
import com.slop.projectminecraft.client.juice.ImpactFrame;
import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.identity.WildHuntKit;
import com.slop.projectminecraft.network.KitPayload;
import com.slop.projectminecraft.wildhunt.Dullahan;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;

/**
 * The Wild Hunt kit on the client. The greatsword's swing is Beheading (a lunge) or, in the saddle, a dash and a slash: the
 * vanilla hit never happens, the server's kit strikes instead. Right-click and sneak + right-click go through the sword
 * item. B (the Black Silence key, free while you wear the Wild Hunt) calls Dullahan or gets you down. Also the HUD (Coffin,
 * the cooldowns), each player's current skill and when it began (for the animation), and the big moments' impact frames.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class KitClient {
    private KitClient() {}

    /** Per player: their skill, the client tick it began, their Coffin, their tier, Requiem's spot and whether it's too big. */
    static final class Kit {
        byte skill;
        long start;
        int coffin, tier = 1;
        Vec3 at = Vec3.ZERO;
        boolean big;
    }

    static final Map<Integer, Kit> KIT = new HashMap<>();
    static long clientTicks;
    static long readyProcession, readyRequiem, readyMount;
    static boolean bWasDown;
    /** The last swing asked for (one lunge per swing, even before the server answers). */
    static long lastSwing = -99;

    public static void receive(KitPayload p) {
        Kit k = KIT.computeIfAbsent(p.entity(), e -> new Kit());
        if (p.skill() != k.skill) k.start = clientTicks;     // a new one began (or ended)
        k.skill = p.skill();
        k.coffin = p.coffin();
        k.tier = p.tier();
        k.at = new Vec3(p.tx(), p.ty(), p.tz());
        k.big = p.big();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && p.entity() == mc.player.getId()) {
            readyProcession = clientTicks + p.cdProcession();
            readyRequiem = clientTicks + p.cdRequiem();
            readyMount = clientTicks + p.cdMount();
        }
    }

    @org.jetbrains.annotations.Nullable
    static Kit of(Entity e) {
        return KIT.get(e.getId());
    }

    /** What this player is doing for the animation: {skill, ticks into it (with partial)}; skill 0 for none. */
    public static float[] skill(Entity e, float partial) {
        Kit k = KIT.get(e.getId());
        if (k == null || k.skill == 0) return new float[]{0, 0};
        return new float[]{k.skill, clientTicks - k.start + partial};
    }

    /** Right-click on something that does its own thing (a door, a chest, a lever, a villager): left to it, no skill. */
    static boolean interactive(Minecraft mc) {
        if (mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult eh) {
            var t = eh.getEntity();
            return t instanceof net.minecraft.world.entity.npc.Npc || t instanceof net.minecraft.world.entity.decoration.ItemFrame
                    || t instanceof net.minecraft.world.entity.vehicle.VehicleEntity || t instanceof com.slop.projectminecraft.wildhunt.HeathcliffNpc
                    || t instanceof net.minecraft.world.entity.OwnableEntity o && o.getOwnerUUID() != null;
        }
        if (mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult bh && bh.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && mc.level != null) {
            var st = mc.level.getBlockState(bh.getBlockPos());
            var b = st.getBlock();
            return st.getMenuProvider(mc.level, bh.getBlockPos()) != null || b instanceof net.minecraft.world.level.block.BaseEntityBlock
                    || st.is(net.minecraft.tags.BlockTags.DOORS) || st.is(net.minecraft.tags.BlockTags.TRAPDOORS) || st.is(net.minecraft.tags.BlockTags.FENCE_GATES)
                    || st.is(net.minecraft.tags.BlockTags.BUTTONS) || st.is(net.minecraft.tags.BlockTags.BEDS) || b instanceof net.minecraft.world.level.block.LeverBlock
                    || b instanceof net.minecraft.world.level.block.CraftingTableBlock || b instanceof net.minecraft.world.level.block.AnvilBlock;
        }
        return false;
    }

    static boolean wearingSword(Minecraft mc) {
        return mc.player != null && IdentityClient.shown(mc.player) == Identity.WILD_HUNT && Identity.bound(mc.player.getMainHandItem());
    }

    /** The swing: never a plain hit. Beheading's lunge (or Dullahan's dash) here, the blow from the server. */
    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.isUseItem() && e.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND && wearingSword(mc) && !interactive(mc)) {
            // right-click: Memorial Procession, or holding sneak, Requiem (Lament in the saddle: the server can't tell you're
            // sneaking up there, riding clears it each tick, so the key's state goes with the ask)
            e.setCanceled(true);
            e.setSwingHand(false);
            IdentityClient.send(Identity.A_USE, mc.options.keyShift.isDown() ? 1 : 0, 0);
            return;
        }
        if (!e.isAttack() || !wearingSword(mc)) return;
        e.setCanceled(true);
        e.setSwingHand(false);
        Kit k = of(mc.player);
        if (k != null && k.skill != 0 || clientTicks - lastSwing < 8) return;
        lastSwing = clientTicks;
        Vec3 f = Vec3.directionFromRotation(0, mc.player.getYRot());
        if (mc.player.getVehicle() instanceof Dullahan d) {
            Vec3 v = d.getDeltaMovement();
            d.setDeltaMovement(f.x * 1.0, v.y, f.z * 1.0);
        } else if (mc.player.onGround()) {
            Vec3 v = mc.player.getDeltaMovement();
            mc.player.setDeltaMovement(v.x + f.x * 0.55, v.y + 0.05, v.z + f.z * 0.55);
        }
        IdentityClient.send(Identity.A_SKILL, 0, 0);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            KIT.clear();
            readyProcession = readyRequiem = readyMount = 0;
            bWasDown = false;
            clientTicks = 0;
            lastSwing = -99;
            return;
        }
        if (mc.isPaused()) return;
        clientTicks++;
        boolean down = GloveClient.WHEEL_KEY.isDown();
        if (down && !bWasDown && mc.screen == null && IdentityClient.shown(mc.player) == Identity.WILD_HUNT) IdentityClient.send(Identity.A_MOUNT, 0, 0);
        bWasDown = down;
        // the dash keeps going a few ticks
        Kit k = of(mc.player);
        if (k != null && k.skill == WildHuntKit.S_DASH && clientTicks - k.start < 5 && mc.player.getVehicle() instanceof Dullahan d) {
            Vec3 f = Vec3.directionFromRotation(0, mc.player.getYRot());
            d.setDeltaMovement(f.x * 0.9, d.getDeltaMovement().y, f.z * 0.9);
        }
        // the big moments' impact frames (anyone's, if they're near)
        for (Map.Entry<Integer, Kit> en : KIT.entrySet()) {
            Kit q = en.getValue();
            Entity who = mc.level.getEntity(en.getKey());
            if (who == null || who.distanceTo(mc.player) > 32) continue;
            long t = clientTicks - q.start;
            if ((q.skill == WildHuntKit.S_REQUIEM || q.skill == WildHuntKit.S_LAMENT) && !q.big) {
                if (t == WildHuntKit.R_CATCH) ImpactFrame.trigger(ImpactFrame.RED, 110);
                if (t == WildHuntKit.R_SMASH - 1) ImpactFrame.trigger(ImpactFrame.WHITE, 160);
                if (t == WildHuntKit.R_SMASH + 2) ImpactFrame.trigger(ImpactFrame.RED, 140);
            }
            if ((q.skill == WildHuntKit.S_REQUIEM || q.skill == WildHuntKit.S_LAMENT) && q.big) {
                if (t == WildHuntKit.B_SMACK) ImpactFrame.trigger(ImpactFrame.RED, 100);
                if (t == WildHuntKit.B_SLAM) ImpactFrame.trigger(ImpactFrame.WHITE, 180);
                if (t == WildHuntKit.B_THUNDER[1]) ImpactFrame.trigger(ImpactFrame.VIOLET, 120);
            }
            if (q.skill == WildHuntKit.S_PROCESSION && t == WildHuntKit.P_GHOST) ImpactFrame.trigger(ImpactFrame.VIOLET, 140);
        }
    }

    /** The HUD: Coffin's ten marks over the hotbar, and the moves (their controls and cooldowns) beside it. */
    public static void render(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || IdentityClient.shown(mc.player) != Identity.WILD_HUNT) return;
        Kit k = of(mc.player);
        int coffin = k == null ? 0 : k.coffin, tier = k == null ? 1 : k.tier;
        int w = g.guiWidth(), h = g.guiHeight();
        int x0 = w / 2 - 91, y = h - 49 - (mc.player.isCreative() ? 0 : 10);
        g.drawString(mc.font, Component.translatable("gui.projectminecraft.kit.coffin"), x0, y - 10, 0xFFC8A060, true);
        for (int i = 0; i < WildHuntKit.MAX_COFFIN; i++) {
            int cx = x0 + 40 + i * 9;
            g.fill(cx, y - 10, cx + 7, y - 2, 0xFF1A1210);
            if (i < coffin) g.fill(cx + 1, y - 9, cx + 6, y - 3, tier >= 2 && i < 2 ? 0xFF5ED6C8 : 0xFFB07848);
        }
        boolean riding = mc.player.getVehicle() instanceof Dullahan;
        String[][] moves = {{"LMB", riding ? "Dash" : "Behead"}, {"RMB", "Proc."}, {"Sh+R", riding ? "Lament" : "Requiem"},
                {GloveClient.WHEEL_KEY.getTranslatedKeyMessage().getString(), riding ? "Down" : "Ride"}};
        long[] ready = {0, readyProcession, readyRequiem, readyMount};
        int sx = w / 2 + 96, sy = h - 22;
        for (int i = 0; i < moves.length; i++) {
            boolean locked = i == 2 && tier < 3;
            int bx = sx + i * 30;
            g.fill(bx, sy, bx + 28, sy + 20, locked ? 0xA0101010 : 0xC0181418);
            long left = ready[i] - clientTicks;
            if (!locked && left > 0) g.fill(bx, sy, bx + 28, sy + 20, 0x90000000);
            g.drawCenteredString(mc.font, moves[i][0], bx + 14, sy + 2, locked ? 0xFF505050 : 0xFFE8DCC0);
            String low = !locked && left > 0 ? String.valueOf((left + 19) / 20) : moves[i][1];
            g.pose().pushPose();
            g.pose().translate(bx + 14, sy + 12, 0);
            g.pose().scale(0.7f, 0.7f, 1);
            g.drawCenteredString(mc.font, low, 0, 0, locked ? 0xFF404040 : left > 0 ? 0xFFE06060 : 0xFFC8A060);
            g.pose().popPose();
        }
    }
}
