package com.slop.projectminecraft.thumb;

import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.toad.ToadEffects;
import com.slop.projectminecraft.registry.ModDamageTypes;
import com.slop.projectminecraft.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Thumb's gear for players (drops from the Soldati; the suit also crafts from crimson wool, gold and a Thumb Badge):
 * <ul>
 * <li><b>Soldato's Rifle</b>: a long reach, and every stab adds Tremor 2 (Concussive Stab). Right-click: the propellant goes off
 * behind you and you drive forward bayonet first; the first thing in your way takes the hit and Burn (Propulsion Slice; 6 s).
 * Your rank badge adds its bonus to its blows ({@link Respect#rankBonus}).</li>
 * <li><b>The Thumb suit</b>: the Soldati's fedora, jacket with the cape coat, trousers and shoes (client ThumbSuitModel). The
 * full set takes 30% less from Burn and Tremor Bursts, as a Capo does.</li>
 * </ul>
 */
public final class ThumbGear {
    private ThumbGear() {}

    public static void init() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(ThumbGear.class);
    }

    // ------------------------------------------------------------------ the rifle

    public static class SoldatoRifle extends Item {
        public static final int LUNGE_COOLDOWN = 120, DASH_TICKS = 9;
        public static final float BURN_POT = 2, LUNGE_MULT = 1.25f;

        public SoldatoRifle(Properties p) {
            super(p.attributes(ItemAttributeModifiers.builder()
                    .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, 6.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                    .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, -2.7, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                    .add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(ProjectMinecraft.id("soldato_rifle_reach"), 0.5, AttributeModifier.Operation.ADD_VALUE),
                            EquipmentSlotGroup.MAINHAND)
                    .build()).durability(520));
        }

        /** Concussive Stab: Tremor 2. */
        @Override
        public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity by) {
            ToadEffects.addTremor(target, 2);
            return true;
        }

        @Override
        public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity by) {
            stack.hurtAndBreak(1, by, EquipmentSlot.MAINHAND);
        }

        /** Propulsion Slice: a dash forward (the client moves its own player); the server watches the dash for a hit. */
        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack stack = p.getItemInHand(hand);
            if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
            Vec3 look = flat(p);
            if (level.isClientSide) {
                p.setDeltaMovement(look.scale(1.45).add(0, p.onGround() ? 0.22 : 0.08, 0));
            } else {
                lunge(p);
                ServerLevel sl = (ServerLevel) level;
                sl.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.THUMB_BLAST.get(), SoundSource.PLAYERS, 1.1f, 1.1f);
                sl.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.THUMB_HISS.get(), SoundSource.PLAYERS, 0.5f, 1.3f);
                sl.sendParticles(ParticleTypes.POOF, p.getX() - look.x, p.getY() + 1, p.getZ() - look.z, 12, 0.2, 0.2, 0.2, 0.05);
                sl.sendParticles(ParticleTypes.FLAME, p.getX() - look.x, p.getY() + 1, p.getZ() - look.z, 8, 0.15, 0.15, 0.15, 0.04);
                stack.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
            }
            p.getCooldowns().addCooldown(this, LUNGE_COOLDOWN);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.translatable("item.projectminecraft.soldato_rifle.stab").withStyle(ChatFormatting.GRAY));
            tip.add(Component.translatable("item.projectminecraft.soldato_rifle.lunge").withStyle(ChatFormatting.GRAY));
            com.slop.projectminecraft.finger.Fingers.how(tip, "soldato_rifle.burn");
            com.slop.projectminecraft.finger.Fingers.worth(tip, "soldato_rifle.rank");
            com.slop.projectminecraft.finger.Fingers.lore(tip, "soldato_rifle.desc");
        }
    }

    /** Players mid Propulsion Slice (server): ticks of the dash left. */
    static final Map<UUID, Integer> DASHING = new HashMap<>();

    /** Where they face along the ground (straight up or down: their yaw). */
    static Vec3 flat(Player p) {
        Vec3 look = p.getLookAngle().multiply(1, 0, 1);
        return look.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, p.getYRot()) : look.normalize();
    }

    public static void clearStatics() {
        DASHING.clear();
    }

    @SubscribeEvent
    static void onLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) {
        DASHING.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onDimension(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent e) {
        DASHING.remove(e.getEntity().getUUID());
    }

    public static void lunge(Player p) {
        DASHING.put(p.getUUID(), SoldatoRifle.DASH_TICKS);
    }

    /** A weapon of the Thumb's: its blows get the wielder's rank bonus. */
    public static boolean thumbWeapon(ItemStack s) {
        return s.getItem() instanceof SoldatoRifle || s.is(com.slop.projectminecraft.registry.ModItems.TIANTUI_BLADE.get());
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post e) {
        Player p = e.getEntity();
        if (!(p.level() instanceof ServerLevel sl)) return;
        Integer left = DASHING.get(p.getUUID());
        if (left == null) return;
        if (left <= 0 || !p.isAlive() || !(p.getMainHandItem().getItem() instanceof SoldatoRifle)) {
            DASHING.remove(p.getUUID());
            return;
        }
        DASHING.put(p.getUUID(), left - 1);
        p.fallDistance = 0;
        Vec3 look = flat(p);
        sl.sendParticles(ParticleTypes.FLAME, p.getX() - look.x * 0.6, p.getY() + 1.0, p.getZ() - look.z * 0.6, 1, 0.05, 0.05, 0.05, 0.0);
        sl.sendParticles(ParticleTypes.SMOKE, p.getX() - look.x * 0.8, p.getY() + 1.0, p.getZ() - look.z * 0.8, 1, 0.05, 0.05, 0.05, 0.01);
        LivingEntity hit = null;
        double best = Double.MAX_VALUE;
        for (LivingEntity t : sl.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(0.9).expandTowards(look.scale(0.8)),
                t -> t != p && t.isAlive() && t.isPickable() && !p.isAlliedTo(t) && !(t instanceof net.minecraft.world.entity.decoration.ArmorStand))) {
            double d = t.distanceToSqr(p);
            if (d < best) {
                best = d;
                hit = t;
            }
        }
        if (hit == null) return;
        DASHING.remove(p.getUUID());
        float dmg = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * SoldatoRifle.LUNGE_MULT;
        hit.invulnerableTime = 0;
        if (hit.hurt(p.damageSources().playerAttack(p), dmg)) {
            ThumbEffects.burn(hit, (int) SoldatoRifle.BURN_POT, 3);
            hit.knockback(0.6, -look.x, -look.z);
            p.swing(InteractionHand.MAIN_HAND, true);
            sl.playSound(null, hit.getX(), hit.getY(), hit.getZ(), ModSounds.THUMB_STAB.get(), SoundSource.PLAYERS, 1f, 1.05f);
            sl.sendParticles(ParticleTypes.FLAME, hit.getX(), hit.getY() + hit.getBbHeight() * 0.6, hit.getZ(), 10, 0.25, 0.3, 0.25, 0.03);
            ProjectMinecraft.LOGGER.debug("Propulsion Slice lands on {} for {}", hit.getName().getString(), dmg);
        }
    }

    /** The rank bonus on the Thumb's weapons; the full suit's resistance to Burn and Tremor Bursts. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent e) {
        if (e.getSource().getEntity() instanceof Player p && e.getSource().getDirectEntity() == p && thumbWeapon(p.getMainHandItem()))
            e.setAmount(e.getAmount() * Respect.rankBonus(p));
        if ((fullSuit(e.getEntity()) || e.getEntity() instanceof Player pl && com.slop.projectminecraft.identity.ThumbKit.wearing(pl))
                && (e.getSource().is(ModDamageTypes.BURN) || ToadEffects.bursting()))
            e.setAmount(e.getAmount() * (1 - SUIT_RESIST));
    }

    // ------------------------------------------------------------------ the suit

    public static final float SUIT_RESIST = 0.3f;

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> SUIT_MATERIAL = com.slop.projectminecraft.abno.AbnoItems.MATERIALS.register("thumb_suit",
            () -> new ArmorMaterial(new EnumMap<>(Map.of(ArmorItem.Type.HELMET, 2, ArmorItem.Type.CHESTPLATE, 6, ArmorItem.Type.LEGGINGS, 5,
                    ArmorItem.Type.BOOTS, 2, ArmorItem.Type.BODY, 6)), 14, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(Items.RED_WOOL),
                    List.of(new ArmorMaterial.Layer(ProjectMinecraft.id("thumb_suit"))), 1.0f, 0.0f));

    @SuppressWarnings("unchecked")
    static DeferredItem<ArmorItem> suit(String id, ArmorItem.Type type) {
        return ModItems.ITEMS.register(id, () -> new ArmorItem((Holder<ArmorMaterial>) (Object) SUIT_MATERIAL, type,
                new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).durability(type.getDurability(22))) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
                tip.add(Component.translatable("item.projectminecraft.thumb_suit.set", (int) (SUIT_RESIST * 100)).withStyle(ChatFormatting.GOLD));
                com.slop.projectminecraft.finger.Fingers.lore(tip, "thumb_suit.desc");
            }
        });
    }

    public static final DeferredItem<ArmorItem> FEDORA = suit("thumb_fedora", ArmorItem.Type.HELMET),
            COAT = suit("thumb_coat", ArmorItem.Type.CHESTPLATE),
            TROUSERS = suit("thumb_trousers", ArmorItem.Type.LEGGINGS),
            SHOES = suit("thumb_shoes", ArmorItem.Type.BOOTS);

    public static List<DeferredItem<ArmorItem>> suitPieces() {
        return List.of(FEDORA, COAT, TROUSERS, SHOES);
    }

    /** A Tigermark Round (Lei Heng's loot): fire it into the air and he comes for a rematch. */
    public static class TigermarkRound extends Item {
        public TigermarkRound(Properties p) {
            super(p);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack s = p.getItemInHand(hand);
            if (!(p instanceof net.minecraft.server.level.ServerPlayer sp)) return InteractionResultHolder.success(s);
            if (ThumbSpawns.near(sp, 64) != null) {
                sp.displayClientMessage(Component.translatable("msg.projectminecraft.thumb.round_here").withStyle(ChatFormatting.GRAY), true);
                return InteractionResultHolder.fail(s);
            }
            if (!ThumbSpawns.arrive(sp, true)) {
                sp.displayClientMessage(Component.translatable("msg.projectminecraft.thumb.round_none").withStyle(ChatFormatting.GRAY), true);
                return InteractionResultHolder.fail(s);
            }
            ServerLevel sl = sp.serverLevel();
            sl.sendParticles(ParticleTypes.FLAME, sp.getX(), sp.getY() + 2.5, sp.getZ(), 12, 0.1, 0.6, 0.1, 0.05);
            sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.2f, 0.7f);
            s.consume(1, sp);
            sp.getCooldowns().addCooldown(this, 200);
            return InteractionResultHolder.consume(s);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            com.slop.projectminecraft.finger.Fingers.how(tip, "tigermark_round.how");
            com.slop.projectminecraft.finger.Fingers.note(tip, "tigermark_round.from");
            com.slop.projectminecraft.finger.Fingers.lore(tip, "tigermark_round.desc");
        }
    }

    public static boolean fullSuit(LivingEntity e) {
        return e.getItemBySlot(EquipmentSlot.HEAD).is(FEDORA.get()) && e.getItemBySlot(EquipmentSlot.CHEST).is(COAT.get())
                && e.getItemBySlot(EquipmentSlot.LEGS).is(TROUSERS.get()) && e.getItemBySlot(EquipmentSlot.FEET).is(SHOES.get());
    }
}
