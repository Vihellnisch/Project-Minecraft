package com.slop.projectminecraft.pinky;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.registry.ModEntities;
import com.slop.projectminecraft.registry.ModItems;
import com.slop.projectminecraft.registry.ModSounds;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import org.joml.Vector3f;

/**
 * The Pinky (the Pinky update): Jia Qiu, the Tiangang Star, hiding as a village teacher; the Mao Branch hares that shadow whoever
 * emptied the Tiantui seat (finished Lei Heng), and the orders they carry. Models and art: tools/gen_pinky_models.py.
 */
public final class Pinky {
    private Pinky() {}

    // ------------------------------------------------------------------ entities

    public static final DeferredHolder<EntityType<?>, EntityType<MaoHare>> MAO_HARE = ModEntities.ENTITIES.register("mao_hare",
            () -> EntityType.Builder.of(MaoHare::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(10).build("mao_hare"));
    public static final DeferredHolder<EntityType<?>, EntityType<JiaQiuScholar>> SCHOLAR = ModEntities.ENTITIES.register("jia_qiu_scholar",
            () -> EntityType.Builder.of(JiaQiuScholar::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(10)
                    .build("jia_qiu_scholar"));
    public static final DeferredHolder<EntityType<?>, EntityType<JiaQiu>> JIA_QIU = ModEntities.ENTITIES.register("jia_qiu",
            () -> EntityType.Builder.of(JiaQiu::new, MobCategory.MONSTER).sized(0.66f, 2.15f).eyeHeight(1.8f).clientTrackingRange(12).fireImmune()
                    .build("jia_qiu"));
    public static final DeferredHolder<EntityType<?>, EntityType<Zilu>> ZILU = ModEntities.ENTITIES.register("zilu",
            () -> EntityType.Builder.of(Zilu::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(10).build("zilu"));

    /** The Lord's Adepts, all four (Adept.KIND). */
    public static final DeferredHolder<EntityType<?>, EntityType<Adept>> ADEPT = ModEntities.ENTITIES.register("heishou_adept",
            () -> EntityType.Builder.of(Adept::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(10).updateInterval(1)
                    .build("heishou_adept"));

    // ------------------------------------------------------------------ items

    static final DustParticleOptions TRAIL = new DustParticleOptions(new Vector3f(0.95f, 0.8f, 0.2f), 1.0f);

    /** Mao Orders: the sealed note a beaten pack leaves. It names the village where the new teacher lives, and points the way. */
    public static final DeferredItem<Item> MAO_ORDERS = ModItems.ITEMS.register("mao_orders", () -> new Item(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)) {
        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            CompoundTag t = tag(stack);
            if (t.contains("x"))
                tip.add(Component.translatable("item.projectminecraft.mao_orders.where", t.getInt("x"), t.getInt("z")).withStyle(ChatFormatting.GOLD));
            tip.add(Component.translatable("item.projectminecraft.mao_orders.how").withStyle(ChatFormatting.GRAY));
            tip.add(Component.translatable("item.projectminecraft.mao_orders.desc").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack s = p.getItemInHand(hand);
            if (!(p instanceof ServerPlayer sp)) return InteractionResultHolder.success(s);
            CompoundTag t = tag(s);
            BlockPos v;
            if (t.contains("x")) v = new BlockPos(t.getInt("x"), 64, t.getInt("z"));
            else {
                v = Residence.ensure(sp.serverLevel(), sp.blockPosition());
                CustomData.update(DataComponents.CUSTOM_DATA, s, d -> {
                    d.putInt("x", v.getX());
                    d.putInt("z", v.getZ());
                });
            }
            if (!t.getBoolean("read")) {
                CustomData.update(DataComponents.CUSTOM_DATA, s, d -> d.putBoolean("read", true));
                PinkyData.addOrders(sp);
            }
            point(sp, v);
            sp.getCooldowns().addCooldown(this, 40);
            return InteractionResultHolder.consume(s);
        }
    });

    static CompoundTag tag(ItemStack s) {
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        return d == null ? new CompoundTag() : d.copyTag();
    }

    /** Orders naming the village at {@code v}. */
    public static ItemStack orders(BlockPos v) {
        ItemStack s = new ItemStack(MAO_ORDERS.get());
        CustomData.update(DataComponents.CUSTOM_DATA, s, d -> {
            d.putInt("x", v.getX());
            d.putInt("z", v.getZ());
        });
        return s;
    }

    /** Which way and how far (over the hotbar), and a trail of gold motes along the way. */
    static void point(ServerPlayer sp, BlockPos v) {
        double dx = v.getX() + 0.5 - sp.getX(), dz = v.getZ() + 0.5 - sp.getZ(), dist = Math.sqrt(dx * dx + dz * dz);
        if (dist < Residence.NEAR) {
            sp.displayClientMessage(Component.translatable("msg.projectminecraft.pinky.orders.here").withStyle(ChatFormatting.GOLD), true);
        } else {
            int dir = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 45.0), 8);
            sp.displayClientMessage(Component.translatable("msg.projectminecraft.pinky.orders.point",
                    Component.translatable("msg.projectminecraft.pinky.dir." + dir), (int) dist).withStyle(ChatFormatting.GOLD), true);
            Vec3 d = new Vec3(dx, 0, dz).normalize();
            ServerLevel sl = sp.serverLevel();
            for (int i = 2; i <= 14; i++)
                sl.sendParticles(sp, TRAIL, false, sp.getX() + d.x * i, sp.getEyeY() - 0.3, sp.getZ() + d.z * i, 2, 0.05, 0.05, 0.05, 0);
        }
        sp.level().playSound(null, sp.blockPosition(), ModSounds.PINKY_PAGE.get(), SoundSource.PLAYERS, 1f, 0.9f);
    }

    public static final DeferredItem<Item> MAO_HARE_SPAWN_EGG = ModItems.ITEMS.register("mao_hare_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(MAO_HARE, 0x1A1A1E, 0xD8C030, new Item.Properties()));
    public static final DeferredItem<Item> SCHOLAR_SPAWN_EGG = ModItems.ITEMS.register("jia_qiu_scholar_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(SCHOLAR, 0x16161C, 0xB42020, new Item.Properties()));
    public static final DeferredItem<Item> JIA_QIU_SPAWN_EGG = ModItems.ITEMS.register("jia_qiu_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(JIA_QIU, 0x121216, 0xD8322E, new Item.Properties()));
    public static final DeferredItem<Item> ZILU_SPAWN_EGG = ModItems.ITEMS.register("zilu_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ZILU, 0x1A1A1E, 0xE8C24A, new Item.Properties()));

    /** His staff, and the Jin Gang Bolus: what he leaves the first one he yields to (what they do: their own part of the update). */
    /** A Pinky Thread (Jia Qiu's yield; the Mirror's Thread runs), for the Pinky's Identity: its card, and the Lord's wrapped guandao. */
    public static final DeferredItem<Item> PINKY_THREAD = ModItems.ITEMS.register("pinky_thread", () -> new com.slop.projectminecraft.finger.Fingers.FingerThread("pinky_thread"));
    public static final DeferredItem<Item> PINKY_CARD = ModItems.ITEMS.register("pinky_card",
            () -> new com.slop.projectminecraft.identity.IdentityItems.Card(com.slop.projectminecraft.identity.Identity.PINKY));
    public static final DeferredItem<Item> LORD_GUANDAO = ModItems.ITEMS.register("lord_guandao",
            () -> new com.slop.projectminecraft.identity.IdentityItems.Bound(com.slop.projectminecraft.identity.Identity.PINKY, 4, -1.6f));
    public static final DeferredItem<Item> TIANGANG_STAFF = ModItems.ITEMS.register("tiangang_staff", TiangangStaff::new);
    public static final DeferredItem<Item> JIN_GANG_BOLUS = ModItems.ITEMS.register("jin_gang_bolus", JinGang.Bolus::new);
    /** What's left once it's eaten: shows how the bolus in them has grown. */
    public static final DeferredItem<Item> JIN_GANG_CASE = ModItems.ITEMS.register("jin_gang_case", JinGang.Case::new);

    /** An Unanswered Question: break the slip and Jia Qiu comes to hear the rest of your answer (the rematch). */
    public static final DeferredItem<Item> UNANSWERED_QUESTION = ModItems.ITEMS.register("unanswered_question",
            () -> new Item(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)) {
        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.translatable("item.projectminecraft.unanswered_question.how").withStyle(ChatFormatting.GRAY));
            tip.add(Component.translatable("item.projectminecraft.unanswered_question.desc").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack s = p.getItemInHand(hand);
            if (!(p instanceof ServerPlayer sp)) return InteractionResultHolder.success(s);
            if (call(sp.serverLevel(), sp) == null) return InteractionResultHolder.fail(s);
            if (!sp.getAbilities().instabuild) s.shrink(1);
            sp.getCooldowns().addCooldown(this, 100);
            return InteractionResultHolder.consume(s);
        }
    });

    /** Somewhere for him to stand that they can see: a dozen blocks ahead, or nearer, or to a side. Null if there's nowhere. */
    @javax.annotation.Nullable
    private static Vec3 spot(ServerLevel sl, ServerPlayer p, JiaQiu q, Vec3 f) {
        for (int far = 12; far >= 4; far -= 2)
            for (int turn = 0; turn <= 180; turn += 30)
                for (int side = -1; side <= 1; side += 2) {
                    Vec3 c = p.position().add(f.yRot((float) Math.toRadians(turn * side)).scale(far));
                    if (!sl.isLoaded(BlockPos.containing(c))) continue;
                    for (int dy = 5; dy >= -6; dy--) {
                        BlockPos b = BlockPos.containing(c.x, p.getY() + dy, c.z);
                        var under = sl.getBlockState(b.below()).getCollisionShape(sl, b.below());
                        if (under.isEmpty()) continue;
                        Vec3 at = new Vec3(c.x, b.getY() - 1 + under.max(net.minecraft.core.Direction.Axis.Y), c.z);
                        var box = q.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(at);
                        if (!sl.noCollision(q, box) || sl.containsAnyLiquid(box)) continue;
                        if (sl.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(), at.add(0, 1.6, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                                net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType() == net.minecraft.world.phys.HitResult.Type.MISS) return at;
                    }
                }
        return null;
    }

    /** He comes to them out of the smoke, a dozen blocks off, and the Question starts again. Null if he's already about, or there's no room for him. */
    public static JiaQiu call(ServerLevel sl, ServerPlayer p) {
        if (!sl.getEntitiesOfClass(JiaQiu.class, p.getBoundingBox().inflate(64)).isEmpty()) {
            p.displayClientMessage(Component.translatable("msg.projectminecraft.pinky.already").withStyle(ChatFormatting.RED), true);
            return null;
        }
        JiaQiu q = JIA_QIU.get().create(sl);
        if (q == null) return null;
        Vec3 f = p.getLookAngle().multiply(1, 0, 1);
        if (f.lengthSqr() < 1e-4) f = new Vec3(0, 0, 1);
        f = f.normalize();
        Vec3 at = spot(sl, p, q, f);
        if (at == null) {
            p.displayClientMessage(Component.translatable("msg.projectminecraft.pinky.no_room").withStyle(ChatFormatting.RED), true);
            return null;
        }
        q.moveTo(at.x, at.y, at.z, JiaQiu.yawOf(p.position().subtract(at)), 0);
        q.hunt = true;
        sl.addFreshEntity(q);
        sl.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, q.getX(), q.getY() + 1, q.getZ(), 30, 0.4, 0.9, 0.4, 0.03);
        sl.playSound(null, p.blockPosition(), ModSounds.PINKY_SLIP.get(), SoundSource.PLAYERS, 1.1f, 1f);
        q.challenge(p);
        ProjectMinecraft.LOGGER.info("Pinky: {} calls Jia Qiu with an Unanswered Question", p.getName().getString());
        return q;
    }

    /** A hare cut down by someone he's yielded to sometimes carries a slip. */
    static void slipFrom(ServerLevel sl, MaoHare h, net.minecraft.world.damagesource.DamageSource src) {
        if (src.getEntity() instanceof ServerPlayer p && PinkyData.beaten(p) && sl.random.nextFloat() < 0.05f) {
            ItemEntity it = new ItemEntity(sl, h.getX(), h.getY() + 0.5, h.getZ(), new ItemStack(UNANSWERED_QUESTION.get()));
            it.setDefaultPickUpDelay();
            sl.addFreshEntity(it);
        }
    }

    // ------------------------------------------------------------------ the challenge

    /** They challenged him for the Tiantui seat: the disguise is off, and the teacher is Jia Qiu, staff in hand. */
    static void challenged(ServerLevel sl, JiaQiuScholar s, ServerPlayer by) {
        ProjectMinecraft.LOGGER.info("Pinky: {} challenges Jia Qiu for the Tiantui seat", by.getName().getString());
        com.slop.projectminecraft.finger.FingerAdvancements.grant(by, "pinky/challenge");
        for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, s.getBoundingBox().inflate(32)))
            p.displayClientMessage(Component.translatable("msg.projectminecraft.pinky.revealed").withStyle(ChatFormatting.RED), true);
        JiaQiu q = JIA_QIU.get().create(sl);
        if (q == null) return;
        q.moveTo(s.getX(), s.getY(), s.getZ(), s.getYRot(), 0);
        q.setYHeadRot(s.getYHeadRot());
        sl.addFreshEntity(q);
        s.discard();
        q.challenge(by);
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(MAO_HARE.get(), MaoHare.createAttributes().build());
            e.put(SCHOLAR.get(), JiaQiuScholar.createAttributes().build());
            e.put(JIA_QIU.get(), JiaQiu.createAttributes().build());
            e.put(ZILU.get(), Zilu.createAttributes().build());
            e.put(ADEPT.get(), Adept.createAttributes().build());
        });
        modBus.addListener(PinkyNet::register);
        PinkyData.ATTACHMENTS.register(modBus);
        PinkyEffects.EFFECTS.register(modBus);
        NeoForge.EVENT_BUS.addListener(PinkyData::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(PinkyEffects::onHurt);
        NeoForge.EVENT_BUS.addListener(TiangangStaff::onAttack);
        NeoForge.EVENT_BUS.addListener(TiangangStaff::onHurt);
        NeoForge.EVENT_BUS.addListener(JinGang::onHurt);
        NeoForge.EVENT_BUS.addListener(JinGang::onDamaged);
        NeoForge.EVENT_BUS.addListener(JinGang::onTick);
        NeoForge.EVENT_BUS.addListener(JinGang::onRespawn);
        NeoForge.EVENT_BUS.addListener(JinGang::onLevels);
        NeoForge.EVENT_BUS.addListener(JinGang::onEnchanted);
        NeoForge.EVENT_BUS.addListener(JinGang::onBrewed);
        NeoForge.EVENT_BUS.addListener(JinGang::onUseItem);
        NeoForge.EVENT_BUS.addListener(JinGang::onInteract);
        NeoForge.EVENT_BUS.addListener(JinGang::onConverted);
        NeoForge.EVENT_BUS.addListener(JinGang::onBred);
        NeoForge.EVENT_BUS.addListener(JinGang::onEffect);
        NeoForge.EVENT_BUS.addListener(JinGang::onDeath);
        NeoForge.EVENT_BUS.addListener(PinkyEffects::onExpired);
        NeoForge.EVENT_BUS.addListener(PinkySpawns::onLevelTick);
        NeoForge.EVENT_BUS.addListener(Residence::onLevelTick);
    }
}
