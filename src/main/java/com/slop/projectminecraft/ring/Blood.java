package com.slop.projectminecraft.ring;

import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.abno.Bleed;
import com.slop.projectminecraft.abno.siltcurrent.SiltEffects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The blood on a Blood Brush (custom data "blood": up to {@link #SLOTS} colours of up to {@link #CAP} units each, "sel" the one
 * picked). Hitting a mob takes a little of its blood, killing it a lot; each mob has its colour (bosses, wardens and players give a
 * vivid one, worth more to the Students). Hitting with a warm colour leaves Rouge on the target (three = a Bleed), a cool one Bleu
 * (three = Sinking); each such hit spends a unit.
 */
public final class Blood {
    private Blood() {}

    public static final int SLOTS = 8, CAP = 64, HIT = 3, KILL = 16;

    /** One colour on the brush. */
    public record Paint(int rgb, int units, boolean vivid) {
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("c", rgb);
            t.putInt("n", units);
            if (vivid) t.putBoolean("v", true);
            return t;
        }

        static Paint load(CompoundTag t) {
            return new Paint(t.getInt("c") & 0xFFFFFF, t.getInt("n"), t.getBoolean("v"));
        }
    }

    // ------------------------------------------------------------------ the brush's store

    public static List<Paint> paints(ItemStack brush) {
        List<Paint> out = new ArrayList<>();
        CustomData d = brush.get(DataComponents.CUSTOM_DATA);
        if (d == null) return out;
        ListTag l = d.copyTag().getList("blood", Tag.TAG_COMPOUND);
        for (int i = 0; i < l.size() && out.size() < SLOTS; i++) out.add(Paint.load(l.getCompound(i)));
        return out;
    }

    public static int selected(ItemStack brush) {
        CustomData d = brush.get(DataComponents.CUSTOM_DATA);
        int n = paints(brush).size();
        return d == null || n == 0 ? 0 : Math.floorMod(d.copyTag().getInt("sel"), n);
    }

    public static void set(ItemStack brush, List<Paint> paints, int sel) {
        List<Paint> kept = paints.stream().filter(p -> p.units > 0).toList();
        CustomData.update(DataComponents.CUSTOM_DATA, brush, t -> {
            ListTag l = new ListTag();
            for (Paint p : kept) l.add(p.save());
            t.put("blood", l);
            t.putInt("sel", kept.isEmpty() ? 0 : Math.floorMod(sel, kept.size()));
        });
    }

    /** The colour picked, or null on a dry brush. */
    public static Paint current(ItemStack brush) {
        List<Paint> p = paints(brush);
        return p.isEmpty() ? null : p.get(selected(brush));
    }

    /** Adds blood of a colour, onto a close enough colour already there if there is one; a full brush takes no new colours. */
    public static boolean add(ItemStack brush, int rgb, boolean vivid, int units) {
        List<Paint> p = new ArrayList<>(paints(brush));
        for (int i = 0; i < p.size(); i++) {
            Paint q = p.get(i);
            if (q.vivid == vivid && dist(q.rgb, rgb) < 28) {
                if (q.units >= CAP) return false;
                p.set(i, new Paint(q.rgb, Math.min(CAP, q.units + units), vivid));
                set(brush, p, selected(brush));
                return true;
            }
        }
        if (p.size() >= SLOTS) return false;
        p.add(new Paint(rgb, Math.min(CAP, units), vivid));
        set(brush, p, p.size() == 1 ? 0 : selected(brush));
        return true;
    }

    /** Takes units of a colour off the brush; false (and nothing taken) if it hasn't that much. */
    public static boolean spend(ItemStack brush, int rgb, int units) {
        List<Paint> p = new ArrayList<>(paints(brush));
        for (int i = 0; i < p.size(); i++) {
            Paint q = p.get(i);
            if (q.rgb == rgb) {
                if (q.units < units) return false;
                p.set(i, new Paint(q.rgb, q.units - units, q.vivid));
                set(brush, p, selected(brush));
                return true;
            }
        }
        return units <= 0;
    }

    public static void select(ServerPlayer p, int dir) {
        ItemStack brush = p.getMainHandItem();
        if (!brush.is(Ring.BLOOD_BRUSH.get())) return;
        List<Paint> paints = paints(brush);
        if (paints.isEmpty()) return;
        set(brush, paints, selected(brush) + Integer.signum(dir));
    }

    static int dist(int a, int b) {
        int dr = (a >> 16 & 255) - (b >> 16 & 255), dg = (a >> 8 & 255) - (b >> 8 & 255), db = (a & 255) - (b & 255);
        return (int) Math.sqrt(dr * dr * 2 + dg * dg * 4 + db * db * 3) / 3;
    }

    // ------------------------------------------------------------------ whose blood is which colour

    static final Map<EntityType<?>, Integer> COLOURS = Map.ofEntries(
            Map.entry(EntityType.ZOMBIE, 0x5E1414), Map.entry(EntityType.HUSK, 0x6E3A1A), Map.entry(EntityType.DROWNED, 0x1E5A58),
            Map.entry(EntityType.ZOMBIE_VILLAGER, 0x4E1C12), Map.entry(EntityType.CREEPER, 0x3E9A2E), Map.entry(EntityType.SKELETON, 0xE4DECB),
            Map.entry(EntityType.STRAY, 0x9CC4CC), Map.entry(EntityType.WITHER_SKELETON, 0x222226), Map.entry(EntityType.SPIDER, 0x3A2030),
            Map.entry(EntityType.CAVE_SPIDER, 0x1E4C5A), Map.entry(EntityType.ENDERMAN, 0x7A2E9E), Map.entry(EntityType.BLAZE, 0xE8820E),
            Map.entry(EntityType.SLIME, 0x7ACC4E), Map.entry(EntityType.MAGMA_CUBE, 0xC8380C), Map.entry(EntityType.SQUID, 0x14142E),
            Map.entry(EntityType.GLOW_SQUID, 0x2ED8C8), Map.entry(EntityType.COW, 0x8E1818), Map.entry(EntityType.PIG, 0xC85A6A),
            Map.entry(EntityType.SHEEP, 0xA01E1E), Map.entry(EntityType.CHICKEN, 0xB82222), Map.entry(EntityType.VILLAGER, 0x9A1A1A),
            Map.entry(EntityType.WITCH, 0x4E2A5E), Map.entry(EntityType.PHANTOM, 0x4A6AA8), Map.entry(EntityType.GUARDIAN, 0x5AA88E),
            Map.entry(EntityType.PILLAGER, 0x7E1616), Map.entry(EntityType.BEE, 0xE8C21E), Map.entry(EntityType.SHULKER, 0x9A6A9A),
            Map.entry(EntityType.PIGLIN, 0xD87A6A), Map.entry(EntityType.HOGLIN, 0xA8481E), Map.entry(EntityType.ENDERMITE, 0x4A2E6A),
            Map.entry(EntityType.SILVERFISH, 0x8A8A8E), Map.entry(EntityType.FROG, 0xC8783A), Map.entry(EntityType.AXOLOTL, 0xE88AA8));

    /** A vivid blood: worth more to the Students. */
    static boolean vivid(LivingEntity e) {
        return e instanceof Player || e.getType() == EntityType.WARDEN || e.getType().is(Tags.EntityTypes.BOSSES);
    }

    public static int colour(LivingEntity e) {
        Integer c = COLOURS.get(e.getType());
        if (e instanceof Player) c = 0xD0102A;
        else if (e.getType() == EntityType.WARDEN) c = 0x0E8C9C;
        else if (e.getType() == EntityType.ENDER_DRAGON) c = 0xC23CF0;
        else if (e.getType() == EntityType.WITHER) c = 0x30F0A0;
        if (c == null) {
            SpawnEggItem egg = SpawnEggItem.byId(e.getType());
            c = egg != null ? egg.getColor(1) & 0xFFFFFF : 0x8E1A1A;
        }
        if (vivid(e) && !(e instanceof Player) && c != 0x0E8C9C && c != 0xC23CF0 && c != 0x30F0A0) c = saturate(c);
        return c;
    }

    static int saturate(int c) {
        float[] hsb = java.awt.Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null);
        return java.awt.Color.HSBtoRGB(hsb[0], Math.min(1f, hsb[1] * 1.4f + 0.2f), Math.min(1f, hsb[2] * 1.2f + 0.15f)) & 0xFFFFFF;
    }

    /** +1 warm (Rouge), -1 cool (Bleu), 0 too grey to tell. */
    public static int temper(int c) {
        float[] hsb = java.awt.Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null);
        if (hsb[1] < 0.22f || hsb[2] < 0.12f) return 0;
        float h = hsb[0] * 360;
        return h < 75 || h >= 300 ? 1 : -1;
    }

    // ------------------------------------------------------------------ events

    static void onHurt(LivingDamageEvent.Post e) {
        if (!(e.getSource().getDirectEntity() instanceof ServerPlayer p) || e.getNewDamage() <= 0) return;
        ItemStack brush = p.getMainHandItem();
        if (!brush.is(Ring.BLOOD_BRUSH.get())) return;
        LivingEntity target = e.getEntity();
        Paint cur = current(brush);
        if (cur != null) {
            int t = temper(cur.rgb);
            if (t != 0 && spend(brush, cur.rgb, 1)) mark(target, t > 0, p);
        }
        if (target.isAlive() && add(brush, colour(target), vivid(target), HIT)) com.slop.projectminecraft.finger.FingerAdvancements.grant(p, "ring/blood");
    }

    static void onDeath(LivingDeathEvent e) {
        if (!(e.getSource().getDirectEntity() instanceof ServerPlayer p)) return;
        ItemStack brush = p.getMainHandItem();
        if (!brush.is(Ring.BLOOD_BRUSH.get())) return;
        LivingEntity target = e.getEntity();
        boolean vivid = vivid(target);
        if (add(brush, colour(target), vivid, KILL)) {
            com.slop.projectminecraft.finger.FingerAdvancements.grant(p, "ring/blood");
            p.level().playSound(null, target.blockPosition(), ModSounds.RING_FILL.get(), SoundSource.PLAYERS, 0.6f, 1f);
            if (vivid) p.displayClientMessage(Component.translatable("item.projectminecraft.blood_brush.vivid").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        } else p.displayClientMessage(Component.translatable("item.projectminecraft.blood_brush.full").withStyle(ChatFormatting.GRAY), true);
    }

    /** Rouge or Bleu on a target (RingEffects: every third stack opens a Bleed, or two Sinking). */
    public static void mark(LivingEntity target, boolean rouge, LivingEntity by) {
        RingEffects.paint(target, rouge, 1, by);
    }
}
