package com.slop.projectminecraft.ring;

import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.compat.CuriosCompat;
import com.slop.projectminecraft.arsenal.Gloves;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The Corridor (dimension projectminecraft:corridor): a Corridor Pass, or The Ring on a member, used on a block face opens a white
 * door there, and walking through it takes you to your own wing of the Ring's museum (a slot each, like the Library's receptions;
 * built by {@link CorridorBuild}). The door at the corridor's end takes you back. Dying here keeps your things.
 * <p>
 * The exhibits have a worth. Wreck a quarter of a wing's and the alarm goes: Students come through a door for the vandal, and a
 * little later Rufo herself, with a swipe of the claw. A wrecked (or built-on) wing is put right before its next visit.
 * <p>
 * In her hall Rufo receives members: one more A-graded piece than your coils (for 2 or 3) and she winds a new coil on your ring.
 */
public final class Corridor {
    private Corridor() {}

    public static final ResourceKey<Level> CORRIDOR = ResourceKey.create(Registries.DIMENSION, ProjectMinecraft.id("corridor"));
    public static final int FLOOR = 64, SPACING = 1024;
    /** The alarm goes at this share of a wing's exhibits wrecked. */
    public static final double ALARM_AT = 0.25;
    static final String RETURN = "projectminecraft_corridor_return", KEPT_TAG = "projectminecraft_corridor_kept";
    static final Map<UUID, List<ItemStack>> KEPT = new HashMap<>();

    public static boolean inCorridor(Level level) {
        return level.dimension() == CORRIDOR;
    }

    public static BlockPos center(int slot) {
        return new BlockPos(slot * SPACING, FLOOR, 0);
    }

    /** Where a visitor arrives: the corridor's south end, looking up it. */
    public static Vec3 arrival(int slot) {
        BlockPos c = center(slot);
        return new Vec3(c.getX() + 0.5, FLOOR + 1, c.getZ() + 41.5);
    }

    /** Rufo's place on her dais. */
    public static Vec3 dais(int slot) {
        BlockPos c = center(slot);
        return new Vec3(c.getX() + 0.5, FLOOR + 2, c.getZ() - 33.5);
    }

    @Nullable
    public static ServerLevel level(MinecraftServer server) {
        return server.getLevel(CORRIDOR);
    }

    // =================================================================== the door

    /** A pass (spent) or a member's Ring used on a block face: a Corridor door opens there. */
    public static InteractionResult useOn(UseOnContext ctx, boolean pass) {
        if (ctx.getClickedFace() == Direction.DOWN || ctx.getPlayer() == null) return InteractionResult.PASS;
        if (ctx.getLevel().isClientSide) return InteractionResult.SUCCESS;
        ServerPlayer p = (ServerPlayer) ctx.getPlayer();
        if (inCorridor(p.level())) {
            p.displayClientMessage(Component.translatable("message.projectminecraft.corridor.inside"), true);
            return InteractionResult.FAIL;
        }
        if (!pass && !Membership.member(p)) {
            p.displayClientMessage(Component.translatable("message.projectminecraft.corridor.not_member"), true);
            return InteractionResult.FAIL;
        }
        CorridorDoor d = openDoor(p.serverLevel(), ctx.getClickedPos(), ctx.getClickedFace(), p);
        if (d == null) {
            p.displayClientMessage(Component.translatable("message.projectminecraft.corridor.no_room"), true);
            return InteractionResult.FAIL;
        }
        if (pass && !p.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }

    /** Opens a door against the face clicked (or standing on top, facing whoever opened it). Null: no room. */
    @Nullable
    public static CorridorDoor openDoor(ServerLevel level, BlockPos clicked, Direction face, ServerPlayer p) {
        boolean wall = face.getAxis().isHorizontal();
        Direction facing = wall ? face : p.getDirection().getOpposite();
        BlockPos at = clicked.relative(face);
        for (int i = 0; i < 3 && free(level, at.below()); i++) at = at.below();
        for (int y = 0; y < 3; y++) if (!free(level, at.above(y))) return null;
        // one open door each
        for (CorridorDoor old : level.getEntitiesOfClass(CorridorDoor.class, p.getBoundingBox().inflate(48), o -> o.kind == CorridorDoor.ENTRANCE && p.getUUID().equals(o.owner)))
            old.release();
        CorridorDoor d = Ring.CORRIDOR_DOOR.get().create(level);
        if (d == null) return null;
        double back = wall ? 0.32 : 0;      // (against the wall)
        d.moveTo(at.getX() + 0.5 - facing.getStepX() * back, at.getY(), at.getZ() + 0.5 - facing.getStepZ() * back, facing.toYRot(), 0);
        d.kind = CorridorDoor.ENTRANCE;
        d.owner = p.getUUID();
        d.setOpen(true);
        level.addFreshEntity(d);
        level.playSound(null, at, ModSounds.RING_DOOR_OPEN.get(), SoundSource.PLAYERS, 1f, 1f);
        level.sendParticles(ParticleTypes.END_ROD, d.getX(), d.getY() + 1.2, d.getZ(), 24, 0.4, 0.9, 0.4, 0.02);
        return d;
    }

    static boolean free(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    // =================================================================== in and out

    /** Through a door (or by command, door null) into the player's wing. */
    public static void enter(ServerPlayer p, @Nullable CorridorDoor door) {
        ServerLevel cor = level(p.server);
        if (cor == null || inCorridor(p.level())) return;
        CompoundTag back = new CompoundTag();
        back.putString("Dim", p.level().dimension().location().toString());
        Vec3 out = door != null ? door.front(1.6) : p.position();
        back.putDouble("X", out.x);
        back.putDouble("Y", door != null ? door.getY() : p.getY());
        back.putDouble("Z", out.z);
        back.putFloat("Yaw", door != null ? door.getYRot() : p.getYRot());
        persisted(p).put(RETURN, back);
        Wings w = Wings.get(cor);
        int slot = w.slotOf(p.getUUID());
        if ((!w.built.contains(slot) || w.dirty.contains(slot)) && !ALARMS.containsKey(slot)) rebuild(cor, w, slot);
        CorridorBuild.members(cor, slot, p.getUUID());
        Vec3 at = arrival(slot);
        p.teleportTo(cor, at.x, at.y, at.z, 180, 0);
        p.setPortalCooldown(60);
        com.slop.projectminecraft.finger.FingerAdvancements.grant(p, "ring/corridor");
        cor.playSound(null, at.x, at.y, at.z, ModSounds.RING_DOOR_CLOSE.get(), SoundSource.PLAYERS, 1f, 1f);
        p.displayClientMessage(Component.translatable("message.projectminecraft.corridor.arrive"), true);
    }

    /** Back out where they came in (or to world spawn). */
    public static void leave(ServerPlayer p) {
        MinecraftServer server = p.server;
        CompoundTag back = persisted(p).getCompound(RETURN);
        ServerLevel to = null;
        ResourceLocation dim = back.contains("Dim") ? ResourceLocation.tryParse(back.getString("Dim")) : null;
        if (dim != null) to = server.getLevel(ResourceKey.create(Registries.DIMENSION, dim));
        Vec3 out = to == null || inCorridor(to) ? null : safe(p, to, new Vec3(back.getDouble("X"), back.getDouble("Y"), back.getDouble("Z")));
        if (out == null) {
            to = server.overworld();
            BlockPos s = to.getSharedSpawnPos();
            p.teleportTo(to, s.getX() + 0.5, s.getY(), s.getZ() + 0.5, p.getYRot(), 0);
        } else p.teleportTo(to, out.x, out.y, out.z, back.getFloat("Yaw"), 0);
        persisted(p).remove(RETURN);
        p.setPortalCooldown(80);
        to.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.RING_DOOR_CLOSE.get(), SoundSource.PLAYERS, 1f, 1.05f);
    }

    /** Where they came in, if they still fit there, else the nearest room straight up (a few blocks); null if none. */
    @Nullable
    static Vec3 safe(ServerPlayer p, ServerLevel to, Vec3 at) {
        for (int up = 0; up <= 6; up++) {
            Vec3 q = at.add(0, up, 0);
            if (to.noCollision(p, p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(q))) return q;
        }
        return null;
    }

    static CompoundTag persisted(Player p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }

    /** Clears the wing (anything left in it goes) and builds it fresh, with its people. */
    static void rebuild(ServerLevel cor, Wings w, int slot) {
        int total = CorridorBuild.build(cor, slot);
        for (Entity e : cor.getEntitiesOfClass(Entity.class, CorridorBuild.box(slot),
                e -> e instanceof CorridorDoor || e instanceof FauvistStudent || e instanceof Rufo || e instanceof ItemEntity))
            e.discard();
        int gen = w.gen.merge(slot, 1, Integer::sum);
        w.built.add(slot);
        w.dirty.remove(slot);
        w.total.put(slot, Math.max(1, total));
        w.damage.put(slot, 0);
        w.setDirty();
        CorridorBuild.people(cor, slot, gen, !w.rufoGone.contains(slot));
        ProjectMinecraft.LOGGER.debug("Corridor: built wing {} (gen {}, exhibits worth {})", slot, gen, total);
    }

    /** Whether something of a wing's belongs to an older build of it (it goes). */
    static boolean stale(ServerLevel level, int slot, int gen) {
        return Wings.get(level).gen.getOrDefault(slot, 0) != gen;
    }

    /** Something in the wing changed (built on, someone of it died): put right before the next visit. */
    static void dirty(ServerLevel level, int slot) {
        Wings w = Wings.get(level);
        if (w.dirty.add(slot)) w.setDirty();
    }

    /** Rufo died in this wing: her hall stays empty from now on. */
    static void rufoSlain(ServerLevel level, int slot) {
        Wings w = Wings.get(level);
        w.rufoGone.add(slot);
        w.dirty.add(slot);
        w.setDirty();
    }

    // =================================================================== dying here

    public static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !inCorridor(p.level())) return;
        List<ItemStack> kept = new ArrayList<>();
        KEPT.put(p.getUUID(), kept);
        for (ItemEntity it : event.getDrops()) kept.add(it.getItem().copy());
        event.setCanceled(true);
        ListTag list = new ListTag();
        for (ItemStack s : kept) if (!s.isEmpty()) list.add(s.save(p.registryAccess()));
        persisted(p).put(KEPT_TAG, list);
    }

    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.isEndConquered()) return;
        List<ItemStack> kept = KEPT.remove(p.getUUID());
        CompoundTag pd = persisted(p);
        if (kept == null && pd.contains(KEPT_TAG)) {
            kept = new ArrayList<>();
            ListTag list = pd.getList(KEPT_TAG, Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) ItemStack.parse(p.registryAccess(), list.getCompound(i)).ifPresent(kept::add);
        }
        pd.remove(KEPT_TAG);
        if (kept == null) return;
        pd.remove(RETURN);
        for (ItemStack s : kept) if (!p.getInventory().add(s)) p.drop(s, false);
        p.displayClientMessage(Component.translatable("message.projectminecraft.corridor.lost"), true);
    }

    // =================================================================== vandalism

    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !inCorridor(level) || !(event.getPlayer() instanceof ServerPlayer p) || p.isSpectator()) return;
        int slot = CorridorBuild.wingOf(event.getPos());
        if (slot < 0) return;
        BlockState s = event.getState();
        int worth = CorridorBuild.worth(s, level, event.getPos());
        // nothing of the museum's leaves it
        event.setCanceled(true);
        level.destroyBlock(event.getPos(), false, p);
        dirty(level, slot);
        if (worth > 0) damage(level, slot, p, worth);
    }

    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level && inCorridor(level)) {
            int slot = CorridorBuild.wingOf(event.getPos());
            if (slot >= 0) dirty(level, slot);
        }
    }

    public static void onDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !inCorridor(level)) return;
        Map<Integer, Integer> worth = new HashMap<>();
        for (BlockPos pos : event.getAffectedBlocks()) {
            int slot = CorridorBuild.wingOf(pos);
            if (slot < 0) continue;
            worth.merge(slot, CorridorBuild.worth(level.getBlockState(pos), level, pos), Integer::sum);
            level.removeBlock(pos, false);
            dirty(level, slot);
        }
        event.getAffectedBlocks().clear();
        Entity by = event.getExplosion().getIndirectSourceEntity();
        worth.forEach((slot, w) -> {
            ServerPlayer p = by instanceof ServerPlayer sp ? sp : visitor(level, slot);
            if (p != null && w > 0) damage(level, slot, p, w);
        });
    }

    @Nullable
    static ServerPlayer visitor(ServerLevel level, int slot) {
        for (ServerPlayer p : level.players()) if (CorridorBuild.wingOf(p.blockPosition()) == slot) return p;
        return null;
    }

    /** An exhibit wrecked: the atelier Student warns them the first time; a quarter of the wing's worth and the alarm goes. */
    static void damage(ServerLevel level, int slot, ServerPlayer p, int worth) {
        Wings w = Wings.get(level);
        int before = w.damage.getOrDefault(slot, 0), now = before + worth, total = w.total.getOrDefault(slot, 400);
        w.damage.put(slot, now);
        w.setDirty();
        FauvistStudent a = atelier(level, slot);
        if (before == 0 && a != null) Critique.say(a, Critique.line(a.getRandom(), "atelier_warn", 3), p.getDisplayName());
        if (now >= total * ALARM_AT && !ALARMS.containsKey(slot)) alarm(level, slot, p, null);
    }

    @Nullable
    public static FauvistStudent atelier(ServerLevel level, int slot) {
        List<FauvistStudent> l = level.getEntitiesOfClass(FauvistStudent.class, CorridorBuild.box(slot), s -> s.atelier && s.isAlive());
        return l.isEmpty() ? null : l.get(0);
    }

    @Nullable
    public static Rufo hallRufo(ServerLevel level, int slot) {
        List<Rufo> l = level.getEntitiesOfClass(Rufo.class, CorridorBuild.box(slot), r -> r.hall && r.isAlive());
        return l.isEmpty() ? null : l.get(0);
    }

    /** The alarm, ticking: Students at 1.5 s, Rufo's entrance at 10 s; over a few seconds after the vandal is gone or dead. */
    static final class Alarm {
        final int slot;
        final UUID vandal;
        int t, calm;
        /** Rufo was already there (they struck her in her hall): no entrance. */
        boolean rufoHere;
        @Nullable UUID rufoDoor, rufo;

        Alarm(int slot, UUID vandal) {
            this.slot = slot;
            this.vandal = vandal;
        }
    }

    static final Map<Integer, Alarm> ALARMS = new HashMap<>();

    /** A world closed: nothing carried over to the next one (what a death kept is in the player's own data too). */
    public static void clearStatics() {
        KEPT.clear();
        ALARMS.clear();
    }

    /** (Tours, commands: whether a wing's alarm is going; its exhibits' damage and worth.) */
    public static boolean alarmed(int slot) {
        return ALARMS.containsKey(slot);
    }

    public static String worthLog(ServerLevel level, int slot) {
        Wings w = Wings.get(level);
        return "damage " + w.damage.getOrDefault(slot, 0) + " of " + w.total.getOrDefault(slot, 0) + (alarmed(slot) ? " (alarm t" + ALARMS.get(slot).t + ")" : "");
    }

    /** Sounds the alarm on {@code vandal} ({@code rufo}: she's already fighting them, struck in her hall). */
    public static void alarm(ServerLevel level, int slot, ServerPlayer vandal, @Nullable Rufo rufo) {
        Alarm a = new Alarm(slot, vandal.getUUID());
        if (rufo != null) {
            a.rufoHere = true;
            a.rufo = rufo.getUUID();
        }
        ALARMS.put(slot, a);
        com.slop.projectminecraft.finger.FingerAdvancements.grant(vandal, "ring/alarm");
        dirty(level, slot);
        level.playSound(null, vandal.blockPosition(), ModSounds.RING_ALARM.get(), SoundSource.HOSTILE, 2f, 1f);
        vandal.connection.send(new ClientboundSetTitlesAnimationPacket(5, 40, 15));
        vandal.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("projectminecraft.ring.alarm").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
        vandal.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("projectminecraft.ring.alarm.sub").withStyle(ChatFormatting.RED)));
        FauvistStudent at = atelier(level, slot);
        if (at != null) Critique.say(at, Critique.line(at.getRandom(), "atelier_alarm", 3), vandal.getDisplayName());
        if (rufo == null) {
            Rufo r = hallRufo(level, slot);
            if (r != null) {
                rufoSay(r, Critique.line(r.getRandom(), "rufo_leaves", 3), vandal.getDisplayName());
                r.leaveHall();
            }
        }
    }

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !inCorridor(level) || ALARMS.isEmpty()) return;
        for (Alarm a : new ArrayList<>(ALARMS.values())) tick(level, a);
    }

    static void tick(ServerLevel level, Alarm a) {
        ServerPlayer v = level.getServer().getPlayerList().getPlayer(a.vandal);
        boolean here = v != null && v.isAlive() && v.level() == level && CorridorBuild.wingOf(v.blockPosition()) == a.slot;
        if (!here) {
            if (++a.calm > 100) end(level, a);
            return;
        }
        a.calm = 0;
        a.t++;
        if (a.t % 70 == 69 && a.t < 200) level.playSound(null, v.blockPosition(), ModSounds.RING_ALARM.get(), SoundSource.HOSTILE, 1.2f, 0.9f);
        if (a.t == 30) {
            CorridorDoor d = sideDoor(level, v, 5.5, false);
            ProjectMinecraft.LOGGER.debug("Corridor: alarm in wing {}: Students' door {}", a.slot, d == null ? "nowhere" : d.position());
            if (d != null) {
                RandomSource r = level.random;
                for (int i = 0; i < 2; i++) {
                    FauvistStudent s = Ring.STUDENT.get().create(level);
                    if (s == null) continue;
                    s.moveTo(d.getX(), d.getY(), d.getZ(), d.getYRot(), 0);
                    s.finalizeSpawn(level, level.getCurrentDifficultyAt(s.blockPosition()), MobSpawnType.EVENT, null);
                    s.setVariant(i == 0 ? r.nextInt(2) : 2 + r.nextInt(2));
                    s.wing = a.slot;
                    s.gen = Wings.get(level).gen.getOrDefault(a.slot, 0);
                    s.hunt(v, d.getUUID());
                    level.addFreshEntity(s);
                }
            }
        }
        if (a.rufoHere) return;
        // (an alarm from before a restart may have left her here already)
        if (a.t == 200 && !level.getEntitiesOfClass(Rufo.class, CorridorBuild.box(a.slot), r -> !r.hall && r.isAlive()).isEmpty()) {
            a.rufoHere = true;
            return;
        }
        if (a.t == 200) {
            CorridorDoor d = sideDoor(level, v, 3.5, true);
            if (d != null) a.rufoDoor = d.getUUID();
            ProjectMinecraft.LOGGER.debug("Corridor: alarm in wing {}: Rufo's door {}", a.slot, d == null ? "nowhere" : d.position());
        }
        if (a.t == 210 && a.rufoDoor != null && level.getEntity(a.rufoDoor) instanceof CorridorDoor d) {
            Rufo r = Ring.RUFO.get().create(level);
            if (r != null) {
                r.moveTo(d.getX(), d.getY(), d.getZ(), d.getYRot(), 0);
                r.wing = a.slot;
                r.gen = Wings.get(level).gen.getOrDefault(a.slot, 0);
                level.addFreshEntity(r);
                r.entrance(v);
                a.rufo = r.getUUID();
            }
        }
        if (a.t == 216 && a.rufo != null && level.getEntity(a.rufo) instanceof Rufo r) {
            r.swipe(v);
            rufoSay(r, Critique.line(r.getRandom(), "rufo_entrance", 3), v.getDisplayName());
        }
        if (a.t == 260 && a.rufoDoor != null && level.getEntity(a.rufoDoor) instanceof CorridorDoor d) d.release();
    }

    /** A door a few blocks from the vandal (ahead of them for Rufo), facing them; null if there's nowhere. */
    @Nullable
    static CorridorDoor sideDoor(ServerLevel level, ServerPlayer v, double dist, boolean ahead) {
        Vec3 look = v.getLookAngle().multiply(1, 0, 1).normalize();
        float base = ahead ? (float) Math.atan2(look.z, look.x) : level.random.nextFloat() * Mth.TWO_PI;
        for (int i = 0; i < 12; i++) {
            float ang = base + (i % 2 == 0 ? 1 : -1) * (i / 2) * 0.5f;
            for (double d = dist; d >= 2; d -= 1) {
                BlockPos at = BlockPos.containing(v.getX() + Math.cos(ang) * d, Mth.floor(v.getY() + 0.3), v.getZ() + Math.sin(ang) * d);
                // (the floor here, or a step up or down)
                BlockPos found = null;
                for (int dy : new int[]{0, 1, -1}) {
                    BlockPos q = at.above(dy);
                    if (CorridorBuild.wingOf(q) >= 0 && free(level, q) && free(level, q.above()) && free(level, q.above(2)) && !free(level, q.below())) {
                        found = q;
                        break;
                    }
                }
                if (found == null) continue;
                at = found;
                CorridorDoor door = Ring.CORRIDOR_DOOR.get().create(level);
                if (door == null) return null;
                double dx = v.getX() - (at.getX() + 0.5), dz = v.getZ() - (at.getZ() + 0.5);
                float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90;
                door.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
                door.temporary = true;
                door.setOpen(true);
                level.addFreshEntity(door);
                level.playSound(null, at, ModSounds.RING_DOOR_OPEN.get(), SoundSource.HOSTILE, 1.2f, 0.95f);
                return door;
            }
        }
        return null;
    }

    /** The alarm's over (the vandal's gone or dead): its Students and Rufo go; the wing is put right before the next visit. */
    static void end(ServerLevel level, Alarm a) {
        ALARMS.remove(a.slot);
        for (FauvistStudent s : level.getEntitiesOfClass(FauvistStudent.class, CorridorBuild.box(a.slot), s -> !s.atelier)) s.discard();
        for (Rufo r : level.getEntitiesOfClass(Rufo.class, CorridorBuild.box(a.slot), r -> !r.hall)) r.discard();
        dirty(level, a.slot);
    }

    // =================================================================== Rufo receives members

    static void rufoSay(Rufo r, String key, Object... args) {
        Component line = Component.translatable("projectminecraft.ring.rufo").withStyle(ChatFormatting.DARK_AQUA)
                .append(Component.literal(" ")).append(Component.translatable(key, args).withStyle(ChatFormatting.WHITE));
        int slot = CorridorBuild.wingOf(r.blockPosition());
        for (ServerPlayer p : ((ServerLevel) r.level()).players())
            if (p.distanceToSqr(r) < 40 * 40 || (slot >= 0 && CorridorBuild.wingOf(p.blockPosition()) == slot)) p.sendSystemMessage(line);
    }

    /** A word with Rufo in her hall: guests get decorum; a member with a new piece on the wall gets a coil. */
    static void talk(Rufo r, ServerPlayer p) {
        RandomSource rand = r.getRandom();
        Component name = p.getDisplayName();
        if (!Membership.member(p)) {
            rufoSay(r, Critique.line(rand, "rufo_guest", 3), name);
            return;
        }
        if (Membership.cracked(p)) {
            rufoSay(r, Critique.line(rand, "rufo_cracked", 3), name);
            return;
        }
        int coils = Membership.coils(p);
        if (coils >= 3) {
            rufoSay(r, Critique.line(rand, "rufo_maestro", 3), name);
            return;
        }
        if (Membership.pieces(p) < coils) {
            rufoSay(r, Critique.line(rand, "rufo_member", 3), name, coils - Membership.pieces(p));
            return;
        }
        promote(r, p, coils + 1);
    }

    static void promote(Rufo r, ServerPlayer p, int coils) {
        Membership.setCoils(p, coils);
        setRingCoils(p, coils);
        rufoSay(r, Critique.line(r.getRandom(), "rufo_session", 3), p.getDisplayName());
        p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("item.projectminecraft.the_ring.rank" + coils).withStyle(ChatFormatting.GOLD)));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("projectminecraft.ring.promoted.sub").withStyle(ChatFormatting.GRAY)));
        p.sendSystemMessage(Component.translatable("projectminecraft.ring.promoted", Component.translatable("item.projectminecraft.the_ring.rank" + coils))
                .withStyle(ChatFormatting.GOLD));
        ServerLevel level = (ServerLevel) r.level();
        level.playSound(null, p.blockPosition(), ModSounds.RING_COIL.get(), SoundSource.PLAYERS, 1.5f, 1f);
        level.sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + 1, p.getZ(), 60, 0.5, 0.7, 0.5, 0.8);
        level.sendParticles(ParticleTypes.END_ROD, r.getX(), r.getY(1.1), r.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
    }

    /** Every Ring they have (worn, held, carried) shows the crack. */
    static void setRingCracked(ServerPlayer p) {
        for (ItemStack s : rings(p)) CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.putBoolean("cracked", true));
    }

    static List<ItemStack> rings(ServerPlayer p) {
        List<ItemStack> rings = new ArrayList<>();
        for (ItemStack s : p.getInventory().items) if (s.is(Ring.THE_RING.get())) rings.add(s);
        if (p.getOffhandItem().is(Ring.THE_RING.get())) rings.add(p.getOffhandItem());
        if (Gloves.CURIOS) rings.addAll(CuriosCompat.find(p, Ring.THE_RING.get()));
        return rings;
    }

    /** Every Ring they have (worn, held, carried) shows the new coils. */
    static void setRingCoils(ServerPlayer p, int coils) {
        List<ItemStack> rings = new ArrayList<>();
        for (ItemStack s : p.getInventory().items) if (s.is(Ring.THE_RING.get())) rings.add(s);
        if (p.getOffhandItem().is(Ring.THE_RING.get())) rings.add(p.getOffhandItem());
        if (Gloves.CURIOS) rings.addAll(CuriosCompat.find(p, Ring.THE_RING.get()));
        if (rings.isEmpty()) Critique.give(p, Ring.ring(coils));
        for (ItemStack s : rings) CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.putInt("coils", coils));
    }

    // =================================================================== the atelier

    static MerchantOffers atelierOffers() {
        MerchantOffers o = new MerchantOffers();
        o.add(offer(new ItemCost(Items.EMERALD, 2), null, new ItemStack(Ring.CANVAS_ITEM.get(), 3)));
        o.add(offer(new ItemCost(Items.EMERALD, 4), null, new ItemStack(Ring.EASEL.get())));
        o.add(offer(new ItemCost(Items.EMERALD, 6), null, new ItemStack(Ring.BLOOD_BRUSH.get())));
        o.add(offer(new ItemCost(Items.EMERALD, 16), null, new ItemStack(Ring.CORRIDOR_PASS.get())));
        o.add(offer(new ItemCost(Items.EMERALD, 8), new ItemCost(Ring.RING_THREAD.get(), 1), new ItemStack(Ring.JACKET.get())));
        o.add(offer(new ItemCost(Items.EMERALD, 6), new ItemCost(Ring.RING_THREAD.get(), 1), new ItemStack(Ring.TROUSERS.get())));
        o.add(offer(new ItemCost(Items.EMERALD, 4), new ItemCost(Ring.RING_THREAD.get(), 1), new ItemStack(Ring.SHOES.get())));
        o.add(offer(new ItemCost(Ring.RING_THREAD.get(), 1), null, new ItemStack(Items.EMERALD, 8)));
        return o;
    }

    static MerchantOffer offer(ItemCost a, @Nullable ItemCost b, ItemStack result) {
        return new MerchantOffer(a, Optional.ofNullable(b), result, 9999, 0, 0f);
    }

    // =================================================================== saved state

    /** Who has which wing, which are built (and their build generation), their exhibits' worth and damage, which need tidying. */
    static final class Wings extends SavedData {
        final Map<UUID, Integer> slots = new HashMap<>();
        final Set<Integer> built = new HashSet<>(), dirty = new HashSet<>(), rufoGone = new HashSet<>();
        final Map<Integer, Integer> gen = new HashMap<>(), total = new HashMap<>(), damage = new HashMap<>();
        int next = 1;

        static Wings get(ServerLevel level) {
            ServerLevel cor = level(level.getServer());
            return (cor != null ? cor : level).getDataStorage().computeIfAbsent(new SavedData.Factory<>(Wings::new, Wings::load, null), "projectminecraft_corridor");
        }

        int slotOf(UUID id) {
            Integer s = slots.get(id);
            if (s == null) {
                s = next++;
                slots.put(id, s);
                setDirty();
            }
            return s;
        }

        static Wings load(CompoundTag tag, HolderLookup.Provider lookup) {
            Wings w = new Wings();
            w.next = Math.max(1, tag.getInt("Next"));
            CompoundTag m = tag.getCompound("Slots");
            for (String k : m.getAllKeys()) w.slots.put(UUID.fromString(k), m.getInt(k));
            for (int b : tag.getIntArray("Built")) w.built.add(b);
            for (int b : tag.getIntArray("Dirty")) w.dirty.add(b);
            for (int b : tag.getIntArray("RufoGone")) w.rufoGone.add(b);
            readMap(tag.getCompound("Gen"), w.gen);
            readMap(tag.getCompound("Total"), w.total);
            readMap(tag.getCompound("Damage"), w.damage);
            return w;
        }

        static void readMap(CompoundTag t, Map<Integer, Integer> to) {
            for (String k : t.getAllKeys()) to.put(Integer.parseInt(k), t.getInt(k));
        }

        static CompoundTag writeMap(Map<Integer, Integer> m) {
            CompoundTag t = new CompoundTag();
            m.forEach((k, v) -> t.putInt(String.valueOf(k), v));
            return t;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
            tag.putInt("Next", next);
            CompoundTag m = new CompoundTag();
            slots.forEach((k, v) -> m.putInt(k.toString(), v));
            tag.put("Slots", m);
            tag.putIntArray("Built", built.stream().mapToInt(Integer::intValue).toArray());
            tag.putIntArray("Dirty", dirty.stream().mapToInt(Integer::intValue).toArray());
            tag.putIntArray("RufoGone", rufoGone.stream().mapToInt(Integer::intValue).toArray());
            tag.put("Gen", writeMap(gen));
            tag.put("Total", writeMap(total));
            tag.put("Damage", writeMap(damage));
            return tag;
        }
    }

    /** The members' wall, world-wide: every canvas graded A- or better (the newest 64), whose it is. */
    public static final class Members extends SavedData {
        record Entry(UUID painter, long hash, CompoundTag canvas, long at) {}

        final List<Entry> entries = new ArrayList<>();
        static final int CAP = 64;

        public static Members get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Members::new, Members::load, null), "projectminecraft_ring_members");
        }

        public void add(ServerPlayer painter, CanvasData d) {
            long h = Grading.hash(d.px);
            for (Entry e : entries) if (e.hash == h) return;
            entries.add(new Entry(painter.getUUID(), h, d.save(), painter.level().getGameTime()));
            while (entries.size() > CAP) entries.remove(0);
            setDirty();
        }

        /** Up to {@code n}: the viewer's own (newest first), then everyone else's (newest first). */
        List<CanvasData> wall(UUID viewer, int n) {
            List<CanvasData> out = new ArrayList<>();
            for (int pass = 0; pass < 2; pass++)
                for (int i = entries.size() - 1; i >= 0 && out.size() < n; i--) {
                    Entry e = entries.get(i);
                    if (e.painter.equals(viewer) == (pass == 0)) out.add(CanvasData.load(e.canvas));
                }
            return out;
        }

        static Members load(CompoundTag tag, HolderLookup.Provider lookup) {
            Members m = new Members();
            ListTag l = tag.getList("Entries", Tag.TAG_COMPOUND);
            for (int i = 0; i < l.size(); i++) {
                CompoundTag t = l.getCompound(i);
                m.entries.add(new Entry(t.getUUID("Painter"), t.getLong("Hash"), t.getCompound("Canvas"), t.getLong("At")));
            }
            return m;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
            ListTag l = new ListTag();
            for (Entry e : entries) {
                CompoundTag t = new CompoundTag();
                t.putUUID("Painter", e.painter);
                t.putLong("Hash", e.hash);
                t.put("Canvas", e.canvas);
                t.putLong("At", e.at);
                l.add(t);
            }
            tag.put("Entries", l);
            return tag;
        }
    }
}
