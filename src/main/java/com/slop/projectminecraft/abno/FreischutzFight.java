package com.slop.projectminecraft.abno;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.network.AbnoBannerPayload;
import com.slop.projectminecraft.network.MagicShotPayload;
import com.slop.projectminecraft.registry.ModParticles;
import com.slop.projectminecraft.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Suppressing Der Freischütz. He never leaves his cell; he fires through portals anywhere in the ruin, through walls.
 * <ul>
 * <li>Seven segments. Hits don't take his health; they fill the stagger bar. A full bar costs him a segment and staggers him.</li>
 * <li>A round: he fires his next bullet (the cell door locked, the lines shown before they fire), then lowers the rifle a few
 * seconds (the door open: go in and hit him). Staggered, he loses the segment and slumps; then the next bullet.</li>
 * <li>His bullets, in order, round and round: Magic (lines at you; step off), Inevitable (a circle locks on and lands whatever
 * you do; Slowness), Captivating (Weakness), Ruthless (at every living thing in the ruin, pets too; Fragile), Silent (at
 * everyone; a disarm), Flooding (three volleys of crossing lines; find the lanes), the Seventh (it comes down on one of you),
 * and Despair (he shoots himself: a segment, free). Bullet n burns with Dark Flame n.</li>
 * <li>Down to three segments, his Dark Flame: everyone in the ruin, him too, is Fragile and the floor smoulders.</li>
 * <li>Beaten: his egg, Enkephalin, his materials, observation. Everyone dead or gone: he's contained again, nothing paid.</li>
 * </ul>
 */
public final class FreischutzFight {
    static final int ATTACK = 0, WINDOW = 1, STAGGERED = 2, INTRO = 3;
    static final String[] NAMES = {"Magic Bullet", "Inevitable Bullet", "Captivating Bullet", "Ruthless Bullets", "Silent Bullet",
            "Flooding Bullets", "The Seventh Bullet", "Bullet of Despair"};
    /** Doors held shut while he fires (players can't open them). */
    static final Set<BlockPos> LOCKED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    final WorkConsoleBlockEntity c;
    final ServerLevel level;
    int segments = 7, bullet = 0, phase = ATTACK, quiet;
    float stagger;
    long phaseUntil;
    final List<Shot> shots = new ArrayList<>();
    final List<BlockPos> doors = new ArrayList<>();
    final Set<UUID> fighters = new HashSet<>();
    final ServerBossEvent bar = com.slop.projectminecraft.boss.BossFight.track(new ServerBossEvent(Component.literal("Der Freischütz"), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS));
    final ServerBossEvent staggerBar = com.slop.projectminecraft.boss.BossFight.track(new ServerBossEvent(Component.literal("Stagger"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10));

    /** A bullet on its way: from a to b at {@code fireAt}; {@code target} set, it homes onto them (it lands whatever they do). */
    static final class Shot {
        Vec3 a, b;
        long fireAt;
        float damage;
        int burn, kind;
        LivingEntity target;
        boolean everything;
    }

    long attackStart;

    /** Ticks he's been held still (Stasis): his fight stands still with him. */
    private long held;

    long now() {
        return level.getGameTime() - held;
    }

    public int segments() {
        return segments;
    }

    public int bullet() {
        return bullet;
    }

    /** 0 firing, 1 the rifle lowered (the door open), 2 staggered, 3 the opening name card. */
    public int phase() {
        return phase;
    }

    public long windowLeft() {
        return phaseUntil - now();
    }

    public long attackAge() {
        return now() - attackStart;
    }

    FreischutzFight(WorkConsoleBlockEntity c, ServerLevel level) {
        this.c = c;
        this.level = level;
        staggerBar.setProgress(0);
    }

    AABB ruin() {
        return AABB.encapsulatingFullBlocks(c.ruinA, c.ruinB);
    }

    /** Him, wherever in the ruin he is now (after a stagger he's somewhere else). */
    Freischutz boss() {
        if (bossId != null && level.getEntity(bossId) instanceof Freischutz f && f.isAlive()) return f;
        List<Freischutz> l = level.getEntitiesOfClass(Freischutz.class, roamed ? ruin().inflate(2, 12, 2) : c.cell());
        if (l.isEmpty()) return null;
        bossId = l.get(0).getUUID();
        return l.get(0);
    }

    public Freischutz bossEntity() {
        return boss();
    }

    /** His tracked entity, and whether he's left his cell yet (the cell door stops mattering then). */
    UUID bossId;
    boolean roamed;

    /**
     * After a stagger he's gone: smoke where he stood, and he steps out somewhere else in the ruin, away from everyone
     * (a crack of his rifle and a column of dark flame there for a moment, to find him by).
     */
    void blink() {
        Freischutz f = boss();
        if (f == null) return;
        Vec3 to = spot(f);
        if (to == null) return;
        Vec3 from = f.position();
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, from.x, from.y + 1, from.z, 40, 0.4, 0.9, 0.4, 0.02);
        level.sendParticles(ModParticles.DARK_FLAME.get(), from.x, from.y + 1, from.z, 30, 0.4, 0.9, 0.4, 0.02);
        level.playSound(null, from.x, from.y, from.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.5f, 0.5f);
        f.teleportTo(to.x, to.y, to.z);
        roamed = true;
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, to.x, to.y + 1, to.z, 40, 0.4, 0.9, 0.4, 0.02);
        level.playSound(null, to.x, to.y, to.z, ModSounds.MAGIC_CIRCLE.get(), SoundSource.HOSTILE, 3.0f, 0.5f);
        arrivedAt = now();
        tell("He's gone. Find him.", ChatFormatting.AQUA);
    }

    long arrivedAt = -1000;

    /** A standing spot on the ruin's floor, clear of walls, far from the players and from where he was. */
    Vec3 spot(Freischutz f) {
        AABB r = ruin();
        int y = (int) Math.floor(r.minY);
        Vec3 best = null;
        double bestScore = -1;
        for (int i = 0; i < 60; i++) {
            double x = Math.floor(r.minX + 1 + level.random.nextDouble() * (r.getXsize() - 2)) + 0.5;
            double z = Math.floor(r.minZ + 1 + level.random.nextDouble() * (r.getZsize() - 2)) + 0.5;
            BlockPos feet = BlockPos.containing(x, y, z);
            if (!level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP)) continue;
            Vec3 at = new Vec3(x, y, z);
            if (!level.noCollision(f, f.getDimensions(f.getPose()).makeBoundingBox(at))) continue;
            double near = 1e9;
            for (UUID id : fighters) {
                ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
                if (p != null) near = Math.min(near, p.position().distanceTo(at));
            }
            double score = Math.min(near, 20) + Math.min(f.position().distanceTo(at), 16) * 0.5;
            if (score > bestScore) {
                bestScore = score;
                best = at;
            }
        }
        return best;
    }

    /** Back in his cell (the fight's over). */
    void goHome() {
        Freischutz f = boss();
        if (f != null && !c.cell().contains(f.position())) f.teleportTo(c.home.getX() + 0.5, c.home.getY(), c.home.getZ() + 0.5);
    }

    static float staggerMax() {
        return Config.FIGHT_STAGGER.get().floatValue();
    }

    // ------------------------------------------------------------------ start, tick, end

    void scanDoors() {
        doors.clear();
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(c.cell().inflate(2).minX, c.cell().minY, c.cell().inflate(2).minZ),
                BlockPos.containing(c.cell().inflate(2).maxX, c.cell().minY + 1, c.cell().inflate(2).maxZ))) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) doors.add(p.immutable());
        }
    }

    void start() {
        scanDoors();
        updateFighters();
        banner("Der Freischütz", "The Seven Bullets", 0x3A6CD8);
        say("\"Seven bullets. Six are yours to aim. Shall we see whose the seventh is?\"");
        level.playSound(null, c.home, ModSounds.MAGIC_CIRCLE.get(), SoundSource.HOSTILE, 2.5f, 0.6f);
        // his name card first; the first bullet after it
        phase = INTRO;
        phaseUntil = now() + 80;
        doors(false);
        lights(true);
    }

    /** The ruin's lamps go blue for the fight (and back after). */
    void lights(boolean blue) {
        BlockState lamp = com.slop.projectminecraft.ruins.LCorpBlocks.LAMP.get().defaultBlockState();
        BlockState emergency = com.slop.projectminecraft.ruins.LCorpBlocks.EMERGENCY_LAMP.get().defaultBlockState();
        var bl = com.slop.projectminecraft.ruins.LCorpBlocks.LAMP_BLUE.get();
        AABB r = ruin();
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(r.minX, r.minY, r.minZ), BlockPos.containing(r.maxX - 1, r.minY + 12, r.maxZ - 1))) { // the ruin's box is the floor; the lamps hang up to 9 above it
            BlockState s = level.getBlockState(p);
            BlockState to = null;
            if (blue && s.is(lamp.getBlock())) to = bl.defaultBlockState();
            else if (blue && s.is(emergency.getBlock())) to = bl.defaultBlockState().setValue(com.slop.projectminecraft.ruins.LCorpBlocks.BlueLamp.EMERGENCY, true);
            else if (!blue && s.is(bl)) to = s.getValue(com.slop.projectminecraft.ruins.LCorpBlocks.BlueLamp.EMERGENCY) ? emergency : lamp;
            if (to != null) level.setBlock(p, to, 2);
        }
    }

    /** False when it's over. */
    boolean tick() {
        long t = now();
        updateFighters();
        if (segments <= 0) return false;
        if (fighters.isEmpty()) {
            if (++quiet > 100) {
                end(false);
                return false;
            }
        } else quiet = 0;
        Freischutz f = boss();
        if (f == null) return true; // he stands again in a moment (the unit's tick)
        if (com.slop.projectminecraft.apocalypse.Stasis.held(f)) {
            held++;
            return true;
        }
        tickDespair();
        if (segments <= 0) return false;
        // the shots
        for (int i = shots.size() - 1; i >= 0; i--) {
            Shot s = shots.get(i);
            if (t < s.fireAt) {
                if (t % 5 == 0 && s.target == null) line(s.a, s.b);
                continue;
            }
            shots.remove(i);
            fire(s);
        }
        if (t - arrivedAt < 50 && t % 3 == 0)
            level.sendParticles(ModParticles.DARK_FLAME.get(), f.getX(), f.getY() + 0.2 + (t - arrivedAt) % 15 * 0.25, f.getZ(), 4, 0.25, 0.1, 0.25, 0.01);
        // the Dark Flame, down to three segments
        if (segments <= 3 && t % 20 == 0) {
            for (UUID id : fighters) {
                ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
                if (p == null) continue;
                p.addEffect(new MobEffectInstance(Fragile.EFFECT, 40, 0, false, true, true));
                level.sendParticles(ModParticles.DARK_FLAME.get(), p.getX(), p.getY() + 0.1, p.getZ(), 8, 1.6, 0.05, 1.6, 0.01);
            }
            f.addEffect(new MobEffectInstance(Fragile.EFFECT, 40, 0, false, true, true));
        }
        if (t < phaseUntil || (phase == ATTACK && !shots.isEmpty())) return true;
        switch (phase) {
            case ATTACK -> {
                // he lowers the rifle: the door opens, go in
                phase = WINDOW;
                phaseUntil = t + Config.FIGHT_WINDOW.get() * 20L;
                f.setBodyPose(Freischutz.POSE_IDLE);
                doors(true);
            }
            case WINDOW -> {
                bullet = (bullet + 1) % 8;
                beginAttack();
            }
            case STAGGERED -> {
                f.setBodyPose(Freischutz.POSE_IDLE);
                bullet = (bullet + 1) % 8;
                blink();
                beginAttack();
            }
            case INTRO -> beginAttack();
        }
        return true;
    }

    void updateFighters() {
        AABB r = ruin().inflate(2, 1, 2).expandTowards(0, 11, 0);
        Set<UUID> now = new HashSet<>();
        for (ServerPlayer p : level.players())
            if (p.isAlive() && !p.isSpectator() && r.contains(p.position())) now.add(p.getUUID());
        for (ServerPlayer p : new ArrayList<>(bar.getPlayers()))
            if (!now.contains(p.getUUID())) {
                bar.removePlayer(p);
                staggerBar.removePlayer(p);
            }
        for (UUID id : now) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p != null && !bar.getPlayers().contains(p)) {
                bar.addPlayer(p);
                staggerBar.addPlayer(p);
            }
        }
        fighters.clear();
        fighters.addAll(now);
        bar.setProgress(segments / 7f);
        bar.setName(Component.literal("Der Freischütz  ").append(Component.literal("■".repeat(segments)).withStyle(ChatFormatting.BLUE))
                .append(Component.literal("■".repeat(7 - segments)).withStyle(ChatFormatting.DARK_GRAY)));
        staggerBar.setProgress(Math.min(1, stagger / staggerMax()));
    }

    /** Hits on him: no health lost, the stagger bar fills; full, a segment goes and he staggers. */
    void hurt(float amount) {
        // only while he's lowered the rifle (the door open); no chipping at him through the walls
        if (phase != WINDOW) return;
        stagger += amount;
        if (stagger < staggerMax()) return;
        stagger = 0;
        loseSegment("He staggers.");
    }

    void loseSegment(String why) {
        segments--;
        shots.clear();
        level.playSound(null, c.home, SoundEvents.IRON_GOLEM_DAMAGE, SoundSource.HOSTILE, 2.0f, 0.5f);
        if (segments <= 0) {
            end(true);
            c.fight = null;
            return;
        }
        Freischutz f = boss();
        if (f != null) f.setBodyPose(Freischutz.POSE_STAGGER);
        phase = STAGGERED;
        phaseUntil = now() + 60;
        doors(true);
        tell(why + " " + segments + " left.", ChatFormatting.AQUA);
        if (segments == 3) {
            banner("Dark Flame", "Everyone burns, and he does too", 0x1E3A9A);
            say("\"Then let it all burn, mine with yours.\"");
        }
    }

    void end(boolean beaten) {
        shots.clear();
        doors(true);
        lights(false);
        LOCKED.removeAll(doors);
        bar.removeAllPlayers();
        staggerBar.removeAllPlayers();
        Freischutz f = boss();
        if (f != null) f.setBodyPose(Freischutz.POSE_IDLE);
        goHome();
        if (beaten) {
            Enkephalin e = Enkephalin.get(level);
            e.add(level.getServer(), Config.FIGHT_PE.get());
            e.addWorks(c.abno, 3);
            e.markBeaten(c.abno);
            e.sync(level.getServer());
            Vec3 drop = Vec3.atCenterOf(c.home).add(0, 0.5, 0);
            give(drop, new ItemStack(AbnoItems.MAGIC_BULLET_SHELL.get(), 3 + level.random.nextInt(3) + com.slop.projectminecraft.ruins.Facility.level(level.getServer(), "material_recovery")));
            give(drop, new ItemStack(AbnoItems.DARK_FLAME_EMBER.get(), 1 + level.random.nextInt(2)));
            say("\"...The seventh was mine after all.\"");
            c.toEgg(level, Config.REFORM_DAYS.get() * 24000L);
            banner("Suppressed", "Der Freischütz  +" + Config.FIGHT_PE.get() + " PE", 0x6E9CFF);
            level.playSound(null, c.home, SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 2.0f, 0.6f);
        } else {
            c.qliphoth = 3;
            tell("The suppression failed. Der Freischütz is contained again.", ChatFormatting.RED);
        }
        c.setChanged();
    }

    /** Saved with the console, so a fight goes on after the chunk unloads (or the world closes). Shots in the air are lost. */
    net.minecraft.nbt.CompoundTag save() {
        var t = new net.minecraft.nbt.CompoundTag();
        t.putInt("Segments", segments);
        t.putInt("Bullet", bullet);
        t.putInt("Phase", phase);
        t.putFloat("Stagger", stagger);
        t.putLong("PhaseUntil", phaseUntil + held);
        t.putLong("Despair", pendingDespair < 0 ? -1 : pendingDespair + held);
        t.putLong("AttackStart", attackStart + held);
        t.putBoolean("Roamed", roamed);
        if (bossId != null) t.putUUID("Boss", bossId);
        return t;
    }

    static FreischutzFight resume(WorkConsoleBlockEntity c, ServerLevel level, net.minecraft.nbt.CompoundTag t) {
        FreischutzFight f = new FreischutzFight(c, level);
        f.segments = Math.max(1, t.getInt("Segments"));
        f.bullet = t.getInt("Bullet") % 8;
        f.phase = t.getInt("Phase");
        f.stagger = t.getFloat("Stagger");
        // the clock picks up where it was (an unloaded chunk's time didn't pass for him)
        long now = level.getGameTime(), left = Math.max(20, Math.min(400, t.getLong("PhaseUntil") - t.getLong("SavedAt")));
        f.phaseUntil = now + left;
        long despair = t.getLong("Despair");
        f.pendingDespair = despair < 0 ? -1 : now + Math.max(1, despair - t.getLong("SavedAt"));
        f.attackStart = now - Math.max(0, t.getLong("SavedAt") - t.getLong("AttackStart"));
        f.roamed = t.getBoolean("Roamed");
        if (t.hasUUID("Boss")) f.bossId = t.getUUID("Boss");
        f.scanDoors();
        f.doors(f.roamed || f.phase == WINDOW || f.phase == STAGGERED);
        f.updateFighters();
        Freischutz boss = f.boss();
        if (boss != null) boss.setBodyPose(f.phase == ATTACK ? Freischutz.POSE_AIM : f.phase == STAGGERED ? Freischutz.POSE_STAGGER : Freischutz.POSE_IDLE);
        return f;
    }

    /** The console unloaded mid-fight: drop the boss bars and the door locks, touching no blocks. */
    void abort() {
        shots.clear();
        LOCKED.removeAll(doors);
        bar.removeAllPlayers();
        staggerBar.removeAllPlayers();
    }

    void give(Vec3 at, ItemStack s) {
        ItemEntity it = new ItemEntity(level, at.x, at.y, at.z, s);
        it.setDefaultPickUpDelay();
        level.addFreshEntity(it);
    }

    void doors(boolean open) {
        for (BlockPos p : doors) {
            if (!level.isLoaded(p)) continue;
            if (!open)
                for (BlockPos q : BlockPos.betweenClosed(p.offset(-2, -1, -2), p.offset(2, 3, 2))) {
                    BlockState l = level.getBlockState(q);
                    if (l.getBlock() instanceof net.minecraft.world.level.block.LeverBlock lv && l.getValue(net.minecraft.world.level.block.LeverBlock.POWERED))
                        lv.pull(l, level, q.immutable(), null);
                }
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof DoorBlock d) d.setOpen(null, level, s, p, open);
            if (open) LOCKED.remove(p);
            else LOCKED.add(p);
        }
    }

    /** A lever beside a door he holds shut. */
    static boolean nearLocked(BlockPos lever) {
        for (BlockPos d : LOCKED) if (Math.abs(d.getX() - lever.getX()) <= 2 && Math.abs(d.getZ() - lever.getZ()) <= 2 && Math.abs(d.getY() - lever.getY()) <= 3) return true;
        return false;
    }

    // ------------------------------------------------------------------ his bullets

    void beginAttack() {
        phase = ATTACK;
        long t = now();
        attackStart = t;
        phaseUntil = t + 20;
        // the cell door holds only while he's still in there
        doors(roamed);
        Freischutz f = boss();
        if (f != null) f.setBodyPose(Freischutz.POSE_AIM);
        banner(NAMES[bullet], "Der Freischütz takes aim", bullet == 6 ? 0xFF4060 : 0x3A6CD8);
        level.playSound(null, c.home, SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 3.0f, 0.5f + bullet * 0.06f);
        List<LivingEntity> targets = targets(false);
        float dmg = Config.FIGHT_DAMAGE.get().floatValue();
        switch (bullet) {
            case 0 -> { for (LivingEntity v : targets) through(v, 40, dmg, 1, 0); }
            case 1 -> { for (LivingEntity v : targets) homing(v, 34, dmg * 0.5f, 2, 1); }
            case 2 -> { for (LivingEntity v : targets) { through(v, 36, dmg, 3, 2); through(v, 52, dmg, 3, 2); } }
            case 3 -> { for (LivingEntity v : targets(true)) through(v, 40, dmg, 4, 3); }
            case 4 -> { for (LivingEntity v : targets) homing(v, 34, dmg * 0.6f, 5, 4); }
            case 5 -> {
                for (int volley = 0; volley < 3; volley++)
                    for (int i = 0; i < 5; i++) {
                        Vec3[] l = c.randomLine(level);
                        if (l != null) shot(l[0], l[1], 30 + volley * 22, dmg, 6, 5, null, true);
                    }
            }
            case 6 -> {
                // one of the fighters themself (finding loved ones is Fell Bullet's, not his)
                LivingEntity love = targets.isEmpty() ? null : targets.get(level.random.nextInt(targets.size()));
                if (love != null) {
                    Vec3 cen = love.getBoundingBox().getCenter();
                    Shot s = shot(cen.add(0, 7, 0), cen, 50, Config.FIGHT_SEVENTH.get().floatValue(), 7, 6, love, false);
                    PacketDistributor.sendToPlayersNear(level, null, cen.x, cen.y, cen.z, 96, new MagicShotPayload(s.a, s.b, 50, 3, 5, 0.9f));
                    say("\"The seventh is mine to place.\"");
                }
            }
            case 7 -> {
                // Despair: he puts the barrel to himself
                if (f != null) {
                    Vec3 h = f.getEyePosition();
                    PacketDistributor.sendToPlayersNear(level, null, h.x, h.y, h.z, 96, new MagicShotPayload(h.add(0, 3, 0), h, 30, 2, 2, 0.5f));
                }
                say("\"...\"");
                phaseUntil = t + 34;
                pendingDespair = t + 32;
            }
        }
    }

    long pendingDespair = -1;

    /** Players in the ruin, or with {@code everything}, every living thing in it (pets too). */
    List<LivingEntity> targets(boolean everything) {
        List<LivingEntity> out = new ArrayList<>();
        if (everything) {
            out.addAll(level.getEntitiesOfClass(LivingEntity.class, ruin().inflate(1, 1, 1).expandTowards(0, 11, 0), e -> e.isAlive() && !(e instanceof Freischutz) && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand)));
        } else {
            for (UUID id : fighters) {
                ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
                if (p != null) out.add(p);
            }
        }
        return out;
    }

    /** A line through where {@code v} stands now, from a portal on the ruin's edge to the other edge, any direction. */
    void through(LivingEntity v, int warm, float dmg, int burn, int kind) {
        Vec3 at = v.getBoundingBox().getCenter();
        double a = level.random.nextDouble() * Math.PI * 2;
        Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
        AABB r = ruin().inflate(3);
        Vec3 from = edge(at, dir.reverse(), r), to = edge(at, dir, r);
        shot(from, to, warm, dmg, burn, kind, null, false);
    }

    /** Where a line from {@code at} along {@code dir} leaves the box. */
    static Vec3 edge(Vec3 at, Vec3 dir, AABB r) {
        double s = 200;
        if (dir.x > 1e-6) s = Math.min(s, (r.maxX - at.x) / dir.x);
        if (dir.x < -1e-6) s = Math.min(s, (r.minX - at.x) / dir.x);
        if (dir.z > 1e-6) s = Math.min(s, (r.maxZ - at.z) / dir.z);
        if (dir.z < -1e-6) s = Math.min(s, (r.minZ - at.z) / dir.z);
        return at.add(dir.scale(Math.max(0, s)));
    }

    /** A circle locks onto {@code v} and the bullet comes down on them wherever they are. */
    void homing(LivingEntity v, int warm, float dmg, int burn, int kind) {
        Vec3 cen = v.getBoundingBox().getCenter();
        shot(cen.add(0, 7, 0), cen, warm, dmg, burn, kind, v, false);
        PacketDistributor.sendToPlayersNear(level, null, cen.x, cen.y, cen.z, 96, new MagicShotPayload(cen.add(0, 7, 0), cen, warm, 2, 2, 0.45f));
    }

    Shot shot(Vec3 a, Vec3 b, int warm, float dmg, int burn, int kind, LivingEntity target, boolean silentFx) {
        Shot s = new Shot();
        s.a = a;
        s.b = b;
        s.fireAt = now() + warm;
        s.damage = dmg;
        s.burn = burn;
        s.kind = kind;
        s.target = target;
        s.everything = kind == 3;
        shots.add(s);
        if (target == null) {
            Vec3 mid = a.add(b).scale(0.5);
            for (ServerPlayer sp : level.players())
                if (ruin().inflate(48).contains(sp.position())) PacketDistributor.sendToPlayer(sp, new MagicShotPayload(a, b, warm, 5, silentFx ? 1 : 3, 0.4f));
        }
        return s;
    }

    void line(Vec3 a, Vec3 b) {
        Vec3 d = b.subtract(a);
        double len = d.length();
        Vec3 u = d.normalize();
        for (double s = 0; s < len; s += 1.2)
            level.sendParticles(new DustParticleOptions(new Vector3f(0.3f, 0.5f, 1.0f), 0.9f), a.x + u.x * s, a.y + u.y * s, a.z + u.z * s, 1, 0, 0, 0, 0);
    }

    void fire(Shot s) {
        if (s.target != null) {
            // it lands whatever they do
            if (!s.target.isAlive()) return;
            Vec3 cen = s.target.getBoundingBox().getCenter();
            PacketDistributor.sendToPlayersNear(level, null, cen.x, cen.y, cen.z, 96, new MagicShotPayload(cen.add(0, 6, 0), cen, 1, 2, 0, 0.4f));
            hit(s.target, s);
            level.playSound(null, cen.x, cen.y, cen.z, ModSounds.MAGIC_BULLET.get(), SoundSource.HOSTILE, 2.0f, 1.0f);
            return;
        }
        level.playSound(null, s.a.x, s.a.y, s.a.z, ModSounds.MAGIC_BULLET.get(), SoundSource.HOSTILE, 2.5f, 1.2f);
        Vec3 u = s.b.subtract(s.a).normalize();
        for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, new AABB(s.a, s.b).inflate(1.0), v -> !(v instanceof Freischutz) && v.isAlive()
                && !(v instanceof net.minecraft.world.entity.decoration.ArmorStand))) {
            Vec3 cen = v.getBoundingBox().getCenter();
            Vec3 near = s.a.add(u.scale(cen.subtract(s.a).dot(u)));
            if (cen.distanceTo(near) < 0.9 + v.getBbWidth() / 2) hit(v, s);
        }
    }

    void hit(LivingEntity v, Shot s) {
        if (!v.hurt(level.damageSources().magic(), s.damage)) return;
        int secs = s.kind == 6 ? Config.FIGHT_SEVENTH_BURN.get() : Config.FIGHT_BURN.get();
        if (secs > 0) DarkFlame.set(v, s.burn, secs * 20, boss());
        switch (s.kind) {
            case 1 -> v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
            case 2 -> v.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
            case 3 -> v.addEffect(new MobEffectInstance(Fragile.EFFECT, 200, 0));
            case 4 -> {
                // the disarm: three seconds you can't hurt anything
                v.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 9));
                v.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 60, 2));
            }
            default -> {}
        }
    }

    /** Called every tick before the rest: Despair lands on him. */
    void tickDespair() {
        if (pendingDespair < 0 || now() < pendingDespair) return;
        pendingDespair = -1;
        Freischutz f = boss();
        if (f != null) {
            Vec3 h = f.getEyePosition();
            level.playSound(null, h.x, h.y, h.z, ModSounds.MAGIC_BULLET.get(), SoundSource.HOSTILE, 2.5f, 0.6f);
            level.sendParticles(ModParticles.DARK_FLAME.get(), h.x, h.y, h.z, 30, 0.3, 0.3, 0.3, 0.05);
        }
        loseSegment("He fires the eighth at himself.");
    }

    // ------------------------------------------------------------------ telling

    void banner(String title, String sub, int color) {
        for (UUID id : fighters) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p != null) PacketDistributor.sendToPlayer(p, new AbnoBannerPayload(title, sub, color));
        }
    }

    void say(String line) {
        for (UUID id : fighters) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p != null) p.sendSystemMessage(Component.literal("Der Freischütz: ").withStyle(ChatFormatting.BLUE)
                    .append(Component.literal(line).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)));
        }
    }

    void tell(String s, ChatFormatting color) {
        for (UUID id : fighters) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p != null) p.displayClientMessage(Component.literal(s).withStyle(color), true);
        }
    }

    // ------------------------------------------------------------------ events

    /** He can't be hurt: contained, nothing touches him; fighting, hits fill his stagger bar instead. */
    @SubscribeEvent
    public static void onHurt(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof Freischutz f) || !(f.level() instanceof ServerLevel sl)) return;
        if (e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        e.setCanceled(true);
        if (f.invulnerableTime > 10) return;
        if (f.console == null || !sl.isLoaded(f.console) || !(sl.getBlockEntity(f.console) instanceof WorkConsoleBlockEntity c) || c.fight == null) return;
        if (c.fight.phase != WINDOW) return;
        float amount = e.getAmount() * (f.hasEffect(Fragile.EFFECT) ? 1.25f : 1);
        c.fight.hurt(amount);
        f.invulnerableTime = 20;
        sl.broadcastEntityEvent(f, (byte) 2);
        sl.playSound(null, f.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.HOSTILE, 1.0f, 0.8f);
    }

    /** The cell door won't open while he fires. */
    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickBlock e) {
        BlockPos p = e.getPos();
        BlockState s = e.getLevel().getBlockState(p);
        if (s.getBlock() instanceof net.minecraft.world.level.block.LeverBlock && !LOCKED.isEmpty() && nearLocked(p)) {
            e.setCanceled(true);
            e.getEntity().displayClientMessage(Component.literal("The door won't open while he takes aim.").withStyle(ChatFormatting.RED), true);
            return;
        }
        if (!(s.getBlock() instanceof DoorBlock)) return;
        BlockPos lower = s.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? p.below() : p;
        if (LOCKED.contains(lower)) {
            e.setCanceled(true);
            e.getEntity().displayClientMessage(Component.literal("The door won't open while he takes aim.").withStyle(ChatFormatting.RED), true);
        }
    }
}
