package com.slop.projectminecraft.ring;

import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The Students' critiques. A signed canvas waits here for its painter to be near it; one to three minutes on, a Corridor door opens
 * beside it and two Fauvist Students come out, study it, and give its grade aloud ({@link FauvistStudent} plays the scene; the
 * verdict and what follows are here):
 * <ul>
 * <li>F (or a copy): a fail. The third fail in a row and they execute you;</li>
 * <li>D: nothing but their contempt;</li>
 * <li>C- to B: praise, and a little vivid blood on your brush; the fails are forgiven;</li>
 * <li>B+: a Corridor Pass as well;</li>
 * <li>A- or better: the first time, they make you a Student and give you The Ring; after that it counts as a piece for your rank.</li>
 * </ul>
 * A cracked ring's grades come a letter down.
 */
public final class Critique {
    private Critique() {}

    /** Ticks from signing to the Students' visit (1 to 3 minutes); the painter must be within RANGE of the canvas by then. */
    public static final int MIN_WAIT = 1200, MAX_WAIT = 3600, RANGE = 48;
    static final int[] RARE = {0xD0102A, 0x0E8C9C, 0xC23CF0, 0x30F0A0};

    record Pending(String dim, long pos, UUID painter, long due) {
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("dim", dim);
            t.putLong("pos", pos);
            t.putUUID("painter", painter);
            t.putLong("due", due);
            return t;
        }
    }

    public static final class Queue extends SavedData {
        final List<Pending> pending = new ArrayList<>();

        public static Queue get(net.minecraft.server.MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Queue::new, Queue::load, null), "projectminecraft_ring_critiques");
        }

        static Queue load(CompoundTag t, HolderLookup.Provider p) {
            Queue q = new Queue();
            ListTag l = t.getList("pending", Tag.TAG_COMPOUND);
            for (int i = 0; i < l.size(); i++) {
                CompoundTag c = l.getCompound(i);
                q.pending.add(new Pending(c.getString("dim"), c.getLong("pos"), c.getUUID("painter"), c.getLong("due")));
            }
            return q;
        }

        @Override
        public CompoundTag save(CompoundTag t, HolderLookup.Provider p) {
            ListTag l = new ListTag();
            for (Pending q : pending) l.add(q.save());
            t.put("pending", l);
            return t;
        }
    }

    /** A canvas waiting to be judged, its painter the one to be told. */
    public static void queue(ServerPlayer painter, ServerLevel level, BlockPos pos) {
        Queue q = Queue.get(level.getServer());
        String dim = level.dimension().location().toString();
        q.pending.removeIf(p -> p.dim.equals(dim) && p.pos == pos.asLong());
        q.pending.add(new Pending(dim, pos.asLong(), painter.getUUID(), level.getGameTime() + MIN_WAIT + level.random.nextInt(MAX_WAIT - MIN_WAIT)));
        q.setDirty();
    }

    /** Brings every visit due for this painter forward to now (testing). */
    public static int hurry(ServerPlayer p) {
        Queue q = Queue.get(p.server);
        int n = 0;
        for (int i = 0; i < q.pending.size(); i++) {
            Pending e = q.pending.get(i);
            if (e.painter.equals(p.getUUID())) {
                q.pending.set(i, new Pending(e.dim, e.pos, e.painter, 0));
                n++;
            }
        }
        q.setDirty();
        return n;
    }

    static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 0) return;
        Queue q = Queue.get(level.getServer());
        if (q.pending.isEmpty()) return;
        String dim = level.dimension().location().toString();
        for (Pending p : new ArrayList<>(q.pending)) {
            if (!p.dim.equals(dim) || level.getGameTime() < p.due) continue;
            BlockPos pos = BlockPos.of(p.pos);
            if (!level.isLoaded(pos)) continue;
            if (!(level.getBlockEntity(pos) instanceof CanvasBlockEntity be) || !be.awaiting()) {
                q.pending.remove(p);
                q.setDirty();
                continue;
            }
            ServerPlayer painter = level.getServer().getPlayerList().getPlayer(p.painter);
            if (painter == null || painter.level() != level || painter.distanceToSqr(pos.getCenter()) > RANGE * RANGE || painter.isSpectator()) continue;
            if (arrive(level, pos, painter)) {
                q.pending.remove(p);
                q.setDirty();
            }
        }
    }

    /** Where to stand to look at the canvas: out in front of it, on the ground. */
    @Nullable
    static Vec3 viewpoint(ServerLevel level, BlockPos canvas, Direction face, double out, double side) {
        Direction across = face.getClockWise();
        Vec3 c = Vec3.atBottomCenterOf(canvas).add(face.getStepX() * out + across.getStepX() * side, 0, face.getStepZ() * out + across.getStepZ() * side);
        BlockPos b = BlockPos.containing(c);
        for (int dy = 1; dy >= -4; dy--) {
            BlockPos at = b.offset(0, dy, 0);
            if (level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP) && level.getBlockState(at).getCollisionShape(level, at).isEmpty()
                    && level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty())
                return new Vec3(c.x, at.getY(), c.z);
        }
        return null;
    }

    /** The door opens beside the canvas and two Students step out to look at it. */
    public static boolean arrive(ServerLevel level, BlockPos canvas, ServerPlayer painter) {
        Direction face = level.getBlockState(canvas).getValue(HorizontalDirectionalBlock.FACING);
        Vec3 door = viewpoint(level, canvas, face, 3.0, 3.0);
        if (door == null) door = viewpoint(level, canvas, face, 3.0, -3.0);
        Vec3 spotA = viewpoint(level, canvas, face, 2.2, -0.8), spotB = viewpoint(level, canvas, face, 2.2, 0.9);
        if (door == null || spotA == null || spotB == null) {
            // nowhere for them to stand: they come to the painter instead
            Vec3 at = painter.position();
            door = at.add(2, 0, 2);
            spotA = at.add(1, 0, -1);
            spotB = at.add(-1, 0, -1);
        }
        CorridorDoor d = Ring.CORRIDOR_DOOR.get().create(level);
        if (d == null) return false;
        float yaw = face.toYRot();
        d.moveTo(door.x, door.y, door.z, yaw, 0);
        d.setOpen(true);
        d.temporary = true;
        level.addFreshEntity(d);
        level.playSound(null, d.blockPosition(), ModSounds.RING_DOOR_OPEN.get(), SoundSource.NEUTRAL, 1f, 1f);
        RandomSource r = level.random;
        int bear = r.nextInt(2), bird = 2 + r.nextInt(2);
        FauvistStudent lead = null;
        for (int i = 0; i < 2; i++) {
            FauvistStudent s = Ring.STUDENT.get().create(level);
            if (s == null) return false;
            s.moveTo(door.x, door.y, door.z, yaw + 180, 0);
            s.finalizeSpawn(level, level.getCurrentDifficultyAt(s.blockPosition()), MobSpawnType.EVENT, null);
            s.setVariant(i == 0 ? bear : bird);
            s.critique(canvas, painter.getUUID(), d.getUUID(), i == 0 ? spotA : spotB, i == 0, i * 12);
            level.addFreshEntity(s);
            if (i == 0) lead = s;
            else {
                lead.partner = s.getUUID();
                s.partner = lead.getUUID();
            }
        }
        ProjectMinecraft.LOGGER.debug("Ring: critique at {} for {}", canvas, painter.getGameProfile().getName());
        return true;
    }

    // ------------------------------------------------------------------ the verdict

    /** Says a line to everyone near: "[Fauvist Student] ..." */
    static void say(FauvistStudent s, String key, Object... args) {
        Component line = Component.translatable("projectminecraft.ring.student").withStyle(s.bird() ? ChatFormatting.GRAY : ChatFormatting.GOLD)
                .append(Component.literal(" ")).append(Component.translatable(key, args).withStyle(ChatFormatting.WHITE));
        for (ServerPlayer p : ((ServerLevel) s.level()).players())
            if (p.distanceToSqr(s) < 32 * 32) p.sendSystemMessage(line);
    }

    /** One of a few lines for the moment ("projectminecraft.ring.line.<what>.<n>"). */
    static String line(RandomSource r, String what, int count) {
        return "projectminecraft.ring.line." + what + "." + r.nextInt(count);
    }

    /** The grade given (a letter down for a cracked ring; a copy is an F). */
    static int grade(ServerPlayer painter, Grading.Result r) {
        if (r.plagiarised()) return 0;
        int g = r.grade();
        if (Membership.cracked(painter)) g = Math.max(0, g - 1);
        return g;
    }

    /**
     * The verdict, from the lead Student (the other already had their say over the canvas): the grade on the painter's screen,
     * what it earns them. Returns true if it's their third fail (the Students attack).
     */
    static boolean verdict(FauvistStudent lead, @Nullable FauvistStudent partner, CanvasBlockEntity be, ServerPlayer painter) {
        Grading.Result r = be.data().result;
        if (r == null) return false;
        be.reveal();
        int g = grade(painter, r);
        RandomSource rand = lead.getRandom();
        String title = be.data().title;
        painter.connection.send(new ClientboundSetTitlesAnimationPacket(8, 60, 20));
        painter.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("\u201C" + title + "\u201D").withStyle(ChatFormatting.GRAY)));
        painter.connection.send(new ClientboundSetTitleTextPacket(Component.literal(Grading.GRADES[g]).withStyle(Grading.colour(g), ChatFormatting.BOLD)));
        lead.level().playSound(null, lead.blockPosition(), g >= Grading.B_PLUS ? ModSounds.RING_GRADE_GOOD.get() : g == 0 ? ModSounds.RING_GRADE_BAD.get() : ModSounds.RING_GRADE_MID.get(),
                SoundSource.NEUTRAL, 1f, 1f);
        String name = painter.getGameProfile().getName();
        if (r.plagiarised()) say(lead, line(rand, "copy", 3), name);
        else if (g == 0) say(lead, line(rand, "f", 3), name, Grading.GRADES[g]);
        else if (g == 1) say(lead, line(rand, "d", 3), name, Grading.GRADES[g]);
        else if (g < Grading.B_PLUS) say(lead, line(rand, "c", 3), name, Grading.GRADES[g]);
        else if (g < Grading.A_MINUS) say(lead, line(rand, "bplus", 3), name, Grading.GRADES[g]);
        else say(lead, line(rand, "a", 3), name, Grading.GRADES[g]);
        painter.sendSystemMessage(Component.translatable("block.projectminecraft.blood_canvas.marks", r.coverage(), r.colours(), r.structure(), r.rare(), r.total())
                .withStyle(ChatFormatting.DARK_GRAY));

        if (r.plagiarised()) com.slop.projectminecraft.finger.FingerAdvancements.grant(painter, "ring/copy");
        if (g == 0) {
            com.slop.projectminecraft.finger.FingerAdvancements.grant(painter, "ring/fail");
            int fails = Membership.fails(painter) + 1;
            if (fails >= Membership.FAILS_TO_DIE) {
                Membership.setFails(painter, 0);
                com.slop.projectminecraft.finger.FingerAdvancements.grant(painter, "ring/third");
                say(partner != null ? partner : lead, line(rand, "execute", 3), name);
                return true;
            }
            Membership.setFails(painter, fails);
            painter.sendSystemMessage(Component.translatable("projectminecraft.ring.fails", fails, Membership.FAILS_TO_DIE).withStyle(ChatFormatting.DARK_RED));
            return false;
        }
        if (g == 1) return false;
        Membership.setFails(painter, 0);
        // a little vivid blood on their brush
        ItemStack brush = ItemStack.EMPTY;
        for (ItemStack s : painter.getInventory().items) if (s.is(Ring.BLOOD_BRUSH.get())) brush = s;
        if (!painter.getOffhandItem().isEmpty() && painter.getOffhandItem().is(Ring.BLOOD_BRUSH.get())) brush = painter.getOffhandItem();
        if (!brush.isEmpty() && Blood.add(brush, RARE[rand.nextInt(RARE.length)], true, 6 + g * 2))
            painter.sendSystemMessage(Component.translatable("projectminecraft.ring.gift_blood").withStyle(ChatFormatting.LIGHT_PURPLE));
        if (g >= Grading.B_PLUS) {
            com.slop.projectminecraft.finger.FingerAdvancements.grant(painter, "ring/pass");
            give(painter, new ItemStack(Ring.CORRIDOR_PASS.get()));
        }
        if (g >= Grading.A_MINUS) {
            Corridor.Members.get(painter.server).add(painter, be.data());
            if (!Membership.member(painter)) {
                Membership.setCoils(painter, 1);
                give(painter, Ring.ring(1));
                say(partner != null ? partner : lead, line(rand, "welcome", 3), name);
                painter.sendSystemMessage(Component.translatable("projectminecraft.ring.joined").withStyle(ChatFormatting.GOLD));
            } else {
                Membership.addPiece(painter);
                say(partner != null ? partner : lead, line(rand, "piece", 3), name);
            }
        }
        return false;
    }

    static void give(ServerPlayer p, ItemStack s) {
        if (!p.getInventory().add(s)) p.drop(s, false);
    }
}
