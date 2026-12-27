package com.slop.projectminecraft.pinky;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.registry.ModSounds;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

/**
 * The Tiangang Star's staff (left to whoever he first yields to): wrapped cloth and talisman sheets, never unwrapped. A long reach;
 * a full swing sweeps an arc and everything it touches takes Rupture. <b>Use:</b> Question, the thrust down a line (more Rupture).
 * <b>Sneak-use:</b> plant it: the talismans flare and Bind whoever stands round you.
 */
public class TiangangStaff extends Item {
    public static final float DAMAGE = 7f, SPEED = -2.6f, REACH = 1.5f;
    /** Question: reach (blocks), damage (of the swing's), cooldown; the plant: radius, Bind ticks, cooldown. */
    public static final double THRUST_LEN = 7, PLANT_R = 5;
    public static final float THRUST_MULT = 1.25f, SWEEP_MULT = 0.5f;
    public static final int THRUST_CD = 40, PLANT_CD = 160, PLANT_BIND = 100;

    /** (How charged each player's swing was as it began: the hit itself comes after the charge is spent.) */
    static final Map<Player, Float> SWING = new WeakHashMap<>();

    public TiangangStaff() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).durability(1200).attributes(ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, DAMAGE, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, SPEED, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(ProjectMinecraft.id("tiangang_reach"), REACH, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.projectminecraft.tiangang_staff.swing").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("item.projectminecraft.tiangang_staff.use").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("item.projectminecraft.tiangang_staff.sneak").withStyle(ChatFormatting.GRAY));
        com.slop.projectminecraft.finger.Fingers.note(tip, "tiangang_staff.mend");
        tip.add(Component.translatable("item.projectminecraft.tiangang_staff.desc").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }

    @Override
    public boolean isValidRepairItem(ItemStack self, ItemStack with) {
        return with.is(net.minecraft.world.item.Items.PAPER) || super.isValidRepairItem(self, with);
    }

    /** Whom it's turned on: not the holder, their pets, villagers, golems, other players, stands. */
    static boolean foe(Player p, LivingEntity e) {
        if (e == p || !e.isAlive() || e instanceof Player || e instanceof AbstractVillager || e instanceof IronGolem || e instanceof SnowGolem
                || e instanceof ArmorStand) return false;
        return !(e instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID()));
    }

    static Vec3 flat(Vec3 v) {
        Vec3 f = v.multiply(1, 0, 1);
        return f.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : f.normalize();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (!(level instanceof ServerLevel sl)) return InteractionResultHolder.success(s);
        if (p.isShiftKeyDown()) plant(sl, p);
        else question(sl, p);
        p.swing(hand, true);
        s.hurtAndBreak(1, p, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        return InteractionResultHolder.consume(s);
    }

    /** Question: a step in, and the staff driven straight down the line they look along. */
    static int question(ServerLevel sl, Player p) {
        Vec3 dir = p.getLookAngle();
        Vec3 f = flat(dir);
        p.setDeltaMovement(p.getDeltaMovement().add(f.scale(0.55)));
        p.hurtMarked = true;
        float dmg = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * THRUST_MULT;
        Vec3 from = p.getEyePosition().add(0, -0.35, 0);
        java.util.Set<LivingEntity> hit = new java.util.HashSet<>();
        boolean landed = false;
        for (double d = 0.6; d <= THRUST_LEN; d += 0.5) {
            Vec3 at = from.add(dir.scale(d));
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(0.7), e -> foe(p, e)))
                if (hit.add(e)) {
                    e.invulnerableTime = 0;
                    if (e.hurt(sl.damageSources().playerAttack(p), dmg)) {
                        landed = true;
                        PinkyEffects.rupture(e, 2, 2);
                        e.knockback(0.5, -f.x, -f.z);
                    }
                    sl.sendParticles(JiaQiu.RED, e.getX(), e.getY(0.55), e.getZ(), 10, 0.25, 0.3, 0.25, 0);
                }
            sl.sendParticles(d % 1 < 0.5 ? JiaQiu.EMBER : JiaQiu.GOLD, at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0);
        }
        Vec3 tip = from.add(dir.scale(THRUST_LEN));
        sl.sendParticles(JiaQiu.RED, tip.x, tip.y, tip.z, 14, 0.4, 0.4, 0.4, 0);
        sl.playSound(null, p.getX(), p.getY() + 1, p.getZ(), ModSounds.PINKY_THRUST.get(), SoundSource.PLAYERS, 1f, 1.05f);
        if (landed) sl.playSound(null, p.getX(), p.getY() + 1, p.getZ(), ModSounds.PINKY_STAFF_HIT.get(), SoundSource.PLAYERS, 1f, 1.05f);
        p.getCooldowns().addCooldown(Pinky.TIANGANG_STAFF.get(), THRUST_CD);
        ProjectMinecraft.LOGGER.debug("Pinky: {} asks a Question ({} struck)", p.getName().getString(), hit.size());
        return hit.size();
    }

    /** Planted: the talismans flare, and whoever stands round them is Bound. */
    static int plant(ServerLevel sl, Player p) {
        int n = 0;
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(PLANT_R, 2, PLANT_R),
                e -> foe(p, e) && e.distanceToSqr(p) < PLANT_R * PLANT_R)) {
            e.addEffect(new MobEffectInstance(PinkyEffects.BIND, PLANT_BIND, 0), p);
            PinkyEffects.rupture(e, 1, 1);
            sl.sendParticles(PinkyEffects.SEAL, e.getX(), e.getY(1.0), e.getZ(), 10, 0.3, 0.5, 0.3, 0);
            n++;
        }
        if (n > 0 && p instanceof net.minecraft.server.level.ServerPlayer sp) com.slop.projectminecraft.finger.FingerAdvancements.grant(sp, "pinky/staff");
        for (int i = 0; i < 40; i++) {
            double a = i * Math.PI * 2 / 40;
            sl.sendParticles(JiaQiu.RED, p.getX() + Math.cos(a) * PLANT_R, p.getY() + 0.1, p.getZ() + Math.sin(a) * PLANT_R, 1, 0, 0, 0, 0);
            if (i % 4 == 0) sl.sendParticles(JiaQiu.GOLD, p.getX() + Math.cos(a) * 1.2, p.getY() + 0.2, p.getZ() + Math.sin(a) * 1.2, 2, 0.05, 0.4, 0.05, 0);
        }
        sl.sendParticles(ParticleTypes.FLASH, p.getX(), p.getY() + 0.3, p.getZ(), 1, 0, 0, 0, 0);
        sl.playSound(null, p.blockPosition(), ModSounds.PINKY_PLANT.get(), SoundSource.PLAYERS, 1f, 1f);
        sl.playSound(null, p.blockPosition(), ModSounds.PINKY_SEAL.get(), SoundSource.PLAYERS, 0.9f, 1.05f);
        p.getCooldowns().addCooldown(Pinky.TIANGANG_STAFF.get(), PLANT_CD);
        return n;
    }

    // ------------------------------------------------------------------ the swing

    static void onAttack(AttackEntityEvent e) {
        if (e.getEntity().getMainHandItem().is(Pinky.TIANGANG_STAFF.get())) SWING.put(e.getEntity(), e.getEntity().getAttackStrengthScale(0.5f));
    }

    /** A swing: Rupture on what it hits; a full one sweeps the arc ahead too. */
    static void onHurt(LivingIncomingDamageEvent e) {
        if (!(e.getSource().getDirectEntity() instanceof ServerPlayer p) || !e.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)
                || !p.getMainHandItem().is(Pinky.TIANGANG_STAFF.get())) return;
        LivingEntity t = e.getEntity();
        PinkyEffects.rupture(t, 1, 1);
        Float charge = SWING.remove(p);
        if (charge == null || charge < 0.9f || !(p.level() instanceof ServerLevel sl)) return;
        sweep(sl, p, t, e.getAmount() * SWEEP_MULT);
    }

    static int sweep(ServerLevel sl, Player p, LivingEntity skip, float dmg) {
        double reach = p.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) + 0.5;
        Vec3 f = flat(p.getLookAngle());
        int n = 0;
        for (LivingEntity o : sl.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(reach, 1.5, reach), o -> o != skip && foe(p, o))) {
            Vec3 to = o.position().subtract(p.position()).multiply(1, 0, 1);
            if (to.length() > reach + o.getBbWidth() / 2 || (to.length() > 0.8 && to.normalize().dot(f) < 0.5)) continue;
            o.invulnerableTime = 0;
            if (o.hurt(sl.damageSources().mobAttack(p), dmg)) {
                PinkyEffects.rupture(o, 1, 1);
                o.knockback(0.4, -to.x, -to.z);
                n++;
            }
        }
        for (int i = -5; i <= 5; i++) {
            double a = Math.toRadians(i * 12);
            Vec3 d = new Vec3(f.x * Math.cos(a) - f.z * Math.sin(a), 0, f.x * Math.sin(a) + f.z * Math.cos(a)).scale(reach * 0.75);
            sl.sendParticles(i % 2 == 0 ? JiaQiu.EMBER : JiaQiu.RED, p.getX() + d.x, p.getY(0.6), p.getZ() + d.z, 1, 0.05, 0.05, 0.05, 0);
        }
        sl.playSound(null, p.blockPosition(), ModSounds.PINKY_SWEEP.get(), SoundSource.PLAYERS, 0.6f, 1.05f);
        sl.playSound(null, p.blockPosition(), ModSounds.PINKY_STAFF_HIT.get(), SoundSource.PLAYERS, 0.75f, 1.05f - Mth.clamp(n * 0.04f, 0, 0.15f));     // (whoever the swing was at)
        return n;
    }
}
