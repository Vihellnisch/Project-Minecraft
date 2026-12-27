package com.slop.projectminecraft.index;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.boss.BossFight;
import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.network.FxPayload;
import com.slop.projectminecraft.network.Network;
import com.slop.projectminecraft.registry.ModSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * What's left of Yan past the padlock: he floats, armless, his {@link YanHand}s apart from him, and fights by giving orders.
 * <ol>
 * <li><b>Apart:</b> he keeps away and hardly feels what's thrown at him; the hands do the fighting. A hand worn down goes limp, and unless
 * the other goes too he has it repaired.</li>
 * <li><b>Merged:</b> both limp. They shut in front of him and he only endures, while the Distorted Blade falls, and falls. What hits the
 * hands half gets through; get round them.</li>
 * <li><b>Split</b> at 60%: free of them, and they of him. Lower, nearer, the orders quicker, the blade in between. Both limp again and
 * he's bent double for a while, with nothing in front of him.</li>
 * </ol>
 * All through it he Prescribes to you, too ({@link Orders}).
 */
public class YanDistorted extends IndexMob {
    public static final int SHIELD = 1, ORDER = 2, REPAIR = 3, BLADE = 4, SPLIT = 5, BORN = 6, BENT = 7, DOWN = 8;
    static final String[] CLIPS = {null, "shield", "order", "repair", "blade", "split", "born", "bent", "down"};
    static final int[] LENGTH = {0, 0, 26, 40, 44, 40, 56, 0, 60};
    /** FX_ORDER's size, by which it was. */
    static final int ATTACK = 0, PROTECT = 1, VIGIL = 2;
    static final int ORDER_LASTS = 160, BENT_T = 170;
    /** Share of his health he comes free of them at. */
    static final float FREE = 0.6f;

    enum Phase { BORN, APART, MERGED, SPLIT, DOWN }

    Phase phase = Phase.BORN;
    private Vec3 home = Vec3.ZERO;
    @Nullable YanHand right, left;
    final Map<UUID, Float> dealt = new HashMap<>();
    private final ServerBossEvent bar = BossFight.track(new ServerBossEvent(Component.translatable("projectminecraft.boss.yan.bar"), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10));
    /** Ticks into his move; till his next order, the next blade, the next Prescript; till an order wears off; bent so long; blades left of this fall. */
    int t, order, blade, slip, attack, protect, vigil, bent, falls, brand, lock, said, gone;
    private int last = -1;
    private boolean over;
    final Orders orders = new Orders(this);

    public YanDistorted(EntityType<? extends YanDistorted> type, Level level) {
        super(type, level);
        noCulling = true;
        noPhysics = true;
        setNoGravity(true);
        bar.setVisible(false);
    }

    @Override
    public String figure() {
        return "yan_distorted";
    }

    @Override
    public String clip(int state) {
        return state < CLIPS.length ? CLIPS[state] : null;
    }

    // =================================================================== coming to be

    static YanDistorted born(ServerLevel sl, Vec3 at, float yaw, Vec3 home) {
        YanDistorted y = Index.YAN_DISTORTED.get().create(sl);
        y.moveTo(at.x, at.y + 0.3, at.z, yaw, 0);
        y.yBodyRot = y.yHeadRot = yaw;
        y.home = home;
        y.kept = false;
        y.setPersistenceRequired();
        sl.addFreshEntity(y);
        y.act(BORN);
        Blades.fx(sl, Blades.FX_FLASH, at.add(0, 1.4, 0), at, 4);
        Blades.shake(sl, at, 30, 0.8);
        sl.playSound(null, at.x, at.y, at.z, ModSounds.INDEX_BORN.get(), net.minecraft.sounds.SoundSource.HOSTILE, 2f, 1f);
        sl.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 1.2, at.z, 90, 0.7, 1.0, 0.7, 0.3);
        return y;
    }

    /** His hands, torn loose and on their chains. */
    void hands() {
        for (boolean l : new boolean[]{false, true}) {
            YanHand h = Index.YAN_HAND.get().create(level());
            Vec3 at = rest(l);
            Vec3 from = position().add(at.subtract(position()).scale(0.35));
            h.moveTo(from.x, floor(), from.z, getYRot(), 0);
            h.yBodyRot = h.yHeadRot = getYRot();
            h.kept = false;
            h.of(this, l);
            h.setPersistenceRequired();
            level().addFreshEntity(h);
            h.setHealth(YanHand.WHOLE);
            h.begin(YanHand.RISE, null);
            h.rest = 40;
            if (l) left = h;
            else right = h;
        }
        sound(ModSounds.INDEX_HANDS.get(), 2f, 0.9f);
    }

    void fight() {
        if (right == null || left == null) hands();
        phase = Phase.APART;
        setState(IDLE);
        bar.setVisible(true);
        order = 50;
        slip = 260;
        brand = 200;
        lock = 340;
        say(6);
        ProjectMinecraft.LOGGER.info("Index: Yan's distorted, and fights");
    }

    // =================================================================== what the hands ask of him

    double floor() {
        return home.y;
    }

    boolean fighting() {
        return phase == Phase.APART || phase == Phase.MERGED || phase == Phase.SPLIT;
    }

    boolean vigil() {
        return vigil > 0;
    }

    Vec3 front() {
        return Vec3.directionFromRotation(0, getYRot());
    }

    /** Whom they strike: whoever's come down here (and what belongs to them). */
    boolean foe(LivingEntity e) {
        if (!e.isAlive() || e instanceof IndexMob) return false;
        return e instanceof Player p ? !p.isCreative() && !p.isSpectator() : e instanceof net.minecraft.world.entity.OwnableEntity o && o.getOwnerUUID() != null || e.getTags().contains("index_mark");
    }

    private List<LivingEntity> foes() {
        return level().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(home, home).inflate(34, 14, 38), e -> foe(e) && (e instanceof Player || e.getTags().contains("index_mark")));
    }

    List<ServerPlayer> players() {
        List<ServerPlayer> l = new ArrayList<>();
        for (LivingEntity e : foes()) if (e instanceof ServerPlayer p) l.add(p);
        return l;
    }

    @Nullable
    LivingEntity nearest(Vec3 at) {
        LivingEntity best = null;
        for (LivingEntity e : foes()) if (best == null || e.distanceToSqr(at) < best.distanceToSqr(at)) best = e;
        return best;
    }

    /** Between a hand's moves. */
    int pause() {
        return (phase == Phase.SPLIT ? 16 : 26) + random.nextInt(phase == Phase.SPLIT ? 14 : 24) - (attack > 0 ? 12 : 0);
    }

    /** A blow lands. False if it didn't. */
    boolean land(IndexMob by, LivingEntity e, float mult, int erosion, Vec3 push) {
        float amount = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * mult * (attack > 0 ? 1.35f : 1);
        e.invulnerableTime = 0;
        if (!e.hurt(damageSources().mobAttack(by), amount)) return false;
        if (erosion > 0) IndexEffects.erode(e, erosion);
        if (push.lengthSqr() > 0) {
            e.setDeltaMovement(push);
            e.hurtMarked = true;
        }
        Blades.fx((ServerLevel) level(), Proxy.FX_HIT_BLUE, e.position().add(0, e.getBbHeight() * 0.55, 0), e.position(), 1);
        level().playSound(null, e.blockPosition(), ModSounds.INDEX_CLAW.get(), net.minecraft.sounds.SoundSource.HOSTILE, 0.6f + 0.6f * mult, 0.95f + random.nextFloat() * 0.1f);
        return true;
    }

    /** {@code h} is hit. Merged, it's he who feels half of it. */
    boolean handHit(YanHand h, LivingEntity by, DamageSource src, float amount) {
        orders.struck(by, h);
        if (phase == Phase.MERGED) return wound(src, amount * 0.5f);
        if (h.limp()) return false;
        float cut = amount * (protect > 0 ? 0.5f : 1);
        if (!h.take(src, cut)) return false;
        count(by, amount * 0.5f);
        return true;
    }

    private void count(LivingEntity by, float n) {
        if (by instanceof ServerPlayer p && !p.isCreative()) dealt.merge(p.getUUID(), n, Float::sum);
    }

    // =================================================================== being hit

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        if (!fighting() || !(src.getEntity() instanceof LivingEntity by) || by instanceof IndexMob || state() == SPLIT) return false;
        orders.struck(by, this);
        return wound(src, amount * (phase == Phase.APART ? 0.4f : phase == Phase.MERGED ? 1 : bent > 0 ? 1.25f : 0.8f));
    }

    private boolean wound(DamageSource src, float amount) {
        float had = getHealth();
        invulnerableTime = 0;
        if (!super.hurt(src, amount)) return false;
        if (src.getEntity() instanceof LivingEntity by) count(by, Math.max(0, had - getHealth()));
        if (phase != Phase.SPLIT && fighting() && getHealth() <= getMaxHealth() * FREE) split();
        return true;
    }

    /** (He doesn't die: he comes to the end of it.) */
    @Override
    public void setHealth(float h) {
        if (h < 1 && !over && !isNoAi() && phase != Phase.BORN && !level().isClientSide) {
            super.setHealth(1);
            if (phase != Phase.DOWN) end();
        } else super.setHealth(h);
    }

    // =================================================================== every tick

    private void act(int state) {
        setState(state);
        t = 0;
    }

    private void sound(net.minecraft.sounds.SoundEvent s, float vol, float pitch) {
        level().playSound(null, getX(), getY() + 1, getZ(), s, net.minecraft.sounds.SoundSource.HOSTILE, vol, pitch);
    }

    void say(int line) {
        if (said > 0 && line != 7 && line != 11) return;
        said = 100;
        Loom.say((ServerLevel) level(), getEyePosition(), Loom.YAN, line);
    }

    /** Where a hand waits: between him and them, out to its own side. */
    private Vec3 rest(boolean l) {
        Vec3 f = front(), side = new Vec3(-f.z, 0, f.x).scale(l ? -1 : 1);                      // (his left is on the right of whoever faces him)
        double bob = Math.sin((tickCount + (l ? 40 : 0)) * 0.08) * 0.15;
        if (phase == Phase.MERGED) return new Vec3(getX(), floor() + 0.1, getZ()).add(f.scale(2.3)).add(side.scale(1.35));
        return new Vec3(getX(), floor() + 0.8 + bob, getZ()).add(f.scale(phase == Phase.BORN ? 2.4 : 3.6)).add(side.scale(4.6));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel sl = (ServerLevel) level();
        if (Loom.stray(this)) {
            discard();
            return;
        }
        t++;
        if (said > 0) said--;
        if (home == Vec3.ZERO) home = position();
        if (phase == Phase.DOWN) {
            down(sl);
            return;
        }
        if (phase == Phase.BORN) {
            for (YanHand h : new YanHand[]{right, left}) if (h != null) h.drive(this, rest(h == left));
            if (t >= LENGTH[BORN] && state() == BORN) act(IDLE);
            return;
        }
        if (attack > 0) attack--;
        if (protect > 0) protect--;
        if (vigil > 0) vigil--;
        bar.setProgress(getHealth() / getMaxHealth());
        for (ServerPlayer p : sl.players()) if (p.position().subtract(home).horizontalDistance() < 40) bar.addPlayer(p);
        else bar.removePlayer(p);
        LivingEntity near = nearest(position());
        if (near == null) {
            gone++;
            for (YanHand h : new YanHand[]{right, left}) if (h != null) h.drive(this, rest(h == left));
            return;
        }
        gone = 0;
        hover(near);
        orders.tick(sl);
        for (YanHand h : new YanHand[]{right, left}) if (h != null) h.drive(this, rest(h == left));
        int len = LENGTH[state()];
        if (len > 0 && t >= len) act(phase == Phase.MERGED ? SHIELD : bent > 0 ? BENT : IDLE);
        if (right == null || left == null || right.isRemoved() || left.isRemoved()) return;
        switch (phase) {
            case APART -> {
                command(sl);
                if (right.state() == YanHand.LIMP && left.state() == YanHand.LIMP) merge();
            }
            case MERGED -> blades(sl, 74, 2 + random.nextInt(2));
            default -> {
                if (bent > 0) {
                    if (--bent == 0) repair(true);
                } else if (right.limp() && left.limp()) {
                    if (state() != REPAIR) {
                        bent = BENT_T;
                        act(BENT);
                        falls = 0;
                        say(19);
                    }
                } else {
                    command(sl);
                    blades(sl, 210, 1 + random.nextInt(2));
                }
            }
        }
        if (--slip <= 0 && orders.none() && bent == 0) {
            slip = (phase == Phase.SPLIT ? 380 : 480) + random.nextInt(160);
            orders.give(sl);
        }
    }

    /** Where he keeps himself. */
    private void hover(LivingEntity near) {
        Vec3 off = home.subtract(near.position()).multiply(1, 0, 1), dir = off.length() < 1.5 ? position().subtract(near.position()).multiply(1, 0, 1).normalize() : off.normalize();
        Vec3 to = phase == Phase.MERGED ? home.add(0, 0, -5) : near.position().add(dir.scale(phase == Phase.SPLIT ? 7.5 : 12)).subtract(home).multiply(1, 0, 1);
        if (phase != Phase.MERGED) to = home.add(to.length() > 15 ? to.normalize().scale(15) : to);
        double high = phase == Phase.MERGED ? 0.4 : bent > 0 ? 0.1 : phase == Phase.SPLIT ? 1.3 : 2.8;
        Vec3 d = new Vec3(to.x, floor() + high, to.z).subtract(position()).scale(0.06);
        double most = bent > 0 ? 0.05 : phase == Phase.SPLIT ? 0.2 : 0.17;
        if (bent > 0) d = new Vec3(0, d.y * 2, 0);
        if (d.length() > most) d = d.normalize().scale(most);
        setPos(position().add(d));
        Vec3 look = YanHand.flat(near.position().subtract(position()));
        float yaw = (float) (Mth.atan2(look.z, look.x) * Mth.RAD_TO_DEG) - 90;
        setYRot(Mth.approachDegrees(getYRot(), yaw, bent > 0 ? 0 : phase == Phase.MERGED ? 1.3f : 6));
        yBodyRot = yHeadRot = getYRot();
    }

    // =================================================================== orders

    /** Has the hands do something, and now and then says so. */
    private void command(ServerLevel sl) {
        boolean quick = phase == Phase.SPLIT;
        brand--;
        lock--;
        if (--order <= 0 && state() == IDLE) {
            YanHand slack = right.limp() ? right : left.limp() ? left : null;
            if (slack != null && slack.slack > (quick ? 200 : 260)) {
                repair(false);
                order = quick ? 100 : 150;
                return;
            }
            int which;
            do which = random.nextInt(3); while (which == last);
            last = which;
            act(ORDER);
            order = (quick ? 130 : 190) + random.nextInt(60);
            int lasts = ORDER_LASTS;
            if (which == ATTACK) {
                attack = lasts;
                for (YanHand h : new YanHand[]{right, left}) h.rest = Math.min(h.rest, 10);
            } else if (which == PROTECT) protect = lasts;
            else vigil = lasts;
            for (YanHand h : new YanHand[]{right, left}) if (!h.limp()) Blades.fx(sl, Blades.FX_ORDER, getEyePosition(), h.position().add(0, 1.6, 0), (1 + which) / 10.0);
            sound(ModSounds.INDEX_ORDER.get(), 1.6f, 1f);
            if (random.nextInt(3) == 0) say(12 + which);
        }
        for (YanHand h : new YanHand[]{right, left}) {
            YanHand other = h == right ? left : right;
            // (one at a time, unless he's told them to attack or he's free)
            if (h.state() != IDLE || h.rest > 0 || other.busy() && !other.limp() && attack <= 0 && (!quick || random.nextInt(24) != 0)) continue;
            LivingEntity e = pick();
            if (e == null) continue;
            int move;
            if (brand <= 0) {
                move = YanHand.BRAND;
                brand = quick ? 190 : 280;
            } else if (lock <= 0) {
                move = YanHand.LOCK;
                lock = quick ? 230 : 330;
            } else {
                int r = random.nextInt(10);
                move = r < 4 ? YanHand.FIST : r < 7 ? YanHand.COMPRESS : YanHand.FLURRY;
            }
            h.begin(move, e);
        }
    }

    @Nullable
    private LivingEntity pick() {
        List<LivingEntity> l = foes();
        return l.isEmpty() ? null : l.get(random.nextInt(l.size()));
    }

    private void repair(boolean all) {
        act(REPAIR);
        sound(ModSounds.INDEX_REPAIR.get(), 1.6f, 1f);
        say(all ? 10 : 15);
        for (YanHand h : new YanHand[]{right, left}) {
            if (h.limp()) {
                Blades.fx((ServerLevel) level(), Blades.FX_ORDER, getEyePosition(), h.position().add(0, 1, 0), 0.4);
                Blades.after((ServerLevel) level(), 26, sl -> {
                    if (!h.isRemoved() && phase != Phase.MERGED && phase != Phase.DOWN) h.rouse(YanHand.BACK);
                });
            } else h.setHealth(Math.min(YanHand.WHOLE, h.getHealth() + 30));
        }
    }

    // =================================================================== the blade

    private void blades(ServerLevel sl, int every, int many) {
        if (falls > 0) {
            if (t >= 23 && (t - 23) % 16 == 0) {
                falls--;
                for (LivingEntity e : foes()) {
                    // (where they are; every other one, where they're going)
                    Vec3 v = falls % 2 == 1 && e instanceof ServerPlayer p ? p.getKnownMovement().multiply(1, 0, 1) : Vec3.ZERO;
                    if (v.length() > 0.4) v = v.normalize().scale(0.4);
                    Vec3 at = e.position().add(v.scale(Blades.BLADE_T * 0.6));
                    Blades.blade(sl, new Vec3(at.x, floor(), at.z), this::foe, x -> land(this, x, 1.7f, 2, YanHand.flat(x.position().subtract(at)).scale(0.7).add(0, 0.4, 0)));
                }
            }
            return;
        }
        if (--blade > 0 || state() != IDLE && state() != SHIELD || orders.holdsStill()) return;
        blade = every + random.nextInt(24);
        falls = many;
        act(BLADE);
        if (random.nextInt(3) == 0) say(8);
    }

    // =================================================================== from one part to the next

    private void merge() {
        phase = Phase.MERGED;
        attack = protect = vigil = 0;
        act(SHIELD);
        blade = 60;
        for (YanHand h : new YanHand[]{right, left}) h.begin(YanHand.SHIELD, null);
        sound(ModSounds.INDEX_ENDURE.get(), 1.8f, 0.95f);
        say(16);
        ProjectMinecraft.LOGGER.info("Index: Yan's hands are limp; merged at {}", getHealth());
    }

    private void split() {
        phase = Phase.SPLIT;
        act(SPLIT);
        falls = 0;
        blade = 170;
        order = 60;
        attack = protect = vigil = 0;
        removeAllEffects();
        ServerLevel sl = (ServerLevel) level();
        Blades.after(sl, 14, l -> {
            if (isRemoved() || phase == Phase.DOWN) return;
            Blades.fx(l, Blades.FX_FLASH, position().add(0, 2, 0), position(), 6);
            Blades.shake(l, position(), 30, 0.7);
            sound(ModSounds.INDEX_UNLOCK.get(), 2f, 0.85f);
            for (LivingEntity e : Blades.round(l, position(), 7, 6, this::foe)) {
                Vec3 off = YanHand.flat(e.position().subtract(position())).scale(1.5);
                e.setDeltaMovement(off.x, 0.45, off.z);
                e.hurtMarked = true;
            }
            for (YanHand h : new YanHand[]{right, left}) if (h != null && !h.isRemoved()) {
                h.removeAllEffects();
                h.rouse(Math.max(BACK_SPLIT, h.getHealth()));
            }
        });
        say(7);
        ProjectMinecraft.LOGGER.info("Index: Yan splits from his hands at {}", getHealth());
    }

    /** What the hands come back with, once he's free of them. */
    static final float BACK_SPLIT = 80;

    // =================================================================== the end of it

    /** Whoever's watching, stood where the scene wants them: {@code ahead} of him and {@code aside}, a step apart, looking his way. */
    void place(double ahead, double aside) {
        Vec3 f = front(), side = new Vec3(-f.z, 0, f.x);
        int i = 0;
        for (ServerPlayer p : players()) {
            double s = aside + (aside == 0 ? (i + 1) / 2 * (i % 2 == 0 ? 1.4 : -1.4) : i * 1.4 * Math.signum(aside));
            Vec3 at = new Vec3(getX(), floor(), getZ()).add(f.scale(ahead)).add(side.scale(s)), to = position().subtract(at);
            at = room(p, at);
            p.teleportTo((ServerLevel) level(), at.x, at.y, at.z, (float) (net.minecraft.util.Mth.atan2(to.z, to.x) * net.minecraft.util.Mth.RAD_TO_DEG) - 90, -8);
            i++;
        }
    }

    /** There, or this side of the wall, or up on whatever's there. */
    private Vec3 room(ServerPlayer p, Vec3 at) {
        Vec3 from = new Vec3(getX(), floor() + 1.2, getZ()), to = at.add(0, 1.2, 0);
        var hit = level().clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) at = hit.getLocation().add(from.subtract(to).normalize().scale(0.6)).subtract(0, 1.2, 0);
        for (double up = 0; up <= 3; up += 0.5) if (level().noCollision(p, p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(at.add(0, up, 0)))) return at.add(0, up, 0);
        return at;
    }

    /** (index yan win: they've done it all.) False if he isn't to be fought just now. */
    boolean give(ServerPlayer p) {
        if (!fighting()) return false;
        dealt.merge(p.getUUID(), getMaxHealth(), Float::sum);
        setHealth(0);
        return true;
    }

    private void end() {
        phase = Phase.DOWN;
        act(DOWN);
        bar.setVisible(false);
        for (ServerPlayer p : players()) p.removeEffect(IndexEffects.EROSION);
        orders.clear();
        bent = falls = 0;
        for (YanHand h : new YanHand[]{right, left}) if (h != null) h.begin(YanHand.FALL, null);
        place(2.5, -5);
        ServerLevel sl = (ServerLevel) level();
        Vec3 f = front();
        for (ServerPlayer p : sl.getPlayers(p -> p.distanceToSqr(this) < 64 * 64)) Network.sendTo(p, FxPayload.at(FxPayload.YAN_SCENE, new Vec3(getX(), floor(), getZ())).to(f).data(Loom.SCENE_END));
        sound(ModSounds.INDEX_PADLOCK_OPEN.get(), 2f, 1f);
        say(11);
        ProjectMinecraft.LOGGER.info("Index: the padlock opens");
    }

    private void down(ServerLevel sl) {
        setPos(position().lerp(new Vec3(getX(), floor() + 0.1, getZ()), 0.08));
        if (t == 34) for (YanHand h : new YanHand[]{right, left}) if (h != null) {
            sl.sendParticles(ParticleTypes.SQUID_INK, h.getX(), floor() + 0.8, h.getZ(), 24, 1.2, 0.4, 1.2, 0.03);
            h.discard();
        }
        if (t < 60) return;
        Vec3 at = new Vec3(getX(), floor(), getZ());
        Blades.fx(sl, Blades.FX_FLASH, at.add(0, 1.2, 0), at, 5);
        sound(ModSounds.INDEX_LETTERS.get(), 1.6f, 0.8f);
        sl.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 1.2, at.z, 26, 0.5, 0.8, 0.5, 0.06);
        Yan y = Loom.stand(sl, Index.YAN.get().create(sl), at, getYRot());
        rewards(sl, y);
        y.last();
        over = true;
        discard();
    }

    /**
     * What he leaves: the stamp the first time, slips to call him again, Index Thread; to everyone who fought him (the co-op rule), his card
     * till they've the Identity, and the Mirror's sight of it, once {@code y} has said what he has to say.
     */
    private void rewards(ServerLevel sl, Yan y) {
        ServerPlayer best = null;
        float most = 0;
        for (var en : dealt.entrySet()) if (sl.getServer().getPlayerList().getPlayer(en.getKey()) instanceof ServerPlayer p && en.getValue() > most) {
            most = en.getValue();
            best = p;
        }
        List<ServerPlayer> earned = new ArrayList<>(Identity.helpers(sl, dealt, best, this));
        if (best != null) earned.add(0, best);
        Vec3 at = position().add(front().scale(1.8)).add(0, 0.6, 0);
        if (best != null && !IndexData.data(best).getBoolean("stamped")) {
            IndexData.edit(best, t -> t.putBoolean("stamped", true));
            drop(sl, at, new ItemStack(Index.FORGERS_STAMP.get()), best);
        }
        if (best != null) drop(sl, at, new ItemStack(Index.UNSENT_PRESCRIPT.get(), 2), best);
        if (best != null) drop(sl, at, new ItemStack(Index.INDEX_THREAD.get(), 3), best);
        for (ServerPlayer p : earned) {
            if (Moirai.lacks(p)) drop(sl, at, new ItemStack(Index.INDEX_CARD.get()), p);
            if (!Identity.sawVision(p, Identity.INDEX)) {
                Identity.markVision(p, Identity.INDEX);
                y.shows.add(p.getUUID());
            }
            if (Loom.beaten(p)) IndexAdvancements.grant(p, "again");
            IndexData.edit(p, t -> t.putBoolean("yan_beaten", true));
            IndexAdvancements.grant(p, "loom");
            IndexAdvancements.grant(p, "yan");
            p.sendSystemMessage(Component.translatable("msg.projectminecraft.index.yan_beaten").withStyle(ChatFormatting.WHITE, ChatFormatting.ITALIC));
        }
        if (Loom.ROOMS.get(Loom.slotAt(getX())) instanceof Loom.Room r) r.praise = y.shows.isEmpty() ? Yan.LAST + 10 : Yan.LAST + 145;      // (after the vision)
        ProjectMinecraft.LOGGER.info("Index: Yan's beaten by {}; {} earned it", best == null ? "nobody" : best.getName().getString(), earned.size());
    }

    private static void drop(ServerLevel sl, Vec3 at, ItemStack s, ServerPlayer to) {
        ItemEntity it = new ItemEntity(sl, at.x, at.y, at.z, s);
        it.setTarget(to.getUUID());
        it.setUnlimitedLifetime();
        it.setDefaultPickUpDelay();
        sl.addFreshEntity(it);
    }

    // =================================================================== what he is

    @Override
    public void remove(RemovalReason why) {
        bar.removeAllPlayers();
        orders.clear();
        if (!level().isClientSide) for (YanHand h : new YanHand[]{right, left}) if (h != null && !h.isRemoved()) h.discard();
        super.remove(why);
    }

    @Override
    public void travel(Vec3 v) {}

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity e) {}

    @Override
    public boolean isInWall() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new YanHand.Turned(this);
    }
}
