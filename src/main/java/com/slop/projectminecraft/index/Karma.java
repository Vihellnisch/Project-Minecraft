package com.slop.projectminecraft.index;

import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.index.PrescriptTracker.Live;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * What it costs to disobey, 0 to 100, in five levels: a slap on the wrist (20), little cruelties (40), Proselytes come to collect (60),
 * a Proxy is sent a Prescript about you (80), all three are (100). An atonement obeyed, and it's all forgiven.
 */
public final class Karma {
    private Karma() {}

    public static final int[] AT = {20, 40, 60, 80, 100};
    /** Ticks between little cruelties, and between collections (at least; as much again at random). */
    static final int CRUEL_EVERY = 4800, COLLECT_EVERY = 18000;
    static final String[] PROXIES = {"Esther", "Hubert", "Gloria"};

    public static int level(int karma) {
        int l = 0;
        while (l < AT.length && karma >= AT[l]) l++;
        return l;
    }

    public static int level(ServerPlayer p) {
        return level(IndexData.karma(p));
    }

    public static void set(ServerPlayer p, int n) {
        int before = level(p), to = Mth.clamp(n, 0, IndexData.MOST_KARMA);
        IndexData.edit(p, t -> t.putInt("karma", to));
        IndexData.show(p);
        for (int l = before + 1; l <= level(to); l++) risen(p, l);
        if (level(to) < 4 && before >= 4 || to == 0) HuntDirector.callOff(p);
        if (level(to) != before) ProjectMinecraft.LOGGER.info("Index: {}'s Karma is {} (level {})", p.getName().getString(), to, level(to));
    }

    private static void risen(ServerPlayer p, int l) {
        String who = p.getName().getString();
        switch (l) {
            case 1 -> {
                notice(p, "To " + who + ":\nIt has been noticed. Hold out your hand.");
                if (p.getHealth() > 2) p.hurt(p.damageSources().magic(), 1);
                p.addEffect(new MobEffectInstance(MobEffects.UNLUCK, 24000, 0, false, false, true));
            }
            case 2 -> {
                notice(p, "To " + who + ":\nIt has been noticed twice. Small things will now go wrong. They will be exactly as small as we decide.");
                IndexData.edit(p, t -> t.putInt("cruelty", 300));
            }
            case 3 -> {
                notice(p, "To " + who + ":\nSome of ours will come by for what you owe. Do not tidy up.");
                IndexData.edit(p, t -> t.putInt("collect", 400));
            }
            case 4 -> {
                String x = proxy(p);
                notice(p, "To Proxy " + x + ":\nFind the one called " + who + ". Ask them nothing. Be finished before the third candle.\n(A copy has been sent to " + who + ", so that they may look forward to it.)");
            }
            default -> notice(p, "To Proxies Esther, Hubert and Gloria:\nThe one called " + who + " is to be taken out of the pattern. One night, or as many nights as it takes.\nTo " + who
                    + ":\nThere is one order left that would undo this. It will reach you.");
        }
        Members.sound(p, (l >= 4 ? ModSounds.INDEX_BELL : ModSounds.INDEX_BLOT).get(), 1f, 1f);
    }

    /** Which of the three was sent word about them. */
    static String proxy(ServerPlayer p) {
        if (!IndexData.data(p).contains("proxy")) IndexData.edit(p, t -> t.putInt("proxy", p.getRandom().nextInt(PROXIES.length)));
        return PROXIES[Mth.clamp(IndexData.data(p).getInt("proxy"), 0, PROXIES.length - 1)];
    }

    static void notice(ServerPlayer p, String text) {
        ItemStack s = Slip.notice(text);
        if (!p.getInventory().add(s)) p.drop(s, false);
        p.sendSystemMessage(Component.translatable("msg.projectminecraft.index.notice").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC));
    }

    /** Villagers will have nothing to do with them (unless that's the very thing they've been told to do). */
    static boolean shunned(ServerPlayer p) {
        if (!IndexData.member(p) || level(p) < 2) return false;
        Live l = PrescriptTracker.live(p);
        return l.open == null || l.open.steps.stream().noneMatch(s -> s.act().equals("trade"));
    }

    // ------------------------------------------------------------------ what goes on meanwhile

    static void tick(ServerPlayer p, Live l) {
        if (p.tickCount % 20 != 10) return;
        int level = level(p);
        if (level >= 2 && down(p, "cruelty")) {
            IndexData.edit(p, t -> t.putInt("cruelty", CRUEL_EVERY + p.getRandom().nextInt(CRUEL_EVERY)));
            if (p.getRandom().nextBoolean() || !ash(p)) shuffle(p);
        }
        if (level >= 3 && down(p, "collect")) {
            boolean came = p.serverLevel().getDifficulty() != Difficulty.PEACEFUL && collect(p, 3) > 0;
            IndexData.edit(p, t -> t.putInt("collect", came ? COLLECT_EVERY + p.getRandom().nextInt(COLLECT_EVERY) : 600));
        }
    }

    private static boolean down(ServerPlayer p, String what) {
        int n = IndexData.data(p).getInt(what) - 20;
        IndexData.edit(p, t -> t.putInt(what, n));
        return n <= 0;
    }

    /** Everything on their hotbar is somewhere else on it. */
    static void shuffle(ServerPlayer p) {
        var inv = p.getInventory();
        List<ItemStack> bar = new ArrayList<>();
        for (int i = 0; i < 9; i++) bar.add(inv.getItem(i));
        java.util.Collections.rotate(bar, 1 + p.getRandom().nextInt(8));
        for (int i = 0; i < 9; i++) inv.setItem(i, bar.get(i));
        p.displayClientMessage(Component.translatable("msg.projectminecraft.index.shuffled").withStyle(ChatFormatting.DARK_AQUA), true);
        Members.sound(p, ModSounds.INDEX_TAKE.get(), 1f, 0.9f);
    }

    /** Some of what they'd have eaten is ash. */
    static boolean ash(ServerPlayer p) {
        List<ItemStack> food = new ArrayList<>();
        for (int i = 0; i < 36; i++) if (p.getInventory().getItem(i).has(DataComponents.FOOD)) food.add(p.getInventory().getItem(i));
        if (food.isEmpty()) return false;
        ItemStack s = food.get(p.getRandom().nextInt(food.size()));
        Component name = s.getHoverName();
        s.shrink(1 + p.getRandom().nextInt(4));
        p.displayClientMessage(Component.translatable("msg.projectminecraft.index.ash", name).withStyle(ChatFormatting.DARK_AQUA), true);
        p.serverLevel().sendParticles(ParticleTypes.ASH, p.getX(), p.getY() + 1, p.getZ(), 40, 0.3, 0.4, 0.3, 0.02);
        Members.sound(p, ModSounds.INDEX_ASH.get(), 0.9f, 1f);
        return true;
    }

    /** {@code n} Proselytes about them, come for what they owe. The first has what was taken before, if they want it back. */
    static int collect(ServerPlayer p, int n) {
        int made = 0, look = p.getRandom().nextInt(Proselyte.LOOKS.length);
        for (int i = 0; i < n; i++) {
            Vec3 at = Members.spot(p, 11 + i * 1.5);
            Proselyte q = at == null ? null : Index.PROSELYTE.get().create(p.level());
            if (q == null) continue;
            q.moveTo(at.x + (i - 1) * 1.1, at.y, at.z, p.getYRot() + 180, 0);
            if (!p.level().noCollision(q)) q.moveTo(at.x, at.y, at.z, p.getYRot() + 180, 0);
            q.setLook((look + i) % Proselyte.LOOKS.length);
            q.collector(p);
            if (i == 0) q.carry(back(p));
            p.level().addFreshEntity(q);
            made++;
        }
        if (made > 0) {
            p.sendSystemMessage(Component.translatable("msg.projectminecraft.index.collect").withStyle(ChatFormatting.DARK_AQUA));
            ProjectMinecraft.LOGGER.info("Index: {} Proselytes come to collect from {}", made, p.getName().getString());
        }
        return made;
    }

    static boolean maySteal() {
        return Config.PRESCRIPT_CRUELTY.get() == Config.Cruelty.ANYTHING;
    }

    /** A Proselyte got away with something: the next to come will have it on them. */
    static void taken(ServerPlayer p, ItemStack s) {
        IndexData.edit(p, t -> {
            ListTag l = t.getList("taken", Tag.TAG_COMPOUND);
            l.add(s.save(p.registryAccess(), new CompoundTag()));
            t.put("taken", l);
        });
    }

    private static List<ItemStack> back(ServerPlayer p) {
        List<ItemStack> l = new ArrayList<>();
        for (Tag t : IndexData.data(p).getList("taken", Tag.TAG_COMPOUND)) ItemStack.parse(p.registryAccess(), t).ifPresent(l::add);
        IndexData.edit(p, t -> t.remove("taken"));
        return l;
    }
}
