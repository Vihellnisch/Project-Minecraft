package com.slop.projectminecraft.wildhunt;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.boss.LimbusBus;
import com.slop.projectminecraft.registry.ModEntities;
import com.mojang.authlib.properties.Property;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The Wild Hunt's storm (1.4). Once a player has met Limbus and until they've faced the hunt, thunderstorms come more often;
 * in one, the broken-down bus turns up 60 to 80 blocks away, smoking, Heathcliff beside it among the hunt's ghostly dead.
 * Come close and he calls out for a hand; then the hunt comes in three short waves of ghostly mobs, and he fights beside
 * you. If he falls, the hunt rides off with the storm (it comes again in another). If the storm ends before you reach him,
 * the scene goes with it. Clearing the waves brings the hunt's master ({@link #wavesCleared}).
 * One scene per player, held here (not saved: anything left from an old session tidies itself away).
 */
public final class WildHuntEvent {
    private WildHuntEvent() {}

    public static final String HUNTER_TAG = "projectminecraft_wild_hunter", CORPSE_TAG = "projectminecraft_wild_corpse";
    static final int GREET_RANGE = 10, WAVE_DELAY = 60, GREET_DELAY = 50;
    static final byte PLACED = 0, GREETING = 1, WAVES = 2, CLEARED = 3, FAILED = 4, OVER = 5, BOSS = 6, WON = 7;
    /** After the waves: the horn at HORN ticks, he rides in at ARRIVE. */
    static final int HORN = 50, ARRIVE = 70;

    /** The waves: which mobs, how many. */
    static final List<List<EntityType<? extends Mob>>> WAVES_OF = List.of(
            List.of(EntityType.ZOMBIE, EntityType.ZOMBIE, EntityType.ZOMBIE, EntityType.ZOMBIE),
            List.of(EntityType.SKELETON, EntityType.SKELETON, EntityType.SKELETON, EntityType.HUSK, EntityType.HUSK),
            List.of(EntityType.SPIDER, EntityType.SPIDER, EntityType.SPIDER, EntityType.ZOMBIE, EntityType.VINDICATOR));

    static final class Scene {
        final UUID player;
        final ServerLevel level;
        final Vec3 at;
        LimbusBus bus;
        HeathcliffNpc heath;
        ErlkingHeathcliff boss;
        /** Heathcliff went down at some point (Dante turned him back): no secret reward. */
        boolean heathDowned;
        /** The card has been handed over (the hunt counts as done from then). */
        boolean carded;
        /** The Mirror's vision is new to them (beating him again doesn't replay it). */
        boolean freshVision;
        Vec3 bossFrom;
        final List<Entity> corpses = new ArrayList<>();
        final List<Mob> hunters = new ArrayList<>();
        final ServerBossEvent bar = com.slop.projectminecraft.boss.BossFight.track(new ServerBossEvent(Component.translatable("entity.projectminecraft.heathcliff"), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS));
        byte phase = PLACED;
        int wave = -1, timer;

        Scene(UUID player, ServerLevel level, Vec3 at) {
            this.player = player;
            this.level = level;
            this.at = at;
        }
    }

    static final Map<UUID, Scene> SCENES = new HashMap<>();

    /** Whether this Heathcliff belongs to a live scene (an orphan from an old session doesn't). */
    /** Heathcliff went down: Dante's clock starts turning. */
    static void downed(HeathcliffNpc h) {
        for (Scene s : SCENES.values())
            if (s.heath == h) {
                s.heathDowned = true;
                for (ServerPlayer o : s.level.players())
                    if (o.distanceTo(h) < 64) o.displayClientMessage(Component.translatable("message.projectminecraft.heathcliff.dante").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC), false);
            }
    }

    static void revived(HeathcliffNpc h) {
        for (Scene s : SCENES.values()) if (s.heath == h) say(s, s.level.getServer().getPlayerList().getPlayer(s.player), "revived");
    }

    static boolean owns(HeathcliffNpc h) {
        for (Scene s : SCENES.values()) if (s.heath == h) return true;
        return false;
    }

    // ------------------------------------------------------------------ storms

    /** Met Limbus but not yet faced the hunt: the storm comes sooner (the weather's countdown runs faster). */
    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        double k = Config.STORM_CHANCE.get();
        if (k <= 1 || !level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_WEATHER_CYCLE)) return;
        boolean waiting = level.players().stream().anyMatch(p -> WildHunt.metLimbus(p) && !WildHunt.rescueDone(p));
        if (!waiting || !(level.getLevelData() instanceof ServerLevelData data)) return;
        int extra = (int) Math.floor(k - 1) + (level.random.nextDouble() < (k - 1) % 1 ? 1 : 0);
        if (extra <= 0) return;
        if (!data.isRaining() && data.getRainTime() > extra) data.setRainTime(data.getRainTime() - extra);
        if (!data.isThundering() && data.getThunderTime() > extra) data.setThunderTime(data.getThunderTime() - extra);
    }

    // ------------------------------------------------------------------ scenes

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel over = server.overworld();
        // a new scene now and then, for a waiting player out in a thunderstorm
        if (over.getGameTime() % 40 == 0 && over.isThundering()) {
            for (ServerPlayer p : over.players()) {
                if (SCENES.containsKey(p.getUUID()) || p.isSpectator() || !WildHunt.metLimbus(p) || WildHunt.rescueDone(p)) continue;
                if (over.random.nextFloat() < 0.35f) start(p);
            }
        }
        for (Iterator<Scene> it = SCENES.values().iterator(); it.hasNext(); ) {
            Scene s = it.next();
            tick(server, s);
            if (s.phase == OVER) {
                clear(s);
                it.remove();
            }
        }
    }

    /** Puts the scene down for this player (60 to 80 blocks off, on dry, level ground). False if no spot was found. */
    public static boolean start(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Vec3 spot = findSpot(level, p);
        if (spot == null) return false;
        Scene s = new Scene(p.getUUID(), level, spot);
        float yaw = level.random.nextFloat() * 360;
        // the bus, broken down and smoking, its nose down in the grass
        s.bus = ModEntities.LIMBUS_BUS.get().create(level);
        if (s.bus != null) {
            s.bus.setBroken(true);
            s.bus.moveTo(spot.x, spot.y, spot.z, yaw, 0);
            level.addFreshEntity(s.bus);
        }
        // Heathcliff by its door side, a few blocks out
        Vec3 side = Vec3.directionFromRotation(0, yaw + 90);
        Vec3 hp = ground(level, spot.add(side.scale(4.5)));
        s.heath = ModEntities.HEATHCLIFF.get().create(level);
        if (s.heath != null) {
            s.heath.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Config.HEATHCLIFF_HEALTH.get());
            s.heath.setHealth(s.heath.getMaxHealth());
            s.heath.moveTo(hp.x, hp.y, hp.z, yaw + 90, 0);
            s.heath.anchor = hp;
            level.addFreshEntity(s.heath);
        }
        // the hunt's dead lying round him: ghostly, still
        for (int i = 0; i < 5; i++) {
            double a = level.random.nextDouble() * Math.PI * 2, r = 2.5 + level.random.nextDouble() * 3.5;
            Vec3 c = ground(level, hp.add(Math.cos(a) * r, 0, Math.sin(a) * r));
            Mob m = (i % 2 == 0 ? EntityType.ZOMBIE : EntityType.HUSK).create(level);
            if (m == null) continue;
            m.moveTo(c.x, c.y, c.z, level.random.nextFloat() * 360, 0);
            m.setNoAi(true);
            m.setInvulnerable(true);
            m.setSilent(true);
            m.setPersistenceRequired();
            m.setPose(Pose.SLEEPING);
            m.addTag(CORPSE_TAG);
            level.addFreshEntity(m);
            WildHunt.makeGhost(m, -1);
            s.corpses.add(m);
        }
        stop(p);
        SCENES.put(p.getUUID(), s);
        ProjectMinecraft.LOGGER.debug("Wild Hunt scene for {} at {}", p.getName().getString(), spot);
        return true;
    }

    @Nullable
    static Vec3 findSpot(ServerLevel level, ServerPlayer p) {
        for (int tries = 0; tries < 16; tries++) {
            double a = level.random.nextDouble() * Math.PI * 2, r = 60 + level.random.nextDouble() * 20;
            int x = Mth.floor(p.getX() + Math.cos(a) * r), z = Mth.floor(p.getZ() + Math.sin(a) * r);
            if (!level.hasChunkAt(new BlockPos(x, 0, z))) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos below = new BlockPos(x, y - 1, z);
            if (!level.getFluidState(below).isEmpty() || !level.getBlockState(below).isSolidRender(level, below)) continue;
            // level enough for a bus: the ground within 4 blocks stays within 2 of here
            boolean flat = true;
            for (int dx = -4; dx <= 4 && flat; dx += 2)
                for (int dz = -4; dz <= 4 && flat; dz += 2)
                    if (Math.abs(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz) - y) > 2) flat = false;
            if (flat) return new Vec3(x + 0.5, y, z + 0.5);
        }
        return null;
    }

    public static Vec3 ground(ServerLevel level, Vec3 v) {
        int x = Mth.floor(v.x), z = Mth.floor(v.z);
        return new Vec3(v.x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), v.z);
    }

    static void tick(MinecraftServer server, Scene s) {
        ServerPlayer p = server.getPlayerList().getPlayer(s.player);
        boolean present = p != null && p.level() == s.level && p.position().distanceToSqr(s.at) < 220 * 220;
        if (s.heath == null || s.heath.isRemoved() && s.phase < FAILED) {
            s.phase = OVER;
            return;
        }
        // the column of smoke off the wreck, seen from far off
        if (s.bus != null && s.level.getGameTime() % 3 == 0)
            s.level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, s.at.x, s.at.y + 3.2, s.at.z, 1, 0.6, 0.2, 0.6, 0.01);
        switch (s.phase) {
            case PLACED -> {
                // the storm ending (or the player wandering off) before they reach him takes the scene with it
                if (!present || !s.level.getLevelData().isRaining()) {
                    s.phase = OVER;
                    return;
                }
                if (p.distanceTo(s.heath) < GREET_RANGE && s.heath.hasLineOfSight(p)) {
                    say(s, p, slim(p) ? "greet_lass" : "greet_mate");
                    s.phase = GREETING;
                    s.timer = 0;
                }
            }
            case GREETING -> {
                if (++s.timer >= GREET_DELAY) {
                    s.heath.fighting = true;
                    s.heath.setBodyPose(HeathcliffNpc.POSE_READY);
                    s.phase = WAVES;
                    s.timer = WAVE_DELAY - 10;
                }
            }
            case WAVES -> {
                updateBar(s, p);
                if (!s.heath.isAlive()) {
                    fail(s, p);
                    return;
                }
                s.hunters.removeIf(m -> !m.isAlive() || m.isRemoved());
                if (!s.hunters.isEmpty()) {
                    // keep the hunt on him (and on the player when they're close)
                    for (Mob m : s.hunters)
                        if (m.getTarget() == null || !m.getTarget().isAlive()) m.setTarget(p != null && present && m.distanceTo(p) < 6 && m.getRandom().nextBoolean() ? p : s.heath);
                    return;
                }
                if (++s.timer < WAVE_DELAY) return;
                s.timer = 0;
                s.wave++;
                if (s.wave >= WAVES_OF.size()) {
                    s.phase = CLEARED;
                    wavesCleared(s, p);
                    return;
                }
                spawnWave(s, p);
            }
            case CLEARED -> {
                updateBar(s, p);
                if (!present) {
                    s.phase = OVER;
                    return;
                }
                if (!s.heath.isAlive()) {
                    fail(s, p);
                    return;
                }
                s.timer++;
                if (s.timer == HORN) {
                    // the horn, and lightning where he'll come from
                    double a = s.level.random.nextDouble() * Math.PI * 2;
                    s.bossFrom = ground(s.level, s.heath.position().add(Math.cos(a) * 14, 0, Math.sin(a) * 14));
                    net.minecraft.world.entity.LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(s.level);
                    if (bolt != null) {
                        bolt.moveTo(s.bossFrom);
                        bolt.setVisualOnly(true);
                        s.level.addFreshEntity(bolt);
                    }
                    s.level.playSound(null, s.heath.getX(), s.heath.getY(), s.heath.getZ(), com.slop.projectminecraft.registry.ModSounds.WH_HORN.get(), SoundSource.HOSTILE, 6f, 1.0f);
                }
                if (s.timer == ARRIVE) arrive(s, p);
            }
            case BOSS -> {
                updateBar(s, p);
                boolean down = p == null || !p.isAlive();
                if (!present || down || !s.heath.isAlive()) {
                    // he rides off with the hunt; it comes again next storm
                    if (s.boss != null) {
                        if (s.boss.getVehicle() != null) s.boss.getVehicle().discard();
                        s.boss.discard();
                    }
                    if (present || down) fail(s, p);
                    else s.phase = OVER;
                    return;
                }
                // Heathcliff gets his breath back while you hold the master off (stray ghosts' arrows shouldn't end it alone)
                if (s.level.getGameTime() % 40 == 0) s.heath.heal(2);
                if (s.boss.isDeadOrDying()) won(s, p);
                else if (s.boss.isRemoved()) s.phase = OVER;   // unloaded or gone through a portal: not beaten
            }
            case WON -> won(s, p);
            case FAILED -> {
                if (++s.timer > 80) s.phase = OVER;
            }
            default -> {}
        }
    }

    static void spawnWave(Scene s, @Nullable ServerPlayer p) {
        List<EntityType<? extends Mob>> types = WAVES_OF.get(s.wave);
        Vec3 c = s.heath.position();
        for (EntityType<? extends Mob> type : types) {
            Mob m = type.create(s.level);
            if (m == null) continue;
            double a = s.level.random.nextDouble() * Math.PI * 2, r = 11 + s.level.random.nextDouble() * 5;
            Vec3 at = ground(s.level, c.add(Math.cos(a) * r, 0, Math.sin(a) * r));
            m.moveTo(at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(c.x - at.x, at.z - c.z)), 0);
            m.finalizeSpawn(s.level, s.level.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.EVENT, null);
            if (Config.HUNTER_HEALTH.get() != 1.0) {
                var hp = m.getAttribute(Attributes.MAX_HEALTH);
                hp.setBaseValue(hp.getBaseValue() * Config.HUNTER_HEALTH.get());
                m.setHealth(m.getMaxHealth());
            }
            m.setPersistenceRequired();
            m.addTag(HUNTER_TAG);
            s.level.addFreshEntity(m);
            WildHunt.makeGhost(m, -1);
            m.setTarget(s.heath);
            s.hunters.add(m);
            s.level.sendParticles(ParticleTypes.SOUL, at.x, at.y + 1, at.z, 18, 0.4, 0.8, 0.4, 0.04);
        }
        s.level.playSound(null, c.x, c.y, c.z, com.slop.projectminecraft.registry.ModSounds.WH_WISP.get(), SoundSource.HOSTILE, 0.7f, 1.0f);
        say(s, p, "wave" + s.wave);
    }

    /** The waves are beaten: the hunt's master, Erlking Heathcliff, comes. */
    static void wavesCleared(Scene s, @Nullable ServerPlayer p) {
        say(s, p, "cleared");
        ProjectMinecraft.LOGGER.debug("Wild Hunt waves cleared for {}", s.player);
    }

    /** He walks out of where the lightning struck (Dullahan comes later, at 75%: Continuing Revenge). */
    static void arrive(Scene s, @Nullable ServerPlayer p) {
        ErlkingHeathcliff b = ModEntities.ERLKING_HEATHCLIFF.get().create(s.level);
        if (b == null) {
            s.phase = OVER;
            return;
        }
        Vec3 at = s.bossFrom == null ? ground(s.level, s.heath.position().add(14, 0, 0)) : s.bossFrom;
        Vec3 to = s.heath.position().subtract(at);
        b.moveTo(at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(-to.x, to.z)), 0);
        b.applyConfig();
        s.level.addFreshEntity(b);
        b.arrive();
        b.say(s.level, "arrive");
        s.boss = b;
        s.phase = BOSS;
        s.timer = 0;
        s.level.sendParticles(ParticleTypes.SOUL, at.x, at.y + 1, at.z, 40, 1.2, 1.2, 1.2, 0.05);
    }

    /** He fell: the hunt is over. Heathcliff thanks them and gets back on the bus, and it drives off. */
    static void won(Scene s, @Nullable ServerPlayer p) {
        if (s.phase != WON) {
            s.phase = WON;
            s.timer = 0;
            s.bar.removeAllPlayers();
            if (p != null) {
                // the vision is theirs now (shown in a moment); the hunt is done once the card is in their hands
                s.freshVision = !com.slop.projectminecraft.identity.Identity.sawVision(p);
                com.slop.projectminecraft.identity.Identity.markVision(p);
                p.displayClientMessage(Component.translatable("message.projectminecraft.heathcliff.say",
                        Component.translatable("entity.projectminecraft.erlking_heathcliff").withStyle(ChatFormatting.DARK_PURPLE),
                        Component.translatable("message.projectminecraft.erlking.fall").withStyle(ChatFormatting.GRAY)), false);
            }
            s.heath.fighting = false;
            s.heath.setBodyPose(HeathcliffNpc.POSE_IDLE);
            // the hunt's Thread: one from him; and if Heathcliff never went down, a little more (a quiet reward)
            if (p != null) {
                int n = s.heathDowned ? 1 : 3;
                net.minecraft.world.item.ItemStack thread = new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.WILD_HUNT_THREAD.get(), n);
                if (!p.getInventory().add(thread)) p.drop(thread, false);
                s.level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2f, 0.7f);
            }
            ProjectMinecraft.LOGGER.debug("Wild Hunt beaten by {}", s.player);
            return;
        }
        s.timer++;
        // his coffin cracks like a mirror: a glimpse of themselves in the Wild Hunt's gear, then the glass shatters
        if (s.timer == 14 && p != null && s.freshVision) {
            com.slop.projectminecraft.network.Network.sendTo(p, com.slop.projectminecraft.network.MirrorPayload.showVision());
        }
        if (s.timer == 40) say(s, p, p != null && slim(p) ? "won_lass" : "won");
        if (s.timer == 80 && !s.heathDowned) say(s, p, "won_unscathed");
        if (s.timer >= 104 && !s.carded && p != null) {
            // Faust's card, from Heathcliff: the bus will come when they call (late if they were away)
            s.carded = true;
            WildHunt.setRescueDone(p, true);
            say(s, p, p != null && slim(p) ? "card_lass" : "card");
            net.minecraft.world.item.ItemStack card = new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.BUS_CARD.get());
            if (!p.getInventory().add(card)) p.drop(card, false);
            s.level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0f, 0.8f);
        }
        if (s.bus == null || s.bus.isRemoved()) {
            if (s.timer > 200) s.phase = OVER;
            return;
        }
        if (s.timer == 150) {
            s.heath.anchor = null;
            s.heath.getNavigation().moveTo(s.bus.getX(), s.bus.getY(), s.bus.getZ(), 1.0);
        }
        if (s.timer == 200) {
            s.level.sendParticles(ParticleTypes.CLOUD, s.heath.getX(), s.heath.getY() + 1, s.heath.getZ(), 10, 0.3, 0.6, 0.3, 0.02);
            s.heath.discard();
            s.bus.setDoor(0);
            s.bus.setBroken(false);
            s.level.playSound(null, s.bus.getX(), s.bus.getY(), s.bus.getZ(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.NEUTRAL, 1.2f, 0.8f);
        }
        if (s.timer > 220) {
            // off it goes, fading into the rain
            Vec3 f = Vec3.directionFromRotation(0, s.bus.getYRot()).scale(-0.35);
            s.bus.setPos(s.bus.getX() + f.x, s.bus.getY(), s.bus.getZ() + f.z);
            s.bus.setFade(Math.min(1f, (s.timer - 220) / 80f));
        }
        if (s.timer > 320) s.phase = OVER;
    }

    static void fail(Scene s, @Nullable ServerPlayer p) {
        s.phase = FAILED;
        s.timer = 0;
        for (Mob m : s.hunters) {
            s.level.sendParticles(ParticleTypes.SOUL, m.getX(), m.getY() + 1, m.getZ(), 10, 0.3, 0.6, 0.3, 0.05);
            m.discard();
        }
        s.hunters.clear();
        s.bar.removeAllPlayers();
        if (p != null) p.displayClientMessage(Component.translatable("message.projectminecraft.wild_hunt.failed").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC), false);
    }

    static void updateBar(Scene s, @Nullable ServerPlayer p) {
        s.bar.setProgress(Mth.clamp(s.heath.getHealth() / s.heath.getMaxHealth(), 0, 1));
        if (p != null && p.level() == s.level && p.distanceTo(s.heath) < 48) s.bar.addPlayer(p);
        else if (p != null) s.bar.removePlayer(p);
    }

    static void clear(Scene s) {
        s.bar.removeAllPlayers();
        if (s.boss != null) {
            if (s.boss.getVehicle() != null) s.boss.getVehicle().discard();
            s.boss.discard();
        }
        // the Erlking's ghosts too
        // (strays swept up only when no one else's hunt is near: theirs would go with it)
        boolean alone = SCENES.values().stream().noneMatch(o -> o != s && o.level == s.level && o.at.distanceTo(s.at) < 140);
        if (alone) for (Mob m : s.level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(s.at, s.at).inflate(64), m -> m.getTags().contains(HUNTER_TAG))) m.discard();
        for (Mob m : s.hunters) m.discard();
        for (Entity e : s.corpses) e.discard();
        if (s.bus != null) s.bus.discard();
        if (s.heath != null && s.heath.isAlive()) s.heath.discard();
    }

    /** Heathcliff speaks: his line in chat, to the player and anyone near. */
    static void say(Scene s, @Nullable ServerPlayer p, String key) {
        Component line = Component.translatable("message.projectminecraft.heathcliff.say",
                Component.translatable("entity.projectminecraft.heathcliff").withStyle(ChatFormatting.RED),
                Component.translatable("message.projectminecraft.heathcliff." + key).withStyle(ChatFormatting.WHITE));
        for (ServerPlayer o : s.level.players()) if (o.distanceTo(s.heath) < 48 || o == p) o.displayClientMessage(line, false);
        s.level.playSound(null, s.heath.getX(), s.heath.getY() + 1.6, s.heath.getZ(), com.slop.projectminecraft.registry.ModSounds.HEATHCLIFF_BARK.get(), SoundSource.NEUTRAL, 1.5f,
                0.95f + s.level.random.nextFloat() * 0.1f);
    }

    /** The player's skin is the slim (Alex-like) model: Heathcliff calls them "lass", else "mate". */
    static boolean slim(ServerPlayer p) {
        for (Property prop : p.getGameProfile().getProperties().get("textures")) {
            try {
                String json = new String(Base64.getDecoder().decode(prop.value()), StandardCharsets.UTF_8);
                if (json.contains("\"model\"") && json.contains("slim")) return true;
            } catch (IllegalArgumentException ignored) {
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ the hunt's leftovers

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (event.getEntity().getTags().contains(HUNTER_TAG) || event.getEntity().getTags().contains(CORPSE_TAG)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onXp(LivingExperienceDropEvent event) {
        if (event.getEntity().getTags().contains(HUNTER_TAG)) event.setDroppedExperience(event.getDroppedExperience() / 2);
    }

    /** Ghosts and dead left from an old session (scenes aren't saved) go when they're loaded. */
    @SubscribeEvent
    public static void onJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !event.loadedFromDisk()) return;
        Entity e = event.getEntity();
        if (e.getTags().contains(HUNTER_TAG) || e.getTags().contains(CORPSE_TAG)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        SCENES.clear();
    }

    // ------------------------------------------------------------------ for tours and commands

    /** Ends this player's scene now (everything in it goes). */
    public static void stop(ServerPlayer p) {
        Scene s = SCENES.remove(p.getUUID());
        if (s != null) clear(s);
    }

    @Nullable
    public static HeathcliffNpc heathcliffOf(ServerPlayer p) {
        Scene s = SCENES.get(p.getUUID());
        return s == null ? null : s.heath;
    }

    public static int phaseOf(ServerPlayer p) {
        Scene s = SCENES.get(p.getUUID());
        return s == null ? -1 : s.phase;
    }

    public static int waveOf(ServerPlayer p) {
        Scene s = SCENES.get(p.getUUID());
        return s == null ? -1 : s.wave;
    }

    public static List<Mob> huntersOf(ServerPlayer p) {
        Scene s = SCENES.get(p.getUUID());
        return s == null ? List.of() : List.copyOf(s.hunters);
    }

    @Nullable
    /** (Tours:) the waves done with: straight to the horn. */
    public static void skipToHunt(ServerPlayer p) {
        Scene s = SCENES.get(p.getUUID());
        if (s == null) return;
        for (Mob m : s.hunters) m.discard();
        s.hunters.clear();
        s.heath.fighting = true;
        s.heath.setBodyPose(HeathcliffNpc.POSE_READY);
        s.phase = CLEARED;
        s.timer = HORN - 20;
        s.wave = WAVES_OF.size();
    }

    @Nullable
    public static ErlkingHeathcliff bossOf(ServerPlayer p) {
        Scene s = SCENES.get(p.getUUID());
        return s == null ? null : s.boss;
    }

    public static LimbusBus busOf(ServerPlayer p) {
        Scene s = SCENES.get(p.getUUID());
        return s == null ? null : s.bus;
    }
}
