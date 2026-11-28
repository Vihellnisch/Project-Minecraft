package com.slop.projectminecraft.abno.mountain;

import com.slop.projectminecraft.registry.ModItems;
import com.slop.projectminecraft.ruins.LCorpBlocks;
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

import java.util.List;

/**
 * The Mountain of Smiling Bodies' items: what it leaves (Melted Faces; a Sorrowful Smile, rarely) and its E.G.O, Smile, as LobCorp
 * has it: the hammer (a long iron haft, a ball of fused bodies on the end whose mouth opens to devour what it hits), the suit (a
 * heavy black coat studded with familiar faces) and the gift (a white melted face over one eye). Its display figure too.
 */
public final class MountainItems {
    private MountainItems() {
    }

    static DeferredItem<Item> material(String id, Rarity rarity, String lore) {
        return ModItems.ITEMS.register(id, () -> new Item(new Item.Properties().rarity(rarity)) {
            @Override
            public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
                tip.add(Component.literal(lore).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
        });
    }

    public static final DeferredItem<Item> MELTED_FACE = material("melted_face", Rarity.UNCOMMON, "Unfamiliar, yet sorrowful. It still smiles.");
    public static final DeferredItem<Item> SORROWFUL_SMILE = material("sorrowful_smile", Rarity.RARE, "The laughter of those who cannot be seen here.");

    public static final DeferredHolder<net.minecraft.world.item.ArmorMaterial, net.minecraft.world.item.ArmorMaterial> SUIT_MATERIAL =
            com.slop.projectminecraft.abno.AbnoItems.MATERIALS.register("smile", () -> new net.minecraft.world.item.ArmorMaterial(
                    new java.util.EnumMap<>(java.util.Map.of(net.minecraft.world.item.ArmorItem.Type.HELMET, 3, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, 8,
                            net.minecraft.world.item.ArmorItem.Type.LEGGINGS, 6, net.minecraft.world.item.ArmorItem.Type.BOOTS, 3, net.minecraft.world.item.ArmorItem.Type.BODY, 8)),
                    15, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER, () -> net.minecraft.world.item.crafting.Ingredient.of(MELTED_FACE.get()),
                    List.of(new net.minecraft.world.item.ArmorMaterial.Layer(com.slop.projectminecraft.ProjectMinecraft.id("smile"))), 2.0f, 0.1f));

    static Item.Properties egoProps() {
        return new Item.Properties().stacksTo(1).rarity(Rarity.EPIC);
    }

    @SuppressWarnings("unchecked")
    static DeferredItem<Item> suit(String id, net.minecraft.world.item.ArmorItem.Type type) {
        return ModItems.ITEMS.register(id, () -> new net.minecraft.world.item.ArmorItem((net.minecraft.core.Holder<net.minecraft.world.item.ArmorMaterial>) (Object) SUIT_MATERIAL, type,
                egoProps().durability(type.getDurability(33))) {
            @Override
            public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
                tip.add(Component.literal("The dead will protect the wearer. Rarely, a painful moan can be heard.").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
                tip.add(Component.literal("Each piece: -40% Black, -25% Red and White; Pale untouched.").withStyle(ChatFormatting.GRAY));
                tip.add(Component.literal("Wearing the coat: walking over remains consumes them and heals 10% of your health.").withStyle(ChatFormatting.GRAY));
                tip.add(Component.literal("Resonance (suit, trousers, gift): every 3 corpses consumed, you grow a stage (up to 3): +2 hearts, +1.5 damage, +6% speed").withStyle(ChatFormatting.AQUA));
                tip.add(Component.literal(" for the day. Smile eats what it kills. Stage 2: [B] Horrid Screech. Stage 3: use Smile, Putrid Vomit.").withStyle(ChatFormatting.AQUA));
                tip.add(Component.literal(" At stage 2 or 3, a lethal blow takes a stage instead, at half health.").withStyle(ChatFormatting.AQUA));
            }

            /** The coat shows the faces that have woken on it (its resonance stage). */
            @Override
            public net.minecraft.resources.ResourceLocation getArmorTexture(ItemStack stack, net.minecraft.world.entity.Entity entity, net.minecraft.world.entity.EquipmentSlot slot,
                                                                            net.minecraft.world.item.ArmorMaterial.Layer layer, boolean inner) {
                int st = type == net.minecraft.world.item.ArmorItem.Type.CHESTPLATE ? SmileResonance.coatStage(stack) : 0;
                return st > 0 ? com.slop.projectminecraft.ProjectMinecraft.id("textures/models/armor/smile_layer_1_stage" + st + ".png") : null;
            }
        });
    }

    public static final DeferredItem<Item> COAT = suit("smile_coat", net.minecraft.world.item.ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<Item> TROUSERS = suit("smile_trousers", net.minecraft.world.item.ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<SmileWeapon> WEAPON = ModItems.ITEMS.register("smile_weapon", () -> new SmileWeapon(egoProps()));
    public static final DeferredItem<Item> GIFT = ModItems.ITEMS.register("smile_gift", () -> new Item(egoProps()) {
        @Override
        public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player p, net.minecraft.world.InteractionHand hand) {
            ItemStack stack = p.getItemInHand(hand);
            if (p instanceof net.minecraft.server.level.ServerPlayer sp) com.slop.projectminecraft.abno.GiftSlots.insert(sp, stack);
            return net.minecraft.world.InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.literal("Gift (eye). A white melted face, worn over one eye.").withStyle(ChatFormatting.LIGHT_PURPLE));
            tip.add(Component.literal("Worn: +2 hearts; now and then, a little nourishment.").withStyle(ChatFormatting.GRAY));
        }
    });

    public static final List<DeferredItem<? extends Item>> GEAR = List.of(WEAPON, COAT, TROUSERS, GIFT, MELTED_FACE, SORROWFUL_SMILE);

    public static boolean wearsGift(Player p) {
        return com.slop.projectminecraft.abno.GiftSlots.has(p, GIFT.get());
    }

    // ------------------------------------------------------------------ the display figure

    public static final DeferredBlock<Display> DISPLAY = LCorpBlocks.BLOCKS.register("mountain_display", () -> new Display(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.0f).noOcclusion().sound(SoundType.STONE)));

    static {
        ModItems.ITEMS.register("mountain_display", () -> new net.minecraft.world.item.BlockItem(DISPLAY.get(), new Item.Properties().rarity(Rarity.RARE)));
    }

    public static final DeferredHolder<net.minecraft.world.level.block.entity.BlockEntityType<?>, net.minecraft.world.level.block.entity.BlockEntityType<DisplayEntity>> DISPLAY_BE =
            com.slop.projectminecraft.abno.AbnoBlockEntities.TYPES.register("mountain_display",
                    () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(DisplayEntity::new, DISPLAY.get()).build(null));

    public static void init() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(MountainGear::onIncomingDamage);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(MountainGear::onPlayerTick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(MountainGear::onDeath);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, SmileResonance::onWearerDeath);
    }

    /** The display: it in miniature, curled up on a bloody pedestal; touch it and it murmurs. */
    public static class Display extends net.minecraft.world.level.block.HorizontalDirectionalBlock implements net.minecraft.world.level.block.EntityBlock {
        static final com.mojang.serialization.MapCodec<Display> CODEC = simpleCodec(Display::new);
        static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 10, 13);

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
            level.playSound(p, pos, com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_MURMUR.get(), net.minecraft.sounds.SoundSource.BLOCKS, 0.5f, 1.5f);
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    public static class DisplayEntity extends net.minecraft.world.level.block.entity.BlockEntity {
        public DisplayEntity(BlockPos pos, BlockState state) {
            super(DISPLAY_BE.get(), pos, state);
        }
    }
}
