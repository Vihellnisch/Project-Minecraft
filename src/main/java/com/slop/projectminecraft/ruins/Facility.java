package com.slop.projectminecraft.ruins;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.abno.Enkephalin;
import com.slop.projectminecraft.abno.WorkConsoleBlockEntity;
import com.slop.projectminecraft.network.PcStatePayload;
import com.slop.projectminecraft.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * The facility PC's server side: the upgrades bought with the world's PE (their effects are read where they apply: the work
 * console's speed, accuracy and Qliphoth, the tank's capacity, the tap's price and the drink), the state its LC-OS screen
 * shows, Emergency Recall between PCs, and the two upgrades that act on their own (Medical Bay, Suppression Protocol).
 */
public final class Facility {
    private Facility() {}

    /** One upgrade: its id (its name and effect are lang keys under os.projectminecraft.upgrade.) and each level's PE cost. */
    public record Upgrade(String id, int[] costs) {
        public int max() {
            return costs.length;
        }
    }

    public static final List<Upgrade> UPGRADES = List.of(
            new Upgrade("work_speed", new int[]{150, 300, 600}),
            new Upgrade("work_accuracy", new int[]{200, 400, 800}),
            new Upgrade("qliphoth_stabilizer", new int[]{300, 700}),
            new Upgrade("enkephalin_tank", new int[]{250, 500, 1000}),
            new Upgrade("suppression_protocol", new int[]{400, 900}),
            new Upgrade("medical_bay", new int[]{350}),
            new Upgrade("refinery", new int[]{200, 450}),
            new Upgrade("material_recovery", new int[]{250, 500, 900}),
            new Upgrade("emergency_recall", new int[]{500}));

    /** The abnormalities LC-OS has a file on, in its order (consoles' ids; the tools' and the Siltcurrent's own keys). */
    public static final String[] ABNOS = {"onesin", "scorched", "freischutz", "dreaming", "mountain", "siltcurrent", "fluchschutze", "blubbering_toad", "old_faith", "backward_clock"};

    public static final byte BUY = 0, RECALL = 1, REFRESH = 2;
    public static final int RECALL_TICKS = 6000;
    /** What each abnormality is doing, as the PC's Facility folder shows it. */
    public static final byte NO_SIGNAL = 0, CONTAINED = 1, BREACHED = 2, REFORMING = 3, WORKING = 4;

    public static int cost(Upgrade u, int level) {
        return level >= u.max() ? -1 : (int) Math.round(u.costs()[level] * Config.UPGRADE_COST.get());
    }

    public static int level(MinecraftServer server, String id) {
        return Enkephalin.get(server).upgrade(id);
    }

    /**
     * Material Recovery: a material's drop chance (from work, and the rarer ones from a suppression), +25% for each level. Only
     * the abnormalities' materials, never their gifts.
     */
    public static float yield(net.minecraft.server.level.ServerLevel level, float chance) {
        return Math.min(1f, chance * (1 + 0.25f * level(level.getServer(), "material_recovery")));
    }

    /** The PE a bottle costs at the tap (a quarter off with the Refinery's second level). */
    public static int tapCost(MinecraftServer server) {
        int c = Config.TAP_COST.get();
        return level(server, "refinery") >= 2 ? Math.round(c * 0.75f) : c;
    }

    static boolean near(ServerPlayer p, BlockPos pos) {
        return p.level().isLoaded(pos) && p.level().getBlockState(pos).is(LCorpBlocks.FACILITY_PC.get()) && p.distanceToSqr(Vec3.atCenterOf(pos)) <= 36;
    }

    /** Switched on: the PC joins the network (for Recall) and its screen opens. */
    public static void open(ServerPlayer p, BlockPos pos) {
        Enkephalin.get(p.server).addPc(GlobalPos.of(p.level().dimension(), pos.immutable()));
        send(p, pos, true);
    }

    public static void send(ServerPlayer p, BlockPos pos, boolean open) {
        MinecraftServer server = p.server;
        Enkephalin e = Enkephalin.get(server);
        List<PcStatePayload.Abno> abnos = new ArrayList<>();
        // each one's console nearest this PC (two ruins close together each have one: the far one's unit is out of sight,
        // its abnormality not even sent to the client, so its camera showed an empty room); and the nearest console of any
        // kind, for this ruin's tool rooms
        WorkConsoleBlockEntity ruinOf = nearest(server, p.level(), pos, null);
        for (String id : ABNOS) {
            byte status = NO_SIGNAL;
            int q = 0, maxQ = 0;
            Vec3 cam = null, look = null;
            WorkConsoleBlockEntity be = nearest(server, p.level(), pos, id);
            if (be != null) {
                q = be.qliphoth();
                maxQ = be.profile().maxQliphoth;
                status = be.breached() ? BREACHED : be.state() == WorkConsoleBlockEntity.EGG ? REFORMING : be.working() ? WORKING : CONTAINED;
                if (be.getLevel() == p.level() && be.home() != null) {
                    Vec3[] c = camera(be);
                    cam = c[0];
                    look = c[1];
                }
            } else if (ruinOf != null && ruinOf.getLevel() == p.level() && (id.equals("old_faith") || id.equals("backward_clock"))) {
                Vec3[] c = toolCamera(ruinOf, id);
                if (c != null) {
                    cam = c[0];
                    look = c[1];
                }
            }
            abnos.add(new PcStatePayload.Abno(id, e.works(id), e.observation(id), e.beaten(id), status, q, maxQ, cam, look));
        }
        List<Integer> levels = new ArrayList<>(), costs = new ArrayList<>();
        for (Upgrade u : UPGRADES) {
            int l = e.upgrade(u.id());
            levels.add(l);
            costs.add(cost(u, l));
        }
        long now = server.overworld().getGameTime();
        long at = recallAt(p);
        int recall = at <= 0 ? 0 : (int) Math.max(0, (at + RECALL_TICKS - now + 19) / 20);
        PacketDistributor.sendToPlayer(p, new PcStatePayload(pos, open, e.amount(), Enkephalin.capacity(), abnos, levels, costs,
                List.copyOf(e.log()), recall, e.pcs().size(), tapCost(server)));
    }

    /**
     * A cell's camera: up in the corner of its unit on the door's side (the side nearer the console), looking down at the
     * abnormality's spot.
     */
    static Vec3[] camera(WorkConsoleBlockEntity be) {
        net.minecraft.world.phys.AABB cell = be.cell();
        Vec3 home = Vec3.atBottomCenterOf(be.home()), con = Vec3.atCenterOf(be.getBlockPos());
        // the front is the wall the console stands outside; the camera hangs in its corner on the console's side
        boolean frontX = con.x < cell.minX || con.x > cell.maxX;
        double nearX = Math.abs(con.x - cell.minX) < Math.abs(con.x - cell.maxX) ? cell.minX + 0.7 : cell.maxX - 0.7;
        double nearZ = Math.abs(con.z - cell.minZ) < Math.abs(con.z - cell.maxZ) ? cell.minZ + 0.7 : cell.maxZ - 0.7;
        double x = nearX, z = nearZ;
        if (!frontX && !(con.z < cell.minZ || con.z > cell.maxZ)) {
            x = cell.minX + 0.7;
            z = cell.minZ + 0.7;
        }
        return new Vec3[]{new Vec3(x, cell.maxY - 0.6, z), home.add(0, 1.0, 0)};
    }

    /** The loaded console of {@code id} (any, if null) nearest {@code pos}: one in this level first, else any in the world. */
    static WorkConsoleBlockEntity nearest(MinecraftServer server, Level level, BlockPos pos, String id) {
        WorkConsoleBlockEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (WorkConsoleBlockEntity be : WorkConsoleBlockEntity.LOADED) {
            if (be.isRemoved() || be.getLevel() == null || be.getLevel().getServer() != server || be.abno() == null) continue;
            if (id != null ? !id.equals(be.abno()) : be.ruinA() == null || be.ruinB() == null) continue;
            double d = be.getLevel() == level ? be.getBlockPos().distSqr(pos) : 1e18;
            if (d < bestD) {
                bestD = d;
                best = be;
            }
        }
        return best;
    }

    /** A tool room's camera (rooms 6 and 7 of the ruin {@code be} stands in): high in the far corner, looking at the orb or the clock. */
    static Vec3[] toolCamera(WorkConsoleBlockEntity be, String id) {
        if (be.ruinA() == null || be.ruinB() == null) return null;
        int[] turn = LCorpRuinsPiece.ruinTurn(be.ruinA(), be.ruinB());
        if (turn == null) return null;
        boolean faith = id.equals("old_faith");
        int c = faith ? LCorpRuinsPiece.FAITH_Z : LCorpRuinsPiece.CLOCK_Z;
        int lx = faith ? (LCorpRuinsPiece.TOOL_X0 + LCorpRuinsPiece.HALL_W) / 2 : LCorpRuinsPiece.TOOL_X0 + 2;
        Vec3 cam = local(be.ruinA(), turn, LCorpRuinsPiece.HALL_W - 1, c + 3).add(0, LCorpRuinsPiece.TOOL_H - 2.3, 0);
        Vec3 look = local(be.ruinA(), turn, lx, c).add(0, faith ? LCorpRuinsPiece.ORB_Y - 0.5 : 0.8, 0);
        return new Vec3[]{cam, look};
    }

    /** A ruin's local (x, z) at standing height, as the breaches walk it: the block's centre. */
    static Vec3 local(BlockPos corner, int[] turn, int lx, int lz) {
        return Vec3.atBottomCenterOf(new BlockPos(corner.getX() + turn[0] * (lx - 1) + turn[1] * lz, corner.getY(), corner.getZ() + turn[2] * (lx - 1) + turn[3] * lz));
    }

    /** A click on the screen: buy upgrade {@code arg}, Recall, or just a fresh view. */
    public static void action(ServerPlayer p, BlockPos pos, byte action, int arg) {
        if (!near(p, pos)) return;
        ServerLevel level = p.serverLevel();
        Enkephalin e = Enkephalin.get(p.server);
        if (action == BUY && arg >= 0 && arg < UPGRADES.size()) {
            Upgrade u = UPGRADES.get(arg);
            int l = e.upgrade(u.id()), c = cost(u, l);
            if (c < 0 || !e.spend(p.server, c)) {
                level.playSound(null, pos, ModSounds.PC_DENY.get(), SoundSource.BLOCKS, 0.7f, 1.0f);
            } else {
                e.setUpgrade(p.server, u.id(), l + 1);
                e.log(p.server, p.getGameProfile().getName() + " installed " + Component.translatable("os.projectminecraft.upgrade." + u.id()).getString()
                        + " " + roman(l + 1) + ".");
                level.playSound(null, pos, ModSounds.PC_BUY.get(), SoundSource.BLOCKS, 0.8f, 1.0f);
            }
        } else if (action == RECALL) {
            recall(p, pos);
            return;
        }
        send(p, pos, false);
    }

    public static String roman(int n) {
        return switch (n) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            default -> String.valueOf(n);
        };
    }

    /** Whether a breach is going on in the ruin {@code p} stands in. */
    static boolean breachAround(LivingEntity p) {
        for (WorkConsoleBlockEntity be : WorkConsoleBlockEntity.LOADED)
            if (!be.isRemoved() && be.getLevel() == p.level() && be.breached() && be.ruinA() != null
                    && LCorpRuinsPiece.wholeRuin(be.ruinA(), be.ruinB()).contains(p.position())) return true;
        return false;
    }

    static void deny(ServerPlayer p, BlockPos pos, String why) {
        p.displayClientMessage(Component.literal(why).withStyle(ChatFormatting.RED), true);
        p.level().playSound(null, pos, ModSounds.PC_DENY.get(), SoundSource.BLOCKS, 0.7f, 1.0f);
    }

    /**
     * Emergency Recall: to the nearest other PC on the network (any PC that's been switched on), in front of it. Every 5 minutes,
     * never out of a breach.
     */
    static void recall(ServerPlayer p, BlockPos from) {
        MinecraftServer server = p.server;
        Enkephalin e = Enkephalin.get(server);
        if (e.upgrade("emergency_recall") < 1) {
            deny(p, from, "Emergency Recall isn't installed.");
            return;
        }
        long now = server.overworld().getGameTime(), at = recallAt(p);
        if (at > 0 && now < at + RECALL_TICKS) {
            deny(p, from, "Recall is charging: " + ((at + RECALL_TICKS - now + 19) / 20) + " s.");
            return;
        }
        if (breachAround(p)) {
            deny(p, from, "Recall is locked down: a breach is under way.");
            return;
        }
        GlobalPos best = null;
        double bestD = Double.MAX_VALUE;
        for (GlobalPos g : List.copyOf(e.pcs())) {
            boolean here = g.dimension() == p.level().dimension();
            if (here && g.pos().distSqr(from) < 16 * 16) continue;
            double d = here ? g.pos().distSqr(from) : 1e18;   // another dimension's only if there's nothing in this one
            if (d < bestD) {
                bestD = d;
                best = g;
            }
        }
        ServerLevel to = best == null ? null : server.getLevel(best.dimension());
        if (to == null) {
            deny(p, from, "No other PC on the network. Switch one on first.");
            return;
        }
        var s = to.getBlockState(best.pos());   // loads its chunk
        if (!s.is(LCorpBlocks.FACILITY_PC.get())) {
            e.removePc(best);
            deny(p, from, "That PC is gone from the network. Try again.");
            return;
        }
        Direction face = s.getValue(LCorpBlocks.Facing.FACING);
        BlockPos stand = best.pos().relative(face);
        if (!to.getBlockState(stand).getCollisionShape(to, stand).isEmpty() || !to.getBlockState(stand.above()).getCollisionShape(to, stand.above()).isEmpty())
            stand = best.pos().above();
        ServerLevel was = p.serverLevel();
        DustParticleOptions teal = new DustParticleOptions(new Vector3f(0.4f, 0.95f, 0.8f), 1.3f);
        was.sendParticles(teal, p.getX(), p.getY() + 1, p.getZ(), 40, 0.3, 0.8, 0.3, 0.02);
        was.playSound(null, p.blockPosition(), ModSounds.PC_RECALL.get(), SoundSource.PLAYERS, 0.9f, 1.0f);
        if (p.isPassenger()) p.stopRiding();
        p.teleportTo(to, stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, face.getOpposite().toYRot(), 0);
        CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        kept.putLong("pmRecallAt", now);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        p.getPersistentData().remove("pmRecallAt");
        to.sendParticles(teal, p.getX(), p.getY() + 1, p.getZ(), 40, 0.3, 0.8, 0.3, 0.02);
        to.playSound(null, stand, ModSounds.PC_RECALL.get(), SoundSource.PLAYERS, 0.9f, 1.2f);
        p.displayClientMessage(Component.literal("Emergency Recall").withStyle(ChatFormatting.AQUA), true);
        e.log(server, p.getGameProfile().getName() + " used Emergency Recall.");
    }

    // ------------------------------------------------------------------ the upgrades that act on their own

    /** When they last used Emergency Recall (kept through death; the old root key still read). */
    static long recallAt(ServerPlayer p) {
        long kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getLong("pmRecallAt");
        return Math.max(kept, p.getPersistentData().getLong("pmRecallAt"));
    }

    /** Suppression Protocol: a breached abnormality takes +10% a level inside its own ruin. */
    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent ev) {
        LivingEntity v = ev.getEntity();
        if (v instanceof Player || !(v.level() instanceof ServerLevel sl) || WorkConsoleBlockEntity.LOADED.isEmpty()) return;
        for (WorkConsoleBlockEntity be : WorkConsoleBlockEntity.LOADED) {
            if (be.isRemoved() || be.getLevel() != sl || !be.breached() || be.ruinA() == null || !be.profile().resident().isInstance(v)) continue;
            if (!LCorpRuinsPiece.wholeRuin(be.ruinA(), be.ruinB()).contains(v.position())) continue;
            int l = level(sl.getServer(), "suppression_protocol");
            // the extra never finishes one off by itself (their own guards ran on the hit before this: a kill past them pays nothing)
            if (l > 0) ev.setAmount(Math.min(ev.getAmount() * (1 + 0.1f * l), Math.max(ev.getAmount(), v.getHealth() - 1.01f)));
            return;
        }
    }

    /** Medical Bay: Regeneration II within 6 blocks of a PC, while no breach is going on around you. */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post ev) {
        if (!(ev.getEntity() instanceof ServerPlayer p) || p.tickCount % 40 != 0 || !p.isAlive()) return;
        if (level(p.server, "medical_bay") < 1 || p.getHealth() >= p.getMaxHealth()) return;
        Level l = p.level();
        BlockPos at = p.blockPosition();
        boolean near = false;
        for (BlockPos b : BlockPos.betweenClosed(at.offset(-6, -2, -6), at.offset(6, 2, 6)))
            if (l.getBlockState(b).is(LCorpBlocks.FACILITY_PC.get())) {
                near = true;
                break;
            }
        if (near && !breachAround(p)) p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 1, true, true));   // II: I barely showed (1 health in 3.5 s)
    }
}
