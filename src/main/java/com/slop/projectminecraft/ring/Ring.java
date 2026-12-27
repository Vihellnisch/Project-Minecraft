package com.slop.projectminecraft.ring;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.registry.ModEntities;
import com.slop.projectminecraft.registry.ModItems;
import com.slop.projectminecraft.ruins.LCorpBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The Ring (the Ring update): Rufo, the Fauvist Students, the Corridor door; the Blood Brush, the canvas and easel, The Ring,
 * the Ring Suit; the museum's pieces. Models and art: tools/gen_ring_models.py, tools/gen_ring_items.py.
 */
public final class Ring {
    private Ring() {}

    // ------------------------------------------------------------------ entities

    public static final DeferredHolder<EntityType<?>, EntityType<Rufo>> RUFO = ModEntities.ENTITIES.register("rufo",
            () -> EntityType.Builder.of(Rufo::new, MobCategory.MONSTER).sized(0.7f, 2.25f).eyeHeight(1.9f)
                    .clientTrackingRange(12).updateInterval(1).build("rufo"));
    public static final DeferredHolder<EntityType<?>, EntityType<FauvistStudent>> STUDENT = ModEntities.ENTITIES.register("fauvist_student",
            () -> EntityType.Builder.of(FauvistStudent::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.62f)
                    .clientTrackingRange(10).build("fauvist_student"));
    public static final DeferredHolder<EntityType<?>, EntityType<CorridorDoor>> CORRIDOR_DOOR = ModEntities.ENTITIES.register("corridor_door",
            () -> EntityType.Builder.<CorridorDoor>of(CorridorDoor::new, MobCategory.MISC).sized(1.0f, 2.3f).clientTrackingRange(10)
                    .updateInterval(20).build("corridor_door"));

    // ------------------------------------------------------------------ items

    /** The Blood Brush (Ring Yi Sang's brush-staff): a long reach; it takes the blood of what it hits, to paint with (see {@link Blood}). */
    public static final DeferredItem<Item> BLOOD_BRUSH = ModItems.ITEMS.register("blood_brush", () -> new Item(new Item.Properties().stacksTo(1)
            .rarity(Rarity.UNCOMMON).durability(640).attributes(ItemAttributeModifiers.builder()
                    .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 4.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                    .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -2.2, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                    .add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(ProjectMinecraft.id("blood_brush_reach"), 1.0, AttributeModifier.Operation.ADD_VALUE),
                            EquipmentSlotGroup.MAINHAND)
                    .build())) {
        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            List<Blood.Paint> paints = Blood.paints(stack);
            if (paints.isEmpty()) tip.add(Component.translatable("item.projectminecraft.blood_brush.dry").withStyle(ChatFormatting.GRAY));
            else {
                int units = paints.stream().mapToInt(Blood.Paint::units).sum();
                tip.add(Component.translatable("item.projectminecraft.blood_brush.blood", paints.size(), units).withStyle(ChatFormatting.RED));
            }
            com.slop.projectminecraft.finger.Fingers.how(tip, "blood_brush.paint");
            com.slop.projectminecraft.finger.Fingers.how(tip, "blood_brush.how");
            com.slop.projectminecraft.finger.Fingers.note(tip, "blood_brush.marks");
            tip.add(Component.translatable("item.projectminecraft.blood_brush.desc").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
    });

    /** The Ring: a silver band of 1 to 3 coils (Student, Docent, Maestro). */
    public static final DeferredItem<Item> THE_RING = ModItems.ITEMS.register("the_ring", () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)) {
        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.translatable("item.projectminecraft.the_ring.rank" + coils(stack)).withStyle(ChatFormatting.GOLD));
            CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
            if (cd != null && cd.copyTag().getBoolean("cracked"))
                tip.add(Component.translatable("item.projectminecraft.the_ring.cracked").withStyle(ChatFormatting.DARK_RED));
            com.slop.projectminecraft.finger.Fingers.how(tip, "the_ring.door");
            com.slop.projectminecraft.finger.Fingers.how(tip, "the_ring.worn");
            com.slop.projectminecraft.finger.Fingers.worth(tip, "the_ring.worth", String.valueOf(Membership.BRUSH_PER_COIL * coils(stack)));
            com.slop.projectminecraft.finger.Fingers.lore(tip, "the_ring.desc");
        }

        @Override
        public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext ctx) {
            return Corridor.useOn(ctx, false);
        }
    });

    /** A Ring's coils, 1 to 3 (custom data "coils"). */
    public static int coils(ItemStack stack) {
        CustomData d = stack.get(DataComponents.CUSTOM_DATA);
        int c = d == null ? 1 : d.copyTag().getInt("coils");
        return Math.max(1, Math.min(3, c));
    }

    public static ItemStack ring(int coils) {
        ItemStack s = new ItemStack(THE_RING.get());
        CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.putInt("coils", coils));
        return s;
    }

    /** One entry into the Corridor (a B+ critique's reward). */
    public static final DeferredItem<Item> CORRIDOR_PASS = ModItems.ITEMS.register("corridor_pass", () -> new Item(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)) {
        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.translatable("item.projectminecraft.corridor_pass.how").withStyle(ChatFormatting.GRAY));
            tip.add(Component.translatable("item.projectminecraft.corridor_pass.desc").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }

        @Override
        public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext ctx) {
            return Corridor.useOn(ctx, true);
        }
    });
    /** A Gallery Invitation: break the seal and Rufo comes to you ({@link RufoHunt}). Rufo leaves a few; Students drop one rarely. */
    public static final DeferredItem<Item> GALLERY_INVITATION = ModItems.ITEMS.register("gallery_invitation", () -> new Item(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)) {
        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.translatable("item.projectminecraft.gallery_invitation.how").withStyle(ChatFormatting.GRAY));
            tip.add(Component.translatable("item.projectminecraft.gallery_invitation.desc").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }

        @Override
        public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player p,
                net.minecraft.world.InteractionHand hand) {
            ItemStack s = p.getItemInHand(hand);
            if (!(p instanceof net.minecraft.server.level.ServerPlayer sp)) return net.minecraft.world.InteractionResultHolder.success(s);
            String no = RufoHunt.refusal(sp);
            if (no != null) {
                sp.displayClientMessage(Component.translatable(no).withStyle(ChatFormatting.GRAY), true);
                return net.minecraft.world.InteractionResultHolder.fail(s);
            }
            RufoHunt.call(sp, RufoHunt.DELAY);
            level.playSound(null, sp.blockPosition(), com.slop.projectminecraft.registry.ModSounds.RING_SIGN.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1f, 1.2f);
            sp.sendSystemMessage(Component.translatable("msg.projectminecraft.ring.invite_sent").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC));
            s.consume(1, sp);
            sp.getCooldowns().addCooldown(this, 200);
            return net.minecraft.world.InteractionResultHolder.consume(s);
        }
    });
    /** A Ring Thread: the Students' (rarely) and Rufo's; for the Ring Identity. */
    public static final DeferredItem<Item> RING_THREAD = ModItems.ITEMS.register("ring_thread", () -> new com.slop.projectminecraft.finger.Fingers.FingerThread("ring_thread"));
    /** The Ring Fauvist Docent Identity: its card (Rufo leaves it), and Rufo's Claw, the bear arm itself as the ID's bound weapon. */
    public static final DeferredItem<Item> RING_CARD = ModItems.ITEMS.register("ring_card",
            () -> new com.slop.projectminecraft.identity.IdentityItems.Card(com.slop.projectminecraft.identity.Identity.RING));
    public static final DeferredItem<Item> RUFO_CLAW = ModItems.ITEMS.register("rufo_claw",
            () -> new com.slop.projectminecraft.identity.IdentityItems.Bound(com.slop.projectminecraft.identity.Identity.RING, 4, -1.6f));

    public static final DeferredItem<Item> RUFO_SPAWN_EGG = ModItems.ITEMS.register("rufo_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(RUFO, 0xE6E4E0, 0x26365E, new Item.Properties()));
    public static final DeferredItem<Item> STUDENT_SPAWN_EGG = ModItems.ITEMS.register("fauvist_student_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(STUDENT, 0xE6E4E0, 0x5C3A1E, new Item.Properties()));

    // ------------------------------------------------------------------ the Ring Suit

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> SUIT_MATERIAL = com.slop.projectminecraft.abno.AbnoItems.MATERIALS.register("ring_suit",
            () -> new ArmorMaterial(new EnumMap<>(Map.of(ArmorItem.Type.HELMET, 2, ArmorItem.Type.CHESTPLATE, 6, ArmorItem.Type.LEGGINGS, 5,
                    ArmorItem.Type.BOOTS, 2, ArmorItem.Type.BODY, 6)), 16, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(Items.WHITE_WOOL),
                    List.of(new ArmorMaterial.Layer(ProjectMinecraft.id("ring_suit"))), 1.0f, 0.0f));

    @SuppressWarnings("unchecked")
    static DeferredItem<ArmorItem> suit(String id, ArmorItem.Type type) {
        return ModItems.ITEMS.register(id, () -> new ArmorItem((Holder<ArmorMaterial>) (Object) SUIT_MATERIAL, type,
                new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).durability(type.getDurability(22))) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
                tip.add(Component.translatable("item.projectminecraft.ring_suit.desc").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
        });
    }

    public static final DeferredItem<ArmorItem> JACKET = suit("ring_jacket", ArmorItem.Type.CHESTPLATE),
            TROUSERS = suit("ring_trousers", ArmorItem.Type.LEGGINGS),
            SHOES = suit("ring_shoes", ArmorItem.Type.BOOTS);

    public static List<DeferredItem<ArmorItem>> suitPieces() {
        return List.of(JACKET, TROUSERS, SHOES);
    }

    // ------------------------------------------------------------------ blocks

    /** A prop turned to face whoever placed it (or, hung on a wall, out from it), with its own outline. */
    public static class Prop extends HorizontalDirectionalBlock {
        static final com.mojang.serialization.MapCodec<Prop> CODEC = simpleCodec(p -> new Prop(p, Block.box(0, 0, 0, 16, 16, 16), false));
        final VoxelShape shape;
        final boolean wall;

        Prop(Properties p, VoxelShape shape, boolean wall) {
            super(p);
            this.shape = shape;
            this.wall = wall;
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
            Direction d = wall && ctx.getClickedFace().getAxis().isHorizontal() ? ctx.getClickedFace() : ctx.getHorizontalDirection().getOpposite();
            return defaultBlockState().setValue(FACING, d);
        }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            if (!wall) return shape;
            return switch (s.getValue(FACING)) {     // (thin, against the wall behind it)
                case SOUTH -> Block.box(0, 0, 0, 16, 16, 2);
                case NORTH -> Block.box(0, 0, 14, 16, 16, 16);
                case EAST -> Block.box(0, 0, 0, 2, 16, 16);
                default -> Block.box(14, 0, 0, 16, 16, 16);
            };
        }
    }

    /** A painting of the museum's (2 x 2 blocks, hung up and to the right of where it's placed): ART picks which. */
    public static class Art extends Prop {
        public static final IntegerProperty ART = IntegerProperty.create("art", 0, 3);

        Art(Properties p) {
            super(p, null, true);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ART, 0));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FACING, ART);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return super.getStateForPlacement(ctx).setValue(ART, ctx.getLevel().random.nextInt(4));
        }
    }

    static BlockBehaviour.Properties props(MapColor c, SoundType s) {
        return BlockBehaviour.Properties.of().mapColor(c).strength(1.0f).noOcclusion().sound(s);
    }

    static DeferredBlock<Block> prop(String id, VoxelShape shape, boolean wall, MapColor c, SoundType s) {
        DeferredBlock<Block> b = LCorpBlocks.BLOCKS.register(id, () -> new Prop(props(c, s), shape, wall));
        ModItems.ITEMS.register(id, () -> new BlockItem(b.get(), new Item.Properties()));
        return b;
    }

    /** The easel and the wall canvas (painted on; see {@link CanvasBlock}). */
    public static final DeferredBlock<Block> EASEL = LCorpBlocks.BLOCKS.register("ring_easel",
            () -> new CanvasBlock(props(MapColor.WOOD, SoundType.WOOD), Block.box(1, 0, 3, 15, 16, 13), false)),
            CANVAS = LCorpBlocks.BLOCKS.register("blood_canvas", () -> new CanvasBlock(props(MapColor.WOOL, SoundType.WOOL), null, true));

    static {
        ModItems.ITEMS.register("ring_easel", () -> new BlockItem(EASEL.get(), new Item.Properties()));
    }

    public static final DeferredItem<Item> CANVAS_ITEM = ModItems.ITEMS.register("blood_canvas",
            () -> new CanvasBlock.CanvasItem(CANVAS.get(), CanvasBlock.itemProps()));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<net.minecraft.world.level.block.entity.BlockEntityType<?>, net.minecraft.world.level.block.entity.BlockEntityType<CanvasBlockEntity>> CANVAS_BE =
            com.slop.projectminecraft.abno.AbnoBlockEntities.TYPES.register("ring_canvas", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder
                    .of(CanvasBlockEntity::new, CANVAS.get(), EASEL.get()).build(null));

    public static final DeferredBlock<Block> PLINTH = prop("museum_plinth", Block.box(1, 0, 1, 15, 16, 15), false, MapColor.QUARTZ, SoundType.STONE),
            BONES = prop("museum_bones", Block.box(3, 0, 3, 13, 16, 13), false, MapColor.COLOR_RED, SoundType.BONE_BLOCK),
            HEADS = prop("museum_heads", Block.box(3, 0, 3, 13, 16, 13), false, MapColor.COLOR_GREEN, SoundType.BONE_BLOCK);
    public static final DeferredBlock<Block> ART = LCorpBlocks.BLOCKS.register("museum_art", () -> new Art(props(MapColor.GOLD, SoundType.WOOD)));

    static {
        ModItems.ITEMS.register("museum_art", () -> new BlockItem(ART.get(), new Item.Properties()));
    }

    public static List<DeferredBlock<Block>> blocks() {
        return List.of(EASEL, CANVAS, PLINTH, BONES, HEADS, ART);
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(RUFO.get(), Rufo.createAttributes().build());
            e.put(STUDENT.get(), FauvistStudent.createAttributes().build());
        });
        modBus.addListener(RingNet::register);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Blood::onHurt);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Blood::onDeath);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(RufoHunt::onLevelTick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(RingEffects::onHurt);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(RingEffects::onExpired);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Membership::onHurt);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Critique::onLevelTick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(RingSpawns::onLevelTick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Corridor::onLevelTick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Corridor::onBreak);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Corridor::onPlace);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Corridor::onDetonate);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Corridor::onDrops);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Corridor::onRespawn);
    }
}
