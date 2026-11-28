package com.slop.projectminecraft.abno.tools;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.registry.ModItems;
import com.slop.projectminecraft.ruins.LCorpBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Old Faith and Promise (T-09-97, ZAYIN, a tool): a marble orb hanging from the ceiling, two jigsaw lizards wrapped round it.
 * Bring it a weapon, tool or piece of armour and some XP: the item goes in, the orb shakes and rings, and then either it glows
 * gold and gives the item back better (a tier up, wood to netherite, or one of its enchantments a level higher, past the
 * vanilla limit too), or it turns black and the item is gone. Every success is a little more faith on the item, and every
 * further try is riskier. (Its odds and costs are the user's design.)
 */
public final class OldFaith {
    private OldFaith() {}

    public static final DeferredBlock<OrbBlock> BLOCK = LCorpBlocks.BLOCKS.register("old_faith_and_promise", () -> new OrbBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_BLUE).strength(-1.0f, 3600000.0f).noOcclusion().lightLevel(s -> 6).sound(SoundType.GLASS).noLootTable()));

    /** The copy made at the Extraction terminal (after 5 turns of the orb): the same orb, but it can be taken down and hung elsewhere. */
    public static final DeferredBlock<OrbBlock> PORTABLE = LCorpBlocks.BLOCKS.register("old_faith_and_promise_portable", () -> new OrbBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_BLUE).strength(1.5f, 6.0f).noOcclusion().lightLevel(s -> 6).sound(SoundType.GLASS)));
    /** Its turns are counted here (the world's works map): the terminal's portable copy needs 5. */
    public static final String USES_KEY = "old_faith";

    static {
        ModItems.ITEMS.register("old_faith_and_promise", () -> new net.minecraft.world.item.BlockItem(BLOCK.get(), new Item.Properties().rarity(Rarity.RARE)));
        ModItems.ITEMS.register("old_faith_and_promise_portable", () -> new net.minecraft.world.item.BlockItem(PORTABLE.get(), new Item.Properties().rarity(Rarity.RARE)) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext ctx, java.util.List<Component> tip, net.minecraft.world.item.TooltipFlag flag) {
                tip.add(Component.literal("Hang it from a ceiling. Give it a weapon, a tool or armour, then shift-right-click:").withStyle(ChatFormatting.GRAY));
                tip.add(Component.literal("a tier up or an enchantment higher (past the limit too), or the item is gone.").withStyle(ChatFormatting.GRAY));
            }
        });
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OrbEntity>> BE = com.slop.projectminecraft.abno.AbnoBlockEntities.TYPES.register(
            "old_faith_and_promise", () -> BlockEntityType.Builder.of(OrbEntity::new, BLOCK.get(), PORTABLE.get()).build(null));

    public static void init() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(OldFaith::tooltip);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(OldFaith::onRightClick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(OldFaith::onClone);
    }

    static void onRightClick(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        if (e.getEntity().isSecondaryUseActive() && e.getLevel().getBlockEntity(e.getPos()) instanceof OrbEntity be && be.state == LOADED) {
            e.setUseBlock(net.neoforged.neoforge.common.util.TriState.TRUE);
            e.setUseItem(net.neoforged.neoforge.common.util.TriState.FALSE);
        }
    }

    /** Persistent data the player keeps through death and the End's return (a new player object both times). */
    static void onClone(net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone e) {
        CompoundTag from = e.getOriginal().getPersistentData(), to = e.getEntity().getPersistentData();
        java.util.List<String> keys = new java.util.ArrayList<>(java.util.List.of("OldFaithLost", "OldFaithLostDay"));
        if (!e.isWasDeath()) keys.addAll(java.util.List.of("SmileCorpseDay", "SmileCorpses", "SmileScreechAt"));
        for (String k : keys) if (from.contains(k)) to.put(k, from.get(k).copy());
    }

    /** Any item the orb has rewarded shows how much faith it carries (each one makes the next turn riskier). */
    static void tooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent e) {
        int f = faith(e.getItemStack());
        if (f > 0) e.getToolTip().add(1, Component.literal("Faith: " + f).withStyle(ChatFormatting.GOLD)
                .append(Component.literal(f == 1 ? " (rewarded once)" : " (rewarded " + f + " times)").withStyle(ChatFormatting.DARK_GRAY)));
    }

    // ------------------------------------------------------------------ the odds and costs

    /** The chance of success at each faith (successes already on the item); every try after the table: the last. */
    static final float[] ODDS = {0.75f, 0.60f, 0.45f, 0.30f, 0.18f, 0.10f};
    /** Pushing (or already being) past an enchantment's vanilla limit: this much less. */
    static final float PAST_LIMIT = 0.10f;
    public static final int WORK_TICKS = 60, RESULT_TICKS = 50;
    /** Tours: the next outcome, forced (null: the dice). */
    public static Boolean FORCE;

    public static int faith(ItemStack s) {
        return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt("OldFaith");
    }

    public static void setFaith(ItemStack s, int n) {
        CompoundTag t = s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        t.putInt("OldFaith", n);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
    }

    /** What it took from someone today (the Backward Clock can turn that back): kept on them, with the day. */
    static void remember(Player p, ItemStack lost) {
        CompoundTag d = p.getPersistentData();
        long day = p.level().getDayTime() / 24000;
        net.minecraft.nbt.ListTag l = d.getLong("OldFaithLostDay") == day ? d.getList("OldFaithLost", net.minecraft.nbt.Tag.TAG_COMPOUND) : new net.minecraft.nbt.ListTag();
        l.add(lost.save(p.registryAccess()));
        d.put("OldFaithLost", l);
        d.putLong("OldFaithLostDay", day);
    }

    /** What it took from {@code p} today (and forgets it): the Backward Clock's secret. */
    public static java.util.List<ItemStack> takeLostToday(Player p) {
        CompoundTag d = p.getPersistentData();
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        if (d.getLong("OldFaithLostDay") != p.level().getDayTime() / 24000) return out;
        for (net.minecraft.nbt.Tag t : d.getList("OldFaithLost", net.minecraft.nbt.Tag.TAG_COMPOUND))
            ItemStack.parse(p.registryAccess(), t).ifPresent(out::add);
        d.remove("OldFaithLost");
        d.remove("OldFaithLostDay");
        return out;
    }

    /** Whether it took something from {@code p} today. */
    public static boolean lostToday(Player p) {
        CompoundTag d = p.getPersistentData();
        return d.getLong("OldFaithLostDay") == p.level().getDayTime() / 24000 && !d.getList("OldFaithLost", net.minecraft.nbt.Tag.TAG_COMPOUND).isEmpty();
    }

    static boolean pastLimit(ItemStack s) {
        for (var e : s.getTagEnchantments().entrySet()) if (e.getIntValue() > e.getKey().value().getMaxLevel()) return true;
        return false;
    }

    static int xpCost(ItemStack s) {
        if (pastLimit(s)) return 10;
        return faith(s) == 0 ? 3 : 5;
    }

    // ------------------------------------------------------------------ what it can do to an item

    /** Wood, stone, iron, diamond, netherite (gold counts as iron; leather and chain lead to iron too). */
    static final String[][] TIERS = {{"wooden_", "stone_"}, {"stone_", "iron_"}, {"golden_", "diamond_"}, {"iron_", "diamond_"}, {"diamond_", "netherite_"},
            {"leather_", "chainmail_"}, {"chainmail_", "iron_"}};

    /** The next tier of this item, or null. */
    static Item nextTier(ItemStack s) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(s.getItem());
        if (!id.getNamespace().equals("minecraft")) return null;
        for (String[] t : TIERS) {
            if (!id.getPath().startsWith(t[0])) continue;
            ResourceLocation next = ResourceLocation.withDefaultNamespace(t[1] + id.getPath().substring(t[0].length()));
            Item it = BuiltInRegistries.ITEM.get(next);
            if (it != net.minecraft.world.item.Items.AIR) return it;
        }
        return null;
    }

    /** What it will try on this item: a tier up, an enchantment raised (which one), or a new one. */
    record Plan(boolean tier, Holder<Enchantment> enchant, int toLevel) {
        boolean pastLimit() {
            return enchant != null && toLevel > enchant.value().getMaxLevel();
        }
    }

    static boolean acceptable(ItemStack s) {
        return !s.isEmpty() && s.getCount() == 1 && (s.isDamageableItem() || !s.getTagEnchantments().isEmpty()) && !(s.getItem() instanceof net.minecraft.world.item.BlockItem);
    }

    static Plan plan(ItemStack s, Level level, RandomSource r) {
        List<Plan> options = new ArrayList<>();
        if (nextTier(s) != null) options.add(new Plan(true, null, 0));
        ItemEnchantments ench = s.getTagEnchantments();
        for (var e : ench.entrySet()) if (!e.getKey().is(net.minecraft.tags.EnchantmentTags.CURSE)) options.add(new Plan(false, e.getKey(), e.getIntValue() + 1));
        if (ench.isEmpty()) {
            List<Holder<Enchantment>> fit = new ArrayList<>();
            level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).holders().forEach(h -> {
                if (!h.is(EnchantmentTags.CURSE) && h.value().canEnchant(s)) fit.add(h);
            });
            if (!fit.isEmpty()) options.add(new Plan(false, fit.get(r.nextInt(fit.size())), 1));
        }
        return options.isEmpty() ? null : options.get(r.nextInt(options.size()));
    }

    static float odds(ItemStack s, Plan p) {
        float o = ODDS[Math.min(faith(s), ODDS.length - 1)];
        if (p.pastLimit() || pastLimit(s)) o -= PAST_LIMIT;
        return Math.max(0.03f, o);
    }

    /** It works its will: the upgraded item (faith + 1). */
    static ItemStack apply(ItemStack s, Plan p) {
        ItemStack out = s;
        if (p.tier()) {
            Item next = nextTier(s);
            out = s.transmuteCopy(next, 1);
            out.setDamageValue(0);
        } else {
            out = s.copy();
            Holder<Enchantment> h = p.enchant();
            EnchantmentHelper.updateEnchantments(out, m -> m.set(h, p.toLevel()));
        }
        setFaith(out, faith(s) + 1);
        return out;
    }

    // ------------------------------------------------------------------ the block

    public static class OrbBlock extends net.minecraft.world.level.block.HorizontalDirectionalBlock implements EntityBlock {
        static final VoxelShape SHAPE = Block.box(2, 1, 2, 14, 13, 14);
        static final com.mojang.serialization.MapCodec<OrbBlock> CODEC = simpleCodec(OrbBlock::new);

        OrbBlock(BlockBehaviour.Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH));
        }

        @Override
        protected com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.block.HorizontalDirectionalBlock> codec() {
            return CODEC;
        }

        @Override
        protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> b) {
            b.add(FACING);
        }

        /** Its front (the lizards' faces, the bubble where the item turns) towards whoever hung it. */
        @Override
        public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext ctx) {
            return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }

        @Override
        protected void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
            if (!s.is(now.getBlock()) && level.getBlockEntity(pos) instanceof OrbEntity be && !be.held.isEmpty()) {
                net.minecraft.world.Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, be.held);
                be.held = ItemStack.EMPTY;
            }
            super.onRemove(s, level, pos, now, moved);
        }

        @Override
        protected RenderShape getRenderShape(BlockState s) {
            return RenderShape.ENTITYBLOCK_ANIMATED;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
            return new OrbEntity(pos, s);
        }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> type) {
            return level.isClientSide || type != BE.get() ? null : (l, p, st, be) -> ((OrbEntity) be).tick((ServerLevel) l);
        }

        @Override
        protected ItemInteractionResult useItemOn(ItemStack stack, BlockState s, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
            if (!(level.getBlockEntity(pos) instanceof OrbEntity be)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (!level.isClientSide && p instanceof ServerPlayer sp) be.offer(sp, hand);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override
        protected net.minecraft.world.InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player p, BlockHitResult hit) {
            if (!level.isClientSide && p instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof OrbEntity be) be.offer(sp, InteractionHand.MAIN_HAND);
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    // ------------------------------------------------------------------ its state

    public static final byte IDLE = 0, WORKING = 1, SUCCESS = 2, FAILURE = 3, LOADED = 4;

    public static class OrbEntity extends BlockEntity {
        public byte state = IDLE;
        public long stateAt;
        public ItemStack held = ItemStack.EMPTY;
        java.util.UUID owner;
        Plan plan;
        float chance;

        public OrbEntity(BlockPos pos, BlockState s) {
            super(BE.get(), pos, s);
        }

        void setState(byte st) {
            state = st;
            stateAt = level == null ? 0 : level.getGameTime();
            setChanged();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        /**
         * A right-click. The safe lock: empty, an item held out goes in (nothing spent, nothing risked); loaded, a plain
         * right-click takes it back, and only a shift-right-click starts the turn.
         */
        public void offer(ServerPlayer p, InteractionHand hand) {
            ItemStack s = p.getItemInHand(hand);
            if (state == WORKING || state == SUCCESS || state == FAILURE) {
                p.displayClientMessage(Component.literal("The orb is still turning.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            if (state == LOADED) {
                if (owner != null && !owner.equals(p.getUUID()) && level.getServer().getPlayerList().getPlayer(owner) != null) {
                    p.displayClientMessage(Component.literal("It holds someone else's offering.").withStyle(ChatFormatting.GRAY), true);
                    return;
                }
                if (p.isShiftKeyDown()) start(p);
                else takeBack(p);
                return;
            }
            if (s.isEmpty()) {
                p.displayClientMessage(Component.literal("Old Faith and Promise: give it a weapon, a tool or armour.").withStyle(ChatFormatting.GOLD), true);
                level.playSound(null, worldPosition, com.slop.projectminecraft.registry.ModSounds.FAITH_RING.get(), SoundSource.BLOCKS, 0.7f, 0.9f);
                return;
            }
            if (!acceptable(s)) {
                p.displayClientMessage(Component.literal("It wants a weapon, a tool or armour (one at a time).").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            Plan pl = plan(s, level, level.random);
            if (pl == null) {
                p.displayClientMessage(Component.literal("There is nothing it can promise this.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            plan = pl;
            chance = odds(s, pl);
            held = s.copy();
            owner = p.getUUID();
            p.setItemInHand(hand, ItemStack.EMPTY);
            setState(LOADED);
            level.playSound(null, worldPosition, com.slop.projectminecraft.registry.ModSounds.FAITH_RING.get(), SoundSource.BLOCKS, 1f, 0.8f);
            p.displayClientMessage(Component.literal(String.format("It holds your %s: %d%% faith, %d levels. Shift-right-click to begin, right-click to take it back.",
                    held.getHoverName().getString(), Math.round(chance * 100), xpCost(held))).withStyle(ChatFormatting.GOLD), true);
        }

        void takeBack(ServerPlayer p) {
            ItemStack out = held.copy();
            held = ItemStack.EMPTY;
            plan = null;
            owner = null;
            setState(IDLE);
            if (!p.getInventory().add(out)) p.drop(out, false);
            level.playSound(null, worldPosition, com.slop.projectminecraft.registry.ModSounds.FAITH_RING.get(), SoundSource.BLOCKS, 0.8f, 1.2f);
            p.displayClientMessage(Component.literal("You take it back.").withStyle(ChatFormatting.GRAY), true);
        }

        /** Shift-right-click, loaded: the price paid, the turn begins. */
        void start(ServerPlayer p) {
            int cost = xpCost(held);
            if (!p.getAbilities().instabuild && p.experienceLevel < cost) {
                p.displayClientMessage(Component.literal("It asks " + cost + " levels of experience.").withStyle(ChatFormatting.RED), true);
                return;
            }
            if (plan == null) plan = plan(held, level, level.random);
            if (plan == null) {
                takeBack(p);
                return;
            }
            chance = odds(held, plan);
            if (!p.getAbilities().instabuild) p.giveExperienceLevels(-cost);
            owner = p.getUUID();
            setState(WORKING);
            ProjectMinecraft.LOGGER.info("[oldfaith] {} offers {} (faith {}): {} at {}%, {} levels", p.getName().getString(), BuiltInRegistries.ITEM.getKey(held.getItem()),
                    faith(held), plan.tier() ? "tier up" : plan.enchant().getRegisteredName() + " " + plan.toLevel(), Math.round(chance * 100), cost);
            p.displayClientMessage(Component.literal(String.format("The marble begins to turn. (%d%% faith)", Math.round(chance * 100))).withStyle(ChatFormatting.GOLD), true);
            level.playSound(null, worldPosition, com.slop.projectminecraft.registry.ModSounds.FAITH_START.get(), SoundSource.BLOCKS, 1.2f, 1f);
        }

        /** Tours: load and start in one (as a right-click, then a shift-right-click). */
        public void offerAndStart(ServerPlayer p, InteractionHand hand) {
            offer(p, hand);
            if (state == LOADED) start(p);
        }

        void tick(ServerLevel level) {
            long t = level.getGameTime() - stateAt;
            if (state == WORKING && plan == null) {
                // a world closed mid-turn: nothing promised, it still holds the item (take it back, or begin again)
                setState(held.isEmpty() ? IDLE : LOADED);
                return;
            }
            if (state == IDLE && !held.isEmpty()) {
                // an orb from before the fix, still showing a copy of an item it already handed back: let it go
                held = ItemStack.EMPTY;
                setState(IDLE);
                return;
            }
            if (state == WORKING) {
                if (t > 10 && t % 6 == 0) level.playSound(null, worldPosition, com.slop.projectminecraft.registry.ModSounds.FAITH_RATTLE.get(), SoundSource.BLOCKS, 0.6f + 0.5f * t / WORK_TICKS, 0.8f + t / (float) WORK_TICKS * 0.5f);
                if (t >= WORK_TICKS) resolve(level);
            } else if ((state == SUCCESS || state == FAILURE) && t >= RESULT_TICKS) setState(IDLE);
        }

        /** Faith kept, or betrayed. */
        void resolve(ServerLevel level) {
            Player p = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
            boolean ok = FORCE != null ? FORCE : level.random.nextFloat() < chance;
            com.slop.projectminecraft.abno.Enkephalin.get(level.getServer()).addWorks(USES_KEY, 1);
            var c = worldPosition.getCenter();
            if (ok && plan != null) {
                ItemStack out = apply(held, plan);
                held = ItemStack.EMPTY;                                        // it's handed back at once: the orb keeps no copy
                setState(SUCCESS);
                level.sendParticles(ParticleTypes.WAX_ON, c.x, c.y, c.z, 40, 0.4, 0.4, 0.4, 0.3);
                level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 20, 0.3, 0.3, 0.3, 0.1);
                level.playSound(null, worldPosition, com.slop.projectminecraft.registry.ModSounds.FAITH_SUCCESS.get(), SoundSource.BLOCKS, 1.3f, 1f);
                ItemEntity it = new ItemEntity(level, c.x, c.y - 0.6, c.z, out);
                it.setDeltaMovement(0, -0.05, 0);
                it.setNoPickUpDelay();
                if (p != null && p.isAlive() && p.level() == level && p.distanceToSqr(c) < 64 && p.getInventory().add(out.copy())) it = null;
                if (it != null) level.addFreshEntity(it);
                if (p != null) p.displayClientMessage(Component.literal("Your faith was rewarded: ").withStyle(ChatFormatting.GOLD).append(out.getHoverName())
                        .append(Component.literal(plan.tier() ? " (a tier up)" : " (" + plan.enchant().value().description().getString() + " " + plan.toLevel() + ")")
                                .withStyle(ChatFormatting.YELLOW)), true);
            } else {
                Component lost = held.getHoverName().copy();
                if (p != null) remember(p, held);
                held = ItemStack.EMPTY;                                        // gone before the clients hear of it
                setState(FAILURE);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 20, 0.3, 0.3, 0.3, 0.01);
                level.playSound(null, worldPosition, com.slop.projectminecraft.registry.ModSounds.FAITH_FAILURE.get(), SoundSource.BLOCKS, 1.4f, 1f);
                if (p != null) p.displayClientMessage(Component.literal("Only hollowness and betrayal. ").withStyle(ChatFormatting.DARK_GRAY)
                        .append(lost.copy().withStyle(ChatFormatting.GRAY)).append(Component.literal(" is gone.").withStyle(ChatFormatting.DARK_GRAY)), true);
            }
            ProjectMinecraft.LOGGER.info("[oldfaith] {}", ok ? "success: handed back" : "failure: destroyed");
            plan = null;
            owner = null;
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
            super.saveAdditional(tag, reg);
            tag.putByte("State", state);
            tag.putLong("StateAt", stateAt);
            if (!held.isEmpty()) tag.put("Held", held.save(reg));
            if (owner != null) tag.putUUID("Owner", owner);
            tag.putFloat("Chance", chance);
            if (plan != null) {
                tag.putBoolean("PlanTier", plan.tier());
                tag.putInt("PlanLevel", plan.toLevel());
                if (plan.enchant() != null) plan.enchant().unwrapKey().ifPresent(k -> tag.putString("PlanEnchant", k.location().toString()));
            }
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
            super.loadAdditional(tag, reg);
            state = tag.getByte("State");
            stateAt = tag.getLong("StateAt");
            held = tag.contains("Held") ? ItemStack.parseOptional(reg, tag.getCompound("Held")) : ItemStack.EMPTY;
            owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
            chance = tag.getFloat("Chance");
            plan = null;
            if (tag.contains("PlanTier")) {
                Holder<Enchantment> h = null;
                if (tag.contains("PlanEnchant"))
                    h = reg.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                            .get(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENCHANTMENT, net.minecraft.resources.ResourceLocation.parse(tag.getString("PlanEnchant"))))
                            .map(r -> (Holder<Enchantment>) r).orElse(null);
                if (tag.getBoolean("PlanTier") || h != null) plan = new Plan(tag.getBoolean("PlanTier"), h, tag.getInt("PlanLevel"));
            }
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
