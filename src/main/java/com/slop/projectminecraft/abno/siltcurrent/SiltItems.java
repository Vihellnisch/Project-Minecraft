package com.slop.projectminecraft.abno.siltcurrent;

import com.slop.projectminecraft.registry.ModItems;
import com.slop.projectminecraft.ruins.LCorpBlocks;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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

/**
 * The Siltcurrent's items: what it leaves (Siltcurrent Scales; an Abyssal Tube, rarely; and its Fluorescent Shards) and its
 * E.G.O, Blind Obsession, after Ishmael's: the anchor ({@link Anchor}), the captain's uniform (cap, coat, trousers) and the gift
 * (a fan of fluorescent tubes on the back). Its display egg too. The gear's workings: {@link BlindObsession}.
 */
public final class SiltItems {
    private SiltItems() {
    }

    static DeferredItem<Item> material(String id, Rarity rarity, String lore) {
        return ModItems.ITEMS.register(id, () -> new Item(new Item.Properties().rarity(rarity)) {
            @Override
            public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
                tip.add(Component.literal(lore).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
        });
    }

    public static final DeferredItem<Item> SCALE = material("siltcurrent_scale", Rarity.UNCOMMON, "Black and wet, a sheen of teal under it. It still smells of the deep.");
    public static final DeferredItem<Item> ABYSSAL_TUBE = material("abyssal_tube", Rarity.RARE, "One of its tubes, whole. Something still flickers inside the glass.");

    public static final DeferredHolder<net.minecraft.world.item.ArmorMaterial, net.minecraft.world.item.ArmorMaterial> SUIT_MATERIAL =
            com.slop.projectminecraft.abno.AbnoItems.MATERIALS.register("blind_obsession", () -> new net.minecraft.world.item.ArmorMaterial(
                    new java.util.EnumMap<>(java.util.Map.of(net.minecraft.world.item.ArmorItem.Type.HELMET, 3, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, 8,
                            net.minecraft.world.item.ArmorItem.Type.LEGGINGS, 6, net.minecraft.world.item.ArmorItem.Type.BOOTS, 3, net.minecraft.world.item.ArmorItem.Type.BODY, 8)),
                    15, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER, () -> net.minecraft.world.item.crafting.Ingredient.of(SCALE.get()),
                    List.of(new net.minecraft.world.item.ArmorMaterial.Layer(com.slop.projectminecraft.ProjectMinecraft.id("blind_obsession"))), 2.0f, 0.1f));

    static Item.Properties egoProps() {
        return new Item.Properties().stacksTo(1).rarity(Rarity.EPIC);
    }

    @SuppressWarnings("unchecked")
    static DeferredItem<Item> suit(String id, net.minecraft.world.item.ArmorItem.Type type) {
        return ModItems.ITEMS.register(id, () -> new net.minecraft.world.item.ArmorItem((net.minecraft.core.Holder<net.minecraft.world.item.ArmorMaterial>) (Object) SUIT_MATERIAL, type,
                egoProps().durability(type.getDurability(33))) {
            @Override
            public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
                tip.add(Component.literal("\"All hands, full speed toward where the lights flicker.\"").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
                tip.add(Component.literal("Each piece: -20% White, -15% Red, -10% Black; Pale untouched.").withStyle(ChatFormatting.GRAY));
                tip.add(Component.literal("Abyssal Pressure (the coat): wet (in water, in rain, in its flood), you hit harder and move faster.").withStyle(ChatFormatting.GRAY));
                tip.add(Component.literal("Born of the Deep (coat and trousers): under water you breathe, see, swim and mine as on land.").withStyle(ChatFormatting.GRAY));
                tip.add(Component.literal("At full Charge (the anchor), its teal trim lights up.").withStyle(ChatFormatting.AQUA));
                tip.add(Component.literal("Resonance (cap, coat, trousers, gift, the anchor in hand): [B] Ishmael's E.G.O: tubes burst out of every").withStyle(ChatFormatting.AQUA));
                tip.add(Component.literal(" enemy round you, then a heavy swing all about; small things' tubes shatter on it, bigger ones' break under").withStyle(ChatFormatting.AQUA));
                tip.add(Component.literal(" your blows; heading for the unbroken you're faster. Broken: it turns Fragile and weak; you get Haste and Strength.").withStyle(ChatFormatting.AQUA));
                tip.add(Component.literal(" Temeritous Voyage: at full Charge your allies near get Haste, Strength and Fluorescence.").withStyle(ChatFormatting.AQUA));
            }
        });
    }

    public static final DeferredItem<Item> CAP = suit("blind_obsession_cap", net.minecraft.world.item.ArmorItem.Type.HELMET);
    public static final DeferredItem<Item> COAT = suit("blind_obsession_coat", net.minecraft.world.item.ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<Item> TROUSERS = suit("blind_obsession_trousers", net.minecraft.world.item.ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<Anchor> ANCHOR = ModItems.ITEMS.register("blind_obsession", () -> new Anchor(egoProps().attributes(Anchor.attributes())));
    public static final DeferredItem<Item> GIFT = ModItems.ITEMS.register("blind_obsession_gift", () -> new Item(egoProps()) {
        @Override
        public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player p, net.minecraft.world.InteractionHand hand) {
            ItemStack stack = p.getItemInHand(hand);
            if (p instanceof net.minecraft.server.level.ServerPlayer sp) com.slop.projectminecraft.abno.GiftSlots.insert(sp, stack);
            return net.minecraft.world.InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.literal("Gift (back). A fan of fluorescent tubes, glowing on your back.").withStyle(ChatFormatting.LIGHT_PURPLE));
            tip.add(Component.literal("Breathing: you and your allies near you breathe under water (and in its flood).").withStyle(ChatFormatting.GRAY));
            tip.add(Component.literal("Brittle: a heavy blow shatters a tube instead of hurting you, its shards cutting what's near. They grow back.").withStyle(ChatFormatting.GRAY));
            tip.add(Component.literal("Lantern: they light the dark round you.").withStyle(ChatFormatting.GRAY));
        }
    });

    public static final List<DeferredItem<? extends Item>> GEAR = List.of(ANCHOR, CAP, COAT, TROUSERS, GIFT, SCALE, ABYSSAL_TUBE);

    public static boolean wearsGift(Player p) {
        return com.slop.projectminecraft.abno.GiftSlots.has(p, GIFT.get());
    }

    // ------------------------------------------------------------------ the display figure

    public static final DeferredBlock<Display> DISPLAY = LCorpBlocks.BLOCKS.register("siltcurrent_display", () -> new Display(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(1.0f).noOcclusion().lightLevel(s -> 5).sound(SoundType.STONE)));

    static {
        ModItems.ITEMS.register("siltcurrent_display", () -> new net.minecraft.world.item.BlockItem(DISPLAY.get(), new Item.Properties().rarity(Rarity.RARE)));
    }

    public static final DeferredHolder<net.minecraft.world.level.block.entity.BlockEntityType<?>, net.minecraft.world.level.block.entity.BlockEntityType<DisplayEntity>> DISPLAY_BE =
            com.slop.projectminecraft.abno.AbnoBlockEntities.TYPES.register("siltcurrent_display",
                    () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(DisplayEntity::new, DISPLAY.get()).build(null));

    public static void init() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(BlindObsession.class);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(BlindResonance.class);
    }

    /** The display egg: its egg in miniature, a block tall, glowing faintly. */
    public static class Display extends net.minecraft.world.level.block.HorizontalDirectionalBlock implements net.minecraft.world.level.block.EntityBlock {
        static final com.mojang.serialization.MapCodec<Display> CODEC = simpleCodec(Display::new);
        static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 15, 13);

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
            level.playSound(p, pos, net.minecraft.sounds.SoundEvents.AMBIENT_UNDERWATER_LOOP_ADDITIONS, net.minecraft.sounds.SoundSource.BLOCKS, 0.6f, 0.7f);
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    public static class DisplayEntity extends net.minecraft.world.level.block.entity.BlockEntity {
        public DisplayEntity(BlockPos pos, BlockState state) {
            super(DISPLAY_BE.get(), pos, state);
        }
    }
}
