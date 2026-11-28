package com.slop.projectminecraft.abno.scorched;

import com.slop.projectminecraft.registry.ModItems;
import com.slop.projectminecraft.ruins.LCorpBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;

/**
 * Scorched Girl's items: what she leaves (Burnt Matches; Ashes of Warmth, rarely) and her E.G.O, Fourth Match Flame, as
 * LobCorp has it: the cannon (grey plates, a charred barrel, match-wood grips, a red ring at the muzzle), the suit (a black suit
 * and red tie, the sleeves burnt to scribbles) and the gift (a lit match held in the mouth). Her display figure too.
 */
public final class ScorchedItems {
    private ScorchedItems() {
    }

    static DeferredItem<Item> material(String id, Rarity rarity, String lore) {
        return ModItems.ITEMS.register(id, () -> new Item(new Item.Properties().rarity(rarity)) {
            @Override
            public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
                tip.add(Component.literal(lore).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
        });
    }

    public static final DeferredItem<Item> BURNT_MATCH = material("burnt_match", Rarity.UNCOMMON, "Burnt down to the fingers. It is still warm.");
    public static final DeferredItem<Item> ASHES = material("ashes_of_warmth", Rarity.RARE, "Happiness, warmth, light: what the fire left of them.");

    public static final DeferredHolder<net.minecraft.world.item.ArmorMaterial, net.minecraft.world.item.ArmorMaterial> SUIT_MATERIAL =
            com.slop.projectminecraft.abno.AbnoItems.MATERIALS.register("fourth_match", () -> new net.minecraft.world.item.ArmorMaterial(
                    new java.util.EnumMap<>(java.util.Map.of(net.minecraft.world.item.ArmorItem.Type.HELMET, 2, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, 6,
                            net.minecraft.world.item.ArmorItem.Type.LEGGINGS, 5, net.minecraft.world.item.ArmorItem.Type.BOOTS, 2, net.minecraft.world.item.ArmorItem.Type.BODY, 6)),
                    15, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER, () -> net.minecraft.world.item.crafting.Ingredient.of(BURNT_MATCH.get()),
                    List.of(new net.minecraft.world.item.ArmorMaterial.Layer(com.slop.projectminecraft.ProjectMinecraft.id("fourth_match"))), 0.5f, 0.0f));

    static Item.Properties egoProps() {
        return new Item.Properties().stacksTo(1).rarity(Rarity.EPIC);
    }

    @SuppressWarnings("unchecked")
    static DeferredItem<Item> suit(String id, net.minecraft.world.item.ArmorItem.Type type) {
        return ModItems.ITEMS.register(id, () -> new net.minecraft.world.item.ArmorItem((net.minecraft.core.Holder<net.minecraft.world.item.ArmorMaterial>) (Object) SUIT_MATERIAL, type,
                egoProps().durability(type.getDurability(25)).fireResistant()) {
            @Override
            public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
                tip.add(Component.literal("Already charred from the moment of extraction. No one knows whether it is actually fireproof.").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
                tip.add(Component.literal("Each piece: -20% Red; +10% Black, +50% Pale.").withStyle(ChatFormatting.GRAY));
                tip.add(Component.literal("Wearing the coat: fire and burning hurt half as much.").withStyle(ChatFormatting.GRAY));
                tip.add(Component.literal("Resonance (suit, trousers, gift): Mark of the Match, Warmth, and [B] Strike the Match with the cannon.").withStyle(ChatFormatting.AQUA));
            }
        });
    }

    public static final DeferredItem<Item> COAT = suit("fourth_match_coat", net.minecraft.world.item.ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<Item> TROUSERS = suit("fourth_match_trousers", net.minecraft.world.item.ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<FourthMatchCannon> CANNON = ModItems.ITEMS.register("fourth_match_cannon", () -> new FourthMatchCannon(egoProps().fireResistant()));
    public static final DeferredItem<Item> GIFT = ModItems.ITEMS.register("fourth_match_gift", () -> new Item(egoProps()) {
        @Override
        public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player p, net.minecraft.world.InteractionHand hand) {
            ItemStack stack = p.getItemInHand(hand);
            if (p instanceof net.minecraft.server.level.ServerPlayer sp) com.slop.projectminecraft.abno.GiftSlots.insert(sp, stack);
            return net.minecraft.world.InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.literal("Gift (mouth). A lit match, held between the teeth.").withStyle(ChatFormatting.LIGHT_PURPLE));
            tip.add(Component.literal("Worn: +2 hearts.").withStyle(ChatFormatting.GRAY));
        }
    });

    public static final List<DeferredItem<? extends Item>> GEAR = List.of(CANNON, COAT, TROUSERS, GIFT, BURNT_MATCH, ASHES);

    public static boolean wearsGift(Player p) {
        return com.slop.projectminecraft.abno.GiftSlots.has(p, GIFT.get());
    }

    // ------------------------------------------------------------------ the display figure

    public static final DeferredBlock<Display> DISPLAY = LCorpBlocks.BLOCKS.register("scorched_girl_display", () -> new Display(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.0f).noOcclusion().sound(SoundType.STONE).lightLevel(s -> 6)));

    static {
        ModItems.ITEMS.register("scorched_girl_display", () -> new net.minecraft.world.item.BlockItem(DISPLAY.get(), new Item.Properties().rarity(Rarity.RARE)));
    }

    public static final DeferredHolder<net.minecraft.world.level.block.entity.BlockEntityType<?>, net.minecraft.world.level.block.entity.BlockEntityType<DisplayEntity>> DISPLAY_BE =
            com.slop.projectminecraft.abno.AbnoBlockEntities.TYPES.register("scorched_girl_display",
                    () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(DisplayEntity::new, DISPLAY.get()).build(null));

    public static void init() {
        ScorchedGear.init();
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(ScorchedGear::onIncomingDamage);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(ScorchedGear::onPlayerTick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(ScorchedGear::onDeath);
    }

    /** The display: her in miniature on a charred pedestal, the match burning; touch it and it crackles. */
    public static class Display extends net.minecraft.world.level.block.HorizontalDirectionalBlock implements net.minecraft.world.level.block.EntityBlock {
        static final com.mojang.serialization.MapCodec<Display> CODEC = simpleCodec(Display::new);
        static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 12, 12);

        Display(Properties p) {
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

        @Override
        public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext ctx) {
            return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }

        @Override
        public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new DisplayEntity(pos, state);
        }

        @Override
        protected net.minecraft.world.InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player p, net.minecraft.world.phys.BlockHitResult hit) {
            level.playSound(p, pos, com.slop.projectminecraft.registry.ModSounds.SCORCHED_DISPLAY.get(), net.minecraft.sounds.SoundSource.BLOCKS, 1.0f, 1.0f);
            if (level.isClientSide)
                for (int i = 0; i < 6; i++)
                    level.addParticle(ParticleTypes.SMALL_FLAME, pos.getX() + 0.35 + level.random.nextDouble() * 0.3, pos.getY() + 0.6 + level.random.nextDouble() * 0.3,
                            pos.getZ() + 0.35 + level.random.nextDouble() * 0.3, 0, 0.02, 0);
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    public static class DisplayEntity extends net.minecraft.world.level.block.entity.BlockEntity {
        public DisplayEntity(BlockPos pos, BlockState state) {
            super(DISPLAY_BE.get(), pos, state);
        }
    }
}
