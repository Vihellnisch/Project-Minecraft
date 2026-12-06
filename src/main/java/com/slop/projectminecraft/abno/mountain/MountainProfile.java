package com.slop.projectminecraft.abno.mountain;

import com.slop.projectminecraft.abno.AbnoProfile;
import com.slop.projectminecraft.abno.WorkConsoleBlockEntity;
import com.slop.projectminecraft.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The Mountain of Smiling Bodies (T-01-75, ALEPH), by LobCorp's numbers with one change: LobCorp lets only level 4-5 employees
 * work with it at all, and here that is your experience level instead (observation can't gate it, since it only grows by
 * working). Only Instinct and Repression; Insight and Attachment always fail.
 * <ul>
 * <li>Under XP level 15 every box fails; 15+ 40%, 25+ 50%, 35+ 55% (plus the observation bonuses, +3% at 2 and 4).</li>
 * <li>A failed box is Black: a moment's Wither on top of the console's sting.</li>
 * <li>Qliphoth 2, lowered by a Bad result, by starting a work hurt, by a death at its console during a work, and by every 10
 * deaths in its ruin (anything living). At counter 1 it stirs (the restless idle) and the narration says so.</li>
 * </ul>
 * At 0 it breaches ({@link MountainBreach}). Anything that dies in its ruin leaves {@link Remains} (not what it eats).
 */
public final class MountainProfile extends AbnoProfile {
    public static final MountainProfile INSTANCE = new MountainProfile();
    /** Tours: every box of a work succeeds / fails; an XP level to work as instead of the player's. */
    public static boolean tourForce, tourFail;
    public static int tourXp = -1;
    /** How many deaths in a ruin lower its counter. */
    public static final int DEATHS = 10;

    private MountainProfile() {
        super("mountain", "MOUNTAIN OF SMILING BODIES", "Smile", "T-01-75", "ALEPH", 0xFFD8323A, "BLACK", 0xFFC9A6E8, 48, "6 - 8", 2,
                new Work(WorkConsoleBlockEntity.INSTINCT, "Instinct", 0xFFC42A3A, 0, 0, 0.4f, 1),
                new Work(WorkConsoleBlockEntity.INSIGHT, "Insight", 0xFFE8E2C4, 64, 0, 0f, 1),
                new Work(WorkConsoleBlockEntity.ATTACHMENT, "Attachment", 0xFF3C78E0, 0, 96, 0f, 1),
                new Work(WorkConsoleBlockEntity.REPRESSION, "Repression", 0xFF34B8A6, 192, 0, 0.4f, 1));
    }

    /** The rate a worker of this experience level gets (before observation): LobCorp's level 4-5 rates, by XP level. */
    public static float xpRate(int xp) {
        return xp >= 35 ? 0.55f : xp >= 25 ? 0.5f : xp >= 15 ? 0.4f : 0f;
    }

    static int xpOf(ServerPlayer p) {
        return tourXp >= 0 ? tourXp : p.experienceLevel;
    }

    /** The panel shows the 15+ rate; the work itself goes by the worker's level ({@link #workStart}). */
    @Override
    public float rate(byte action, int obs) {
        if (action != WorkConsoleBlockEntity.INSTINCT && action != WorkConsoleBlockEntity.REPRESSION) return 0;
        return Math.min(0.95f, 0.4f + (obs >= 2 ? 0.03f : 0) + (obs >= 4 ? 0.03f : 0));
    }

    /** What a work really gives a worker of this level (what {@link #workStart} turns the 40% into): the panel shows this. */
    @Override
    public float rateFor(byte action, int obs, int xpLevel) {
        float base = rate(action, obs);
        return base <= 0 || xpRate(xpLevel) <= 0 ? 0 : Math.min(0.95f, base + xpRate(xpLevel) - 0.4f);
    }

    @Override
    public Supplier<? extends EntityType<?>> portrait() {
        return ModEntities.MOUNTAIN;
    }

    @Override
    public float portraitScale() {
        return 18;
    }

    @Override
    public String[] workTooltip(byte action, int obs) {
        if (action == WorkConsoleBlockEntity.INSIGHT || action == WorkConsoleBlockEntity.ATTACHMENT)
            return new String[]{"Mountain of Smiling Bodies", "There is no mind in it to reach."};
        return new String[]{"Mountain of Smiling Bodies", "Only the experienced can work with it:", "XP level 15+: 40%, 25+: 50%, 35+: 55%. Under 15, nothing goes well.",
                "Don't come in hurt. Bad work, and deaths, lower its counter."};
    }

    /** A Bad result always lowers it. */
    @Override
    public boolean lowersQliphoth(int result, ServerPlayer worker) {
        return result == 0;
    }

    /** The counter hit 0: it opens its mouths and breaches ({@link MountainBreach}). */
    @Override
    public void meltdown(WorkConsoleBlockEntity console, ServerLevel level) {
        for (ServerPlayer sp : inRuin(level, console))
            sp.sendSystemMessage(Component.literal("Smelling blood, the Mountain of Smiling Bodies opens its mouths.").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
        MountainBreach b = new MountainBreach(console, level);
        if (b.start()) {
            console.startEvent(b);
            return;
        }
        com.slop.projectminecraft.ProjectMinecraft.LOGGER.warn("The Mountain of Smiling Bodies couldn't breach from the console at {}: no ruin known to it", console.getBlockPos());
        level.playSound(null, console.home(), com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_ROAR.get(), SoundSource.HOSTILE, 2.0f, 1.0f);
    }

    @Override
    public void resumeEvent(WorkConsoleBlockEntity console, ServerLevel level, net.minecraft.nbt.CompoundTag tag) {
        MountainBreach.tidy(console, level, tag);
    }

    /** What its collapse leaves where it fell: Melted Faces, and now and then a Sorrowful Smile. */
    public static List<net.minecraft.world.item.ItemStack> suppressDrops(ServerLevel level, Vec3 at) {
        return suppressDrops(level, at, Vec3.ZERO);
    }

    /** As above, tossed along {@code toward} (flat, unit length or zero); returns what dropped. */
    public static List<net.minecraft.world.item.ItemStack> suppressDrops(ServerLevel level, Vec3 at, Vec3 toward) {
        var r = level.random;
        List<net.minecraft.world.item.ItemStack> drops = new ArrayList<>();
        drops.add(new net.minecraft.world.item.ItemStack(MountainItems.MELTED_FACE.get(), 2 + r.nextInt(2)));
        if (r.nextFloat() < com.slop.projectminecraft.ruins.Facility.yield(level, 0.35f)) drops.add(new net.minecraft.world.item.ItemStack(MountainItems.SORROWFUL_SMILE.get()));
        for (var st : drops) {
            var it = new net.minecraft.world.entity.item.ItemEntity(level, at.x, at.y + 0.6, at.z, st);
            it.setDeltaMovement((r.nextDouble() - 0.5) * 0.15 + toward.x * 0.25, 0.3, (r.nextDouble() - 0.5) * 0.15 + toward.z * 0.25);
            it.setGlowingTag(true);   // easy to spot among the gore
            level.addFreshEntity(it);
        }
        return drops;
    }

    public static float GIFT_CHANCE = 0.05f;   // (LobCorp's 1% meant ~100 Good works; tours raise it)

    /**
     * What good work earns: its gift, the melted face over the eye (LobCorp's 1%, on Good work from observation 3), and Melted
     * Faces (Good: 3 in 10, Normal: 1 in 8).
     */
    @Override
    public void giftRoll(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer p, int result, int obsBefore) {
        List<net.minecraft.world.item.ItemStack> got = new ArrayList<>();
        if (giftLuck(p, "mountain", result == 2 && obsBefore >= 3, GIFT_CHANCE)) {
            got.add(new net.minecraft.world.item.ItemStack(MountainItems.GIFT.get()));
            p.sendSystemMessage(Component.literal("A face comes loose from the Mountain and rolls to the edge of the pit. It is smiling at you.")
                    .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
        }
        if (result == 2 && level.random.nextFloat() < com.slop.projectminecraft.ruins.Facility.yield(level, 0.3f) || result == 1 && level.random.nextFloat() < com.slop.projectminecraft.ruins.Facility.yield(level, 0.125f))
            got.add(new net.minecraft.world.item.ItemStack(MountainItems.MELTED_FACE.get()));
        for (var s : got) if (!p.getInventory().add(s)) p.drop(s, false);
    }

    // ------------------------------------------------------------------ working

    static final String[] START = {"The Mountain of Smiling Bodies searches for the smell of a body, carrying the smiles of many.",
            "It waits for the smell of blood, holding the laughter of those who cannot be seen here.",
            "%s looks down into the pit. The smiling faces are unfamiliar yet sorrowful."};
    static final String[] MID1 = {"Something in the pit shifts. Bones grind against each other.", "The faces turn, all at once, toward %s."};
    static final String[] MID2 = {"A dozen mouths murmur. None of them are breathing.", "It knows the smell of %s now."};
    static final String[] MID4 = {"They were people once. They still smile like it.", "It only wants to grow."};

    static void narrate(ServerPlayer p, String[] lines, ServerLevel level, ChatFormatting colour) {
        if (p == null) return;
        String l = lines[level.random.nextInt(lines.length)];
        p.displayClientMessage(Component.literal(l.contains("%s") ? String.format(l, p.getName().getString()) : l).withStyle(colour, ChatFormatting.ITALIC), true);
    }

    static Mountain it(WorkConsoleBlockEntity console, ServerLevel level) {
        List<Mountain> there = level.getEntitiesOfClass(Mountain.class, console.cell());
        return there.isEmpty() ? null : there.get(0);
    }

    /**
     * A work starts: it goes by the worker's experience (a bonus that turns the panel's 40% into theirs, or fails every box under
     * 15), and coming in hurt costs a Qliphoth point.
     */
    @Override
    public float workStart(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer p, byte action) {
        narrate(p, START, level, ChatFormatting.GRAY);
        if (p.getHealth() < p.getMaxHealth() - 0.01f) {
            p.sendSystemMessage(Component.literal("The Mountain of Smiling Bodies smells your blood.").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
            level.playSound(null, console.home(), com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_BREATHE.get(), SoundSource.HOSTILE, 1.6f, 1.1f);
            com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("Mountain: {} started work hurt ({}/{}), counter {} -> {}", p.getName().getString(),
                    p.getHealth(), p.getMaxHealth(), console.qliphoth(), console.qliphoth() - 1);
            console.lowerQliphoth(level);
        }
        if (tourForce) return 1f;
        if (tourFail) return -1f;
        int xp = xpOf(p);
        float want = xpRate(xp);
        com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("Mountain: {} works at XP level {}: base {}", p.getName().getString(), xp, want);
        if (want <= 0) {
            p.displayClientMessage(Component.literal("You're not experienced enough for this (XP level 15+).").withStyle(ChatFormatting.RED), false);
            return -1f;
        }
        return want - 0.4f;
    }

    @Override
    public boolean forcesSuccess(WorkConsoleBlockEntity console) {
        return tourForce;
    }

    /** A failed box is Black: it withers you for a moment, on top of the console's sting (a whole failed work leaves you near death). */
    @Override
    public void workBox(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer p, int box, boolean ok) {
        if (!ok && p != null && p.isAlive() && p.level() == level && p.distanceToSqr(console.getBlockPos().getCenter()) <= 36) {
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WITHER, 50, 0));
            Vec3 c = Vec3.atBottomCenterOf(console.home()).add(0, 1.5, 0);
            level.sendParticles(ParticleTypes.SQUID_INK, c.x, c.y, c.z, 6, 0.8, 0.5, 0.8, 0.01);
        }
        if (box == 4) narrate(p, MID1, level, ChatFormatting.GRAY);
        else if (box == 8) narrate(p, MID2, level, ChatFormatting.GRAY);
        else if (box == 12) narrate(p, MID4, level, ChatFormatting.GRAY);
    }

    @Override
    public void workEnd(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer p, byte action, int result) {
        if (result == 2) narrate(p, new String[]{"The Mountain of Smiling Bodies curls tighter. The murmuring dies down."}, level, ChatFormatting.GRAY);
        else if (result == 0) narrate(p, new String[]{"Its mouths open, one after another, and smile."}, level, ChatFormatting.DARK_RED);
    }

    /** Everyone in the ruin (its two corners and the unit, generously), or near the console if it knows no ruin. */
    static List<ServerPlayer> inRuin(ServerLevel level, WorkConsoleBlockEntity console) {
        AABB box = ruinBox(console).inflate(8, 6, 8);
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer sp : level.players()) if (box.contains(sp.position())) out.add(sp);
        return out;
    }

    /** Its ruin: the console's two corners and its own unit (which lies past them), or around the console. */
    static AABB ruinBox(WorkConsoleBlockEntity console) {
        AABB unit = console.cell();
        if (console.ruinA() == null || console.ruinB() == null) return unit.minmax(new AABB(console.getBlockPos())).inflate(40);
        return new AABB(Vec3.atLowerCornerOf(console.ruinA()), Vec3.atLowerCornerOf(console.ruinB())).inflate(1, 0, 1).expandTowards(0, 8, 0).minmax(unit).inflate(4, 2, 4);
    }

    // ------------------------------------------------------------------ deaths

    /** Its consoles that ran lately (by dimension and position): the death listener checks them. */
    static final Map<BlockPos, ServerLevel> CONSOLES = new java.util.concurrent.ConcurrentHashMap<>();
    /** Deaths counted in each one's ruin since its counter last dropped for them (lost on restart: a fresh count). */
    static final Map<BlockPos, Integer> DEATH_COUNT = new java.util.concurrent.ConcurrentHashMap<>();

    /** The server stopped (ServerReset): nothing of its world carries over. */
    public static void clearStatics() {
        CONSOLES.clear();
        DEATH_COUNT.clear();
    }

    /**
     * Something died: in its ruin it leaves remains (unless the Mountain ate it), and counts toward the 10; a worker dying at its
     * console (while working) costs a point at once.
     */
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity().level() instanceof ServerLevel level)) return;
        if (e.getEntity() instanceof Mountain || e.getEntity() instanceof net.minecraft.world.entity.decoration.ArmorStand) return;
        // what the Mountain eats, or Smile in resonance, leaves nothing
        boolean eaten = e.getSource().getEntity() instanceof Mountain mo && (mo.breach == null || mo.breach.act != Mountain.ROAR && mo.breach.act != Mountain.VOMIT)
                || e.getSource().getEntity() instanceof ServerPlayer sp
                && sp.getMainHandItem().is(MountainItems.WEAPON.get()) && SmileResonance.resonating(sp);
        boolean left = false;
        for (var en : CONSOLES.entrySet()) {
            if (en.getValue() != level) continue;
            if (!level.isLoaded(en.getKey()) || !(level.getBlockEntity(en.getKey()) instanceof WorkConsoleBlockEntity console) || !"mountain".equals(console.abno())) {
                CONSOLES.remove(en.getKey());
                continue;
            }
            if (e.getEntity() instanceof ServerPlayer p && p.getUUID().equals(console.worker())) {
                for (ServerPlayer sp : inRuin(level, console))
                    sp.sendSystemMessage(Component.literal("A worker died at the Mountain of Smiling Bodies' unit. It smells them.").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
                com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("Mountain: worker {} died at its console, counter {} -> {}", p.getName().getString(), console.qliphoth(), console.qliphoth() - 1);
                console.lowerQliphoth(level);
                continue;
            }
            if (!ruinBox(console).contains(e.getEntity().position())) continue;
            if (!eaten && !left) {
                left = true;
                leaveRemains(level, e.getEntity(), ruinBox(console));
            }
            // the monsters and bats that wander in from the caves don't count: it stirs at its own people dying
            var cat = e.getEntity().getType().getCategory();
            if (cat == net.minecraft.world.entity.MobCategory.MONSTER || cat == net.minecraft.world.entity.MobCategory.AMBIENT) continue;
            int n = DEATH_COUNT.merge(en.getKey(), 1, Integer::sum);
            com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("Mountain: a death in its ruin ({}), {}/{}", e.getEntity().getType().getDescriptionId(), n, DEATHS);
            if (n >= DEATHS) {
                DEATH_COUNT.put(en.getKey(), 0);
                for (ServerPlayer sp : inRuin(level, console))
                    sp.sendSystemMessage(Component.literal("Too many have died here. The Mountain of Smiling Bodies stirs at the smell.").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
                com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("Mountain: {} deaths in its ruin, counter {} -> {}", DEATHS, console.qliphoth(), console.qliphoth() - 1);
                console.lowerQliphoth(level);
            }
        }
    }

    /**
     * No monsters or bats spawn on their own inside its ruin (its dark corridors and pit would fill with them, and their
     * dying would wake it).
     */
    public static void onSpawn(net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent e) {
        var type = e.getSpawnType();
        if (type != net.minecraft.world.entity.MobSpawnType.NATURAL && type != net.minecraft.world.entity.MobSpawnType.CHUNK_GENERATION
                && type != net.minecraft.world.entity.MobSpawnType.REINFORCEMENT) return;
        var cat = e.getEntity().getType().getCategory();
        if (cat != net.minecraft.world.entity.MobCategory.MONSTER && cat != net.minecraft.world.entity.MobCategory.AMBIENT) return;
        ServerLevel level = e.getLevel().getLevel();
        Vec3 at = new Vec3(e.getX(), e.getY(), e.getZ());
        for (var en : CONSOLES.entrySet()) {
            if (en.getValue() != level || !level.isLoaded(en.getKey())) continue;
            if (level.getBlockEntity(en.getKey()) instanceof WorkConsoleBlockEntity console && ruinBox(console).contains(at)) {
                e.setSpawnCancelled(true);
                return;
            }
        }
    }

    /** Whether it lies in some Mountain unit's cell (its own home, in a ruin nearby). */
    static boolean inAnyCell(ServerLevel level, Mountain m) {
        for (var en : CONSOLES.entrySet())
            if (en.getValue() == level && level.isLoaded(en.getKey()) && level.getBlockEntity(en.getKey()) instanceof WorkConsoleBlockEntity c
                    && c.cell().contains(m.position())) return true;
        return false;
    }

    /** At most this many remains lie in a ruin at once (the oldest rot first anyway). */
    static final int MAX_REMAINS = 24;

    static void leaveRemains(ServerLevel level, net.minecraft.world.entity.LivingEntity dead, AABB ruin) {
        if (level.getEntitiesOfClass(Remains.class, ruin).size() >= MAX_REMAINS) return;
        Remains r = ModEntities.REMAINS.get().create(level);
        if (r == null) return;
        r.moveTo(dead.getX(), dead.getY(), dead.getZ(), level.random.nextFloat() * 360, 0);
        level.addFreshEntity(r);
    }

    // ------------------------------------------------------------------ keeping it

    /** It faces out of its pit, toward the window. */
    static Direction facing(WorkConsoleBlockEntity console) {
        var home = console.home();
        int dx = console.getBlockPos().getX() - home.getX(), dz = console.getBlockPos().getZ() - home.getZ();
        return Math.abs(dx) >= Math.abs(dz) ? (dx < 0 ? Direction.WEST : Direction.EAST) : (dz < 0 ? Direction.NORTH : Direction.SOUTH);
    }

    @Override
    public void keepInUnit(WorkConsoleBlockEntity console, ServerLevel level) {
        CONSOLES.put(console.getBlockPos().immutable(), level);
        // one left out in the ruin with no breach (the world closed mid-breach, before it could crawl home): home, or gone
        AABB cell = console.cell();
        for (Mountain stray : level.getEntitiesOfClass(Mountain.class, ruinBox(console).inflate(8), x -> x.breach == null && x.isAlive() && !cell.contains(x.position()) && !inAnyCell(level, x))) {
            boolean housed = !level.getEntitiesOfClass(Mountain.class, cell).isEmpty();
            com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("Mountain: a stray out in its ruin at {}: {}", stray.blockPosition().toShortString(), housed ? "removed" : "sent home");
            if (housed) stray.discard();
            else MountainBreach.home(stray, console);
        }
        float yaw = facing(console).toYRot();
        int anim = console.qliphoth() >= 2 ? Mountain.IDLE : Mountain.RESTLESS;
        var there = level.getEntitiesOfClass(Mountain.class, console.cell());
        // now and then it breathes; stirring, it murmurs and laughs
        if (level.random.nextFloat() < (anim == Mountain.RESTLESS ? 0.04f : 0.015f))
            level.playSound(null, console.home(), anim == Mountain.RESTLESS ? com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_MURMUR.get() : com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_BREATHE.get(), SoundSource.HOSTILE, 0.8f, 1.0f);
        if (!there.isEmpty()) {
            for (Mountain m : there) {
                if (Math.abs(net.minecraft.util.Mth.wrapDegrees(m.getYRot() - yaw)) > 1) {
                    m.setYRot(yaw);
                    m.setYBodyRot(yaw);
                    m.setYHeadRot(yaw);
                }
                if (m.balls() != 0) m.setBalls(0);
                if (m.anim() != anim && (m.anim() == Mountain.IDLE || m.anim() == Mountain.RESTLESS)) {
                    if (anim == Mountain.RESTLESS)
                        for (ServerPlayer sp : inRuin(level, console))
                            sp.displayClientMessage(Component.literal("The bodies in the pit twitch. Something in there is smiling wider.").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC), true);
                    m.setAnim(anim);
                }
            }
            return;
        }
        Mountain m = ModEntities.MOUNTAIN.get().create(level);
        if (m == null) return;
        var home = console.home();
        m.moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, yaw, 0);
        m.setYBodyRot(yaw);
        m.setYHeadRot(yaw);
        m.setBalls(0);
        m.setAnim(anim);
        level.addFreshEntity(m);
    }

    @Override
    public Class<? extends Entity> resident() {
        return Mountain.class;
    }
}
