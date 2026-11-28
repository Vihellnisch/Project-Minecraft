package com.slop.projectminecraft.abno.tools;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.WorkConsoleBlockEntity;
import com.slop.projectminecraft.registry.ModItems;
import com.slop.projectminecraft.ruins.LCorpBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Backward Clock (D-09-104, WAW, a tool): a mahogany clockwork box, four Nixie tubes showing the time when it's ready. Wind it
 * and time runs back: every breach going on in the world ends as if it never happened (each its own "stopped" ending, no
 * reward), and a raid near it is undone (its raiders gone, the raid over). Once a day, per world. It costs whoever winds it half
 * their health, 5 levels of experience, and two minutes without natural regeneration (Rewound). (The user's design.)
 * In the ruin's tool room it can't be moved; its portable copy (from the Extraction terminal) can be placed at a base.
 */
public final class BackwardClock {
    private BackwardClock() {}

    public static final int XP = 5, REWOUND_TICKS = 2400, RAID_RANGE = 128, WIND_TICKS = 40;
    /** Its windings are counted here (the world's works map): the terminal's portable copy needs one. */
    public static final String USES_KEY = "backward_clock";

    public static final DeferredHolder<MobEffect, MobEffect> REWOUND = com.slop.projectminecraft.abno.DarkFlame.EFFECTS.register("rewound",
            () -> new MobEffect(MobEffectCategory.HARMFUL, 0xC8A060) {});

    public static final DeferredBlock<ClockBlock> BLOCK = LCorpBlocks.BLOCKS.register("backward_clock", () -> new ClockBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_BROWN).strength(-1.0f, 3600000.0f).noOcclusion().sound(SoundType.WOOD).noLootTable()));
    public static final DeferredBlock<ClockBlock> PORTABLE = LCorpBlocks.BLOCKS.register("backward_clock_portable", () -> new ClockBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_BROWN).strength(2.0f, 6.0f).noOcclusion().sound(SoundType.WOOD)));

    static {
        ModItems.ITEMS.register("backward_clock", () -> new net.minecraft.world.item.BlockItem(BLOCK.get(), new Item.Properties().rarity(Rarity.EPIC)));
        ModItems.ITEMS.register("backward_clock_portable", () -> new net.minecraft.world.item.BlockItem(PORTABLE.get(), new Item.Properties().rarity(Rarity.EPIC)) {
            @Override
            public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext ctx, List<Component> tip, net.minecraft.world.item.TooltipFlag flag) {
                tip.add(Component.literal("Wound: every breach in the world rewound (no reward), and a raid nearby undone.").withStyle(ChatFormatting.GRAY));
                tip.add(Component.literal("Once a day. Costs half your health, 5 levels, and 2 minutes without natural regeneration.").withStyle(ChatFormatting.GRAY));
            }
        });
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ClockEntity>> BE = com.slop.projectminecraft.abno.AbnoBlockEntities.TYPES.register(
            "backward_clock", () -> BlockEntityType.Builder.of(ClockEntity::new, BLOCK.get(), PORTABLE.get()).build(null));

    public static void init() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(BackwardClock.class);
    }

    // ------------------------------------------------------------------ once a day, per world

    public static final class Used extends net.minecraft.world.level.saveddata.SavedData {
        long day = -1;

        static Used get(ServerLevel level) {
            return level.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(Used::new, Used::load), "projectminecraft_backward_clock");
        }

        static Used load(CompoundTag tag, HolderLookup.Provider reg) {
            Used u = new Used();
            u.day = tag.getLong("Day");
            return u;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider reg) {
            tag.putLong("Day", day);
            return tag;
        }
    }

    static long day(Level level) {
        return level.getDayTime() / 24000;
    }

    // ------------------------------------------------------------------ the rewind

    /** What there is to rewind now: the breached consoles in this world, and the raid near {@code at}. */
    static List<WorkConsoleBlockEntity> breaches(ServerLevel level) {
        List<WorkConsoleBlockEntity> out = new ArrayList<>();
        for (WorkConsoleBlockEntity c : new ArrayList<>(WorkConsoleBlockEntity.LOADED))
            if (c.getLevel() == level && !c.isRemoved() && c.breached()) out.add(c);
        return out;
    }

    /** Tours: how many breaches are going on in this world. */
    public static int breachCount(ServerLevel level) {
        return breaches(level).size();
    }

    /** The raid's members near it: those of the raid, and any raider near it still sworn to one (a raid already given up). */
    static List<Raider> raiders(ServerLevel level, BlockPos at, Raid raid) {
        java.util.Set<Raider> out = new java.util.LinkedHashSet<>();
        if (raid != null) out.addAll(raid.getAllRaiders());
        out.addAll(level.getEntitiesOfClass(Raider.class, new net.minecraft.world.phys.AABB(at).inflate(RAID_RANGE), r -> r.isAlive() && r.getCurrentRaid() != null));
        return new ArrayList<>(out);
    }

    static Raid raid(ServerLevel level, BlockPos at) {
        Raid r = level.getRaids().getNearbyRaid(at, RAID_RANGE * RAID_RANGE);
        return r != null && (r.isActive() || r.getTotalRaidersAlive() > 0) ? r : null;
    }

    /** Someone winds it. */
    public static void wind(ServerLevel level, BlockPos pos, ServerPlayer p) {
        Used used = Used.get(level);
        if (used.day == day(level)) {
            p.displayClientMessage(Component.literal("It has already been used today. Its tubes are dark.").withStyle(ChatFormatting.GRAY), true);
            if (level.getBlockEntity(pos) instanceof ClockEntity be) be.darken(level, used.day);
            level.playSound(null, pos, com.slop.projectminecraft.registry.ModSounds.CLOCK_REFUSE.get(), SoundSource.BLOCKS, 0.8f, 1f);
            return;
        }
        List<WorkConsoleBlockEntity> bs = breaches(level);
        Raid raid = raid(level, pos);
        List<Raider> raiders = raiders(level, pos, raid);
        boolean lost = OldFaith.lostToday(p);
        if (bs.isEmpty() && raid == null && raiders.isEmpty() && !lost) {
            p.displayClientMessage(Component.literal("There is nothing to rewind.").withStyle(ChatFormatting.GRAY), true);
            level.playSound(null, pos, com.slop.projectminecraft.registry.ModSounds.CLOCK_REFUSE.get(), SoundSource.BLOCKS, 0.8f, 1.1f);
            return;
        }
        if (!p.getAbilities().instabuild && p.experienceLevel < XP) {
            p.displayClientMessage(Component.literal("It needs " + XP + " levels of experience to wind.").withStyle(ChatFormatting.RED), true);
            return;
        }
        used.day = day(level);
        used.setDirty();
        // the price
        if (!p.getAbilities().instabuild) {
            p.giveExperienceLevels(-XP);
            if (p.getHealth() > 2f) p.setHealth(Math.max(2f, p.getHealth() - p.getMaxHealth() / 2f));
            p.hurtMarked = true;
            p.addEffect(new MobEffectInstance(REWOUND, REWOUND_TICKS, 0, false, true, true));
        }
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 1f, 0.7f);
        // time runs back
        int n = 0;
        for (WorkConsoleBlockEntity c : bs) if (c.rewind()) n++;
        for (Raider r : raiders) {
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, r.getX(), r.getY() + 1, r.getZ(), 30, 0.4, 0.8, 0.4, 0.05);
            r.discard();
        }
        if (raid != null) raid.stop();
        // its secret: what Old Faith and Promise took from you today comes back, though worn to half what it had left
        int returned = 0;
        for (net.minecraft.world.item.ItemStack it : OldFaith.takeLostToday(p)) {
            if (it.isDamageableItem()) {
                int left = it.getMaxDamage() - it.getDamageValue();
                it.setDamageValue(it.getMaxDamage() - Math.max(1, left / 2));
            }
            Component name = it.getHoverName();                                    // before add(): it empties the stack it takes
            if (!p.getInventory().add(it)) p.drop(it, false);
            returned++;
            p.displayClientMessage(Component.literal("Something you lost today finds its way back to you, worn: ").withStyle(ChatFormatting.GOLD)
                    .append(name), false);
        }
        if (level.getBlockEntity(pos) instanceof ClockEntity be) be.wound(level);
        for (ClockEntity other : new ArrayList<>(ClockEntity.LOADED))
            if (other.getLevel() instanceof ServerLevel ol && !other.isRemoved()) other.darken(ol, used.day);
        var c = pos.getCenter();
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y + 0.4, c.z, 120, 0.6, 0.6, 0.6, 0.4);
        level.playSound(null, pos, com.slop.projectminecraft.registry.ModSounds.CLOCK_WIND.get(), SoundSource.BLOCKS, 1.2f, 1f);
        level.playSound(null, pos, com.slop.projectminecraft.registry.ModSounds.CLOCK_REWIND.get(), SoundSource.BLOCKS, 2.5f, 1f);
        com.slop.projectminecraft.abno.Enkephalin.get(level.getServer()).addWorks(USES_KEY, 1);
        for (ServerPlayer o : level.players()) {
            List<String> parts = new ArrayList<>();
            if (n > 0) parts.add(n + " breach" + (n > 1 ? "es" : "") + " never happened");
            if (!raiders.isEmpty() || raid != null) parts.add("the raid never came");
            o.displayClientMessage(Component.literal(parts.isEmpty() ? "Time runs backward." : "Time runs backward. " + String.join("; ", parts) + ".").withStyle(ChatFormatting.GOLD), true);
            if (o.distanceToSqr(c) < 64 * 64)
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(o, new com.slop.projectminecraft.network.FxPayload(
                        com.slop.projectminecraft.network.FxPayload.SHAKE, 0, 0, 0, 0.3, 0, 0, 0));
        }
        ProjectMinecraft.LOGGER.info("[clock] {} wound it: {} breaches rewound, {} raiders undone, {} lost items returned", p.getName().getString(), n, raiders.size(), returned);
    }

    /** Rewound: no natural regeneration (healing from Regeneration, potions and the like still works). */
    @SubscribeEvent
    public static void onHeal(LivingHealEvent e) {
        var v = e.getEntity();
        if (v.hasEffect(REWOUND) && !v.hasEffect(MobEffects.REGENERATION) && e.getAmount() <= 1.0f) e.setCanceled(true);
    }

    // ------------------------------------------------------------------ the block

    public static class ClockBlock extends HorizontalDirectionalBlock implements EntityBlock {
        static final com.mojang.serialization.MapCodec<ClockBlock> CODEC = simpleCodec(ClockBlock::new);
        static final VoxelShape NS = Block.box(1, 0, 3.5, 15, 13, 12.5), EW = Block.box(3.5, 0, 1, 12.5, 13, 15);

        ClockBlock(BlockBehaviour.Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected com.mojang.serialization.MapCodec<? extends HorizontalDirectionalBlock> codec() {
            return CODEC;
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FACING);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos pos, CollisionContext ctx) {
            return s.getValue(FACING).getAxis() == Direction.Axis.Z ? NS : EW;
        }

        @Override
        protected RenderShape getRenderShape(BlockState s) {
            return RenderShape.ENTITYBLOCK_ANIMATED;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
            return new ClockEntity(pos, s);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player p, BlockHitResult hit) {
            if (!level.isClientSide && p instanceof ServerPlayer sp) wind((ServerLevel) level, pos, sp);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    public static class ClockEntity extends BlockEntity {
        /** The day it was last wound (synced: the tubes are dark that day), and the game time (the key's turn). */
        public long usedDay = -1, woundAt = -1000;

        public ClockEntity(BlockPos pos, BlockState s) {
            super(BE.get(), pos, s);
        }

        /** Clocks loaded on the server (the wound one darkens them all). */
        static final java.util.Set<ClockEntity> LOADED = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

        /** The world's clock was used on {@code day}: dark today (synced). */
        void darken(ServerLevel level, long day) {
            if (usedDay == day) return;
            usedDay = day;
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        @Override
        public void setRemoved() {
            super.setRemoved();
            if (level != null && !level.isClientSide) LOADED.remove(this);
        }

        void wound(ServerLevel level) {
            usedDay = day(level);
            woundAt = level.getGameTime();
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        /** Ready (its tubes lit): not wound today, in this world (the client's copy knows only this clock). */
        public boolean ready() {
            return level == null || usedDay != day(level);
        }

        @Override
        public void onLoad() {
            super.onLoad();
            // the world's use counts for every clock in it
            if (level instanceof ServerLevel sl) {
                LOADED.add(this);
                usedDay = Used.get(sl).day;
            }
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
            super.saveAdditional(tag, reg);
            tag.putLong("UsedDay", usedDay);
            tag.putLong("WoundAt", woundAt);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
            super.loadAdditional(tag, reg);
            usedDay = tag.contains("UsedDay") ? tag.getLong("UsedDay") : -1;
            woundAt = tag.getLong("WoundAt");
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider reg) {
            return saveWithoutMetadata(reg);
        }

        @Override
        public Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
