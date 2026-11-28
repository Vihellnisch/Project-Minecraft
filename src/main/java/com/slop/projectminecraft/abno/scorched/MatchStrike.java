package com.slop.projectminecraft.abno.scorched;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Strike the Match, Fourth Match Flame's E.G.O skill in resonance (the ability key), after Limbus's 4th Match Flame: you pull
 * the burnt match out of the cannon as a jagged, burning blade and strike three times, one press each, one sinner each:
 * <ol>
 * <li>Yi Sang's thrust: a lunge some 6 blocks down your aim (toward a marked target if one is ahead), through everything in the
 * way, setting it alight, a black smear of soot behind you.</li>
 * <li>Rodion's crescent: a wide overhead arc of fire in front of you, the heaviest blow.</li>
 * <li>Ryōshū's calligraphy: you slam the blade down and write the character in fire in the air before you; it ignites.</li>
 * </ol>
 * Then the match is burnt out: it goes back into the cannon and the skill rests. Waiting too long between strikes burns it out
 * early. The state lives on the cannon (custom data: stage, the tick it began, the cooldown), so every client sees and animates it.
 */
public final class MatchStrike {
    private MatchStrike() {
    }

    /** Each strike's length and the tick its blow lands (stage 1..3). */
    public static final int[] LENGTH = {0, 12, 14, 40}, HIT = {0, 3, 6, 7};
    public static final int IGNITE = 30, WAIT = 50, COOLDOWN = 300, EARLY_COOLDOWN = 160;
    public static final float THRUST = 12f, CRESCENT = 16f, SLAM = 6f, BURST = 22f;
    /** Tours: the last blow's targets and damage. */
    public static String last = "";

    static final java.util.Map<UUID, Set<Integer>> HIT_THIS = new java.util.HashMap<>();
    static final java.util.Map<UUID, Vec3> GLYPH = new java.util.HashMap<>(), DASH = new java.util.HashMap<>();

    /** The server stopped (ServerReset): nothing of its world carries over. */
    public static void clearStatics() {
        HIT_THIS.clear();
        GLYPH.clear();
        DASH.clear();
    }

    // ------------------------------------------------------------------ the cannon's state

    static CustomData data(ItemStack s) {
        return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
    }

    public static int stage(ItemStack s) {
        return data(s).copyTag().getInt("MS");
    }

    public static long since(ItemStack s) {
        return data(s).copyTag().getLong("MT");
    }

    public static long cooldownUntil(ItemStack s) {
        return data(s).copyTag().getLong("MC");
    }

    /** Whether the match is out of the cannon (the blade in hand). */
    public static boolean active(ItemStack s) {
        return s.getItem() instanceof FourthMatchCannon && stage(s) > 0;
    }

    static void set(ItemStack s, int stage, long t, long cd) {
        CustomData.update(DataComponents.CUSTOM_DATA, s, tag -> {
            tag.putInt("MS", stage);
            tag.putLong("MT", t);
            if (cd >= 0) tag.putLong("MC", cd);
        });
    }

    /** Tours: ready again at once. */
    public static void resetCooldown(ItemStack s) {
        set(s, 0, 0, 0);
    }

    public static boolean resonating(Player p) {
        return ScorchedGear.wearsAll(p);
    }

    // ------------------------------------------------------------------ the key

    /** The ability key: draw the match (the first strike), or the next strike once this one has landed. */
    public static void press(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator()) return;
        ItemStack s = p.getMainHandItem();
        if (!(s.getItem() instanceof FourthMatchCannon) || !resonating(p)) return;
        long now = p.level().getGameTime();
        int st = stage(s);
        if (st == 0) {
            if (now < cooldownUntil(s)) {
                p.displayClientMessage(Component.literal("The match is still burning back down... " + (cooldownUntil(s) - now + 19) / 20 + " s").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            begin(p, s, 1, now);
            return;
        }
        if (st < 3 && now - since(s) >= LENGTH[st] - 3) begin(p, s, st + 1, now);
    }

    static void begin(ServerPlayer p, ItemStack s, int stage, long now) {
        set(s, stage, now, -1);
        HIT_THIS.put(p.getUUID(), new HashSet<>());
        ServerLevel level = p.serverLevel();
        if (stage == 1) {
            level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.FMF_DRAW.get(), SoundSource.PLAYERS, 1.3f, 1.0f);
        }
        if (stage == 3) {
            p.setDeltaMovement(p.getDeltaMovement().x * 0.3, 0.42, p.getDeltaMovement().z * 0.3);   // a small hop before the slam
            p.hurtMarked = true;
            Vec3 f = flat(p);
            GLYPH.put(p.getUUID(), p.position().add(f.scale(3.6)).add(0, 1.7, 0));
        }
    }

    static Vec3 flat(Player p) {
        Vec3 l = p.getLookAngle();
        Vec3 f = new Vec3(l.x, 0, l.z);
        return f.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : f.normalize();
    }

    // ------------------------------------------------------------------ each tick

    public static void tick(ServerPlayer p) {
        ItemStack s = p.getMainHandItem();
        // the cannon put away mid-combo: burnt out
        for (ItemStack other : p.getInventory().items)
            if (other != s && other.getItem() instanceof FourthMatchCannon && stage(other) > 0) burnOut(p, other, false, false);
        for (ItemStack other : new ItemStack[]{p.getOffhandItem(), p.containerMenu.getCarried()})
            if (other != s && other.getItem() instanceof FourthMatchCannon && stage(other) > 0) burnOut(p, other, false, false);
        if (!active(s)) return;
        if (!resonating(p) || !p.isAlive() || p.isSpectator()) {
            burnOut(p, s, false);
            return;
        }
        int st = stage(s);
        long now = p.level().getGameTime();
        int t = (int) (now - since(s));
        ServerLevel level = p.serverLevel();
        // the blade smoulders
        if (t % 3 == 0) {
            Vec3 h = p.getEyePosition().add(p.getLookAngle().scale(0.9)).add(0, -0.35, 0);
            level.sendParticles(ParticleTypes.SMALL_FLAME, h.x, h.y, h.z, 1, 0.15, 0.15, 0.15, 0.01);
        }
        switch (st) {
            case 1 -> thrust(p, level, t);
            case 2 -> crescent(p, level, t);
            case 3 -> calligraphy(p, level, t);
            default -> {
            }
        }
        if (st == 3 && t >= LENGTH[3]) burnOut(p, s, true);
        else if (t >= LENGTH[st] + WAIT) burnOut(p, s, false);
    }

    /** Yi Sang: the lunge, everything in the way struck once and set alight; a marked target ahead draws it. */
    static void thrust(ServerPlayer p, ServerLevel level, int t) {
        if (t == HIT[1]) {
            Vec3 d = p.getLookAngle();
            LivingEntity mark = markedAhead(p, 10);
            if (mark != null) d = mark.position().add(0, mark.getBbHeight() * 0.5, 0).subtract(p.getEyePosition()).normalize();
            double reach = mark != null ? Math.max(1.0, mark.distanceTo(p) - 1.6) : 5.5;           // stop short of a marked target
            Vec3 v = new Vec3(d.x, Mth.clamp(d.y, -0.2, 0.25), d.z).normalize().scale(Math.min(1.5, reach / 4.0));
            DASH.put(p.getUUID(), v);
            p.setDeltaMovement(v);
            p.hurtMarked = true;
            level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.FMF_THRUST.get(), SoundSource.PLAYERS, 1.4f, 1.0f);
        }
        if (t >= HIT[1] && t <= HIT[1] + 4) {
            Vec3 v = DASH.getOrDefault(p.getUUID(), p.getDeltaMovement());
            p.setDeltaMovement(t < HIT[1] + 4 ? v : v.scale(0.3));          // a steady lunge, about 6 blocks, then it stops dead
            p.hurtMarked = true;
            p.fallDistance = 0;
            // the soot it leaves
            Vec3 c = p.position().add(0, 1.0, 0);
            level.sendParticles(ParticleTypes.SMOKE, c.x, c.y, c.z, 3, 0.2, 0.3, 0.2, 0.0);
            level.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 3, 0.25, 0.3, 0.25, 0.02);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(1.3, 0.4, 1.3).expandTowards(p.getDeltaMovement())))
                strike(p, e, THRUST, 4, 0.4);
        }
    }

    /** Rodion: the wide arc of fire in front, everything in it struck hard. */
    static void crescent(ServerPlayer p, ServerLevel level, int t) {
        if (t == HIT[2] - 3) level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.FMF_CRESCENT.get(), SoundSource.PLAYERS, 1.5f, 1.0f);
        if (t != HIT[2]) return;
        Vec3 f = flat(p), c = p.position().add(0, 1.1, 0);
        int n = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(4.8, 2.2, 4.8))) {
            if (e == p) continue;
            Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(c);
            Vec3 tf = new Vec3(to.x, 0, to.z);
            if (tf.length() > 4.8 + e.getBbWidth() * 0.5 || (tf.lengthSqr() > 0.5 && tf.normalize().dot(f) < Math.cos(Math.toRadians(85)))) continue;
            if (strike(p, e, CRESCENT, 5, 0.9)) n++;
        }
        for (int i = 0; i <= 16; i++) {
            double a = Math.toRadians(-85 + i * 170.0 / 16);
            Vec3 q = c.add(rot(f, a).scale(3.4));
            level.sendParticles(ParticleTypes.FLAME, q.x, q.y + 0.2, q.z, 3, 0.1, 0.15, 0.1, 0.03);
        }
        last = "crescent hit " + n;
    }

    /** Ryōshū: the slam, then the character written in fire before you, stroke by stroke; at the end it ignites. */
    static void calligraphy(ServerPlayer p, ServerLevel level, int t) {
        Vec3 g = GLYPH.getOrDefault(p.getUUID(), p.position().add(flat(p).scale(3.6)).add(0, 1.7, 0));
        if (t == HIT[3]) {
            p.setDeltaMovement(p.getDeltaMovement().x, -0.9, p.getDeltaMovement().z);
            p.hurtMarked = true;
            Vec3 c = p.position().add(flat(p).scale(1.2));
            level.sendParticles(ParticleTypes.LAVA, c.x, c.y + 0.2, c.z, 8, 0.6, 0.1, 0.6, 0);
            level.sendParticles(ParticleTypes.FLAME, c.x, c.y + 0.2, c.z, 30, 1.2, 0.1, 1.2, 0.06);
            level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.FMF_SLAM.get(), SoundSource.PLAYERS, 1.4f, 1.0f);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(2.6, 1.5, 2.6))) strike(p, e, SLAM, 2, 0.3);
        }
        if (t > HIT[3] && t < IGNITE && (t - HIT[3]) % 2 == 0)
            level.playSound(null, net.minecraft.core.BlockPos.containing(g), com.slop.projectminecraft.registry.ModSounds.MATCH_STROKE.get(), SoundSource.PLAYERS, 1.1f, 0.9f + level.random.nextFloat() * 0.3f);
        if (t == IGNITE) {
            HIT_THIS.put(p.getUUID(), new HashSet<>());
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, g.x, g.y, g.z, 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.FLAME, g.x, g.y, g.z, 120, 1.6, 1.6, 1.6, 0.15);
            level.playSound(null, net.minecraft.core.BlockPos.containing(g), com.slop.projectminecraft.registry.ModSounds.MATCH_IGNITE.get(), SoundSource.PLAYERS, 3.0f, 1.0f);
            int n = 0;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(g, g).inflate(4.6))) {
                if (e == p || e.distanceToSqr(g) > 4.6 * 4.6 + 4) continue;
                if (strike(p, e, BURST, 6, 1.0)) n++;
            }
            last = "ignite hit " + n;
        }
    }

    static Vec3 rot(Vec3 f, double a) {
        double c = Math.cos(a), s = Math.sin(a);
        return new Vec3(f.x * c - f.z * s, 0, f.x * s + f.z * c);
    }

    /** One blow: Red (fire), set alight, marked with the match (Mark of the Match); each target once per strike. */
    static boolean strike(ServerPlayer p, LivingEntity e, float dmg, int fire, double knock) {
        if (e == p || !e.isAlive() || e instanceof net.minecraft.world.entity.decoration.ArmorStand) return false;
        Set<Integer> seen = HIT_THIS.computeIfAbsent(p.getUUID(), k -> new HashSet<>());
        if (!seen.add(e.getId())) return false;
        e.invulnerableTime = 0;
        boolean hit = e.hurt(p.damageSources().playerAttack(p), dmg);
        if (hit) {
            e.igniteForSeconds(fire);
            ScorchedGear.mark(e);
            if (knock > 0) {
                Vec3 k = e.position().subtract(p.position());
                k = new Vec3(k.x, 0, k.z);
                if (k.lengthSqr() > 1e-4) e.knockback(knock, -k.normalize().x, -k.normalize().z);
            }
        }
        return hit;
    }

    static LivingEntity markedAhead(ServerPlayer p, double range) {
        LivingEntity best = null;
        double bestD = range * range;
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range))) {
            if (e == p || !e.hasEffect(ScorchedGear.MATCH_MARK)) continue;
            Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
            double d = to.lengthSqr();
            if (d < bestD && to.normalize().dot(look) > Math.cos(Math.toRadians(40))) {
                best = e;
                bestD = d;
            }
        }
        return best;
    }

    /** The match is burnt out: back into the cannon (the blade crumbles to ash), and the skill rests. */
    static void burnOut(ServerPlayer p, ItemStack s, boolean finished) {
        burnOut(p, s, finished, true);
    }

    /** {@code held}: the one in hand (its combo's state goes with it); a stray one put away mid-combo leaves that alone. */
    static void burnOut(ServerPlayer p, ItemStack s, boolean finished, boolean held) {
        long now = p.level().getGameTime();
        set(s, 0, now, now + (finished ? COOLDOWN : EARLY_COOLDOWN));
        if (held) {
            HIT_THIS.remove(p.getUUID());
            GLYPH.remove(p.getUUID());
            DASH.remove(p.getUUID());
        }
        ServerLevel level = p.serverLevel();
        Vec3 h = p.getEyePosition().add(p.getLookAngle().scale(0.9)).add(0, -0.3, 0);
        level.sendParticles(ParticleTypes.ASH, h.x, h.y, h.z, 40, 0.3, 0.3, 0.3, 0.02);
        level.sendParticles(ParticleTypes.SMOKE, h.x, h.y, h.z, 12, 0.2, 0.2, 0.2, 0.02);
        level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.FMF_BURNOUT.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
        if (finished) p.displayClientMessage(Component.literal("With the match completely burnt out, Scorched Girl laughs.").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC), true);
    }
}
