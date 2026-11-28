package com.slop.projectminecraft.abno.mountain;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.List;

/**
 * Smile, the weapon (LobCorp: a special weapon, Black 12-18, fast, medium range): a long hammer, the ball of fused bodies on its
 * end opening its mouth to devour what it strikes. A blow slows what it hits; 30% of blows are the special: a slam that bursts
 * the ground (Black to the target and those near it, shaking the floor) and slows everything around. Each kill makes its
 * wielder a little stronger and sturdier, up to ten kills a day ({@link MountainGear}).
 */
public class SmileWeapon extends Item {
    public static final float SPECIAL_CHANCE = 0.3f, SPECIAL_DAMAGE = 8f, SPLASH = 4f;
    /** Tours: force (1) or forbid (0) the special; -1 rolls. */
    public static int tourSpecial = -1;
    public static String lastHit = "";

    public SmileWeapon(Properties p) {
        super(p.attributes(ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, 9.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, -2.9, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(com.slop.projectminecraft.ProjectMinecraft.id("smile_reach"), 1.0,
                        AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build()));
    }

    static DamageSource black(ServerLevel level, Player by) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.WITHER), by);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!(attacker instanceof ServerPlayer p) || !(p.level() instanceof ServerLevel level)) return true;
        Vec3 c = target.position().add(0, target.getBbHeight() * 0.5, 0);
        // the mouth opens on it: blood
        level.sendParticles(new DustParticleOptions(new Vector3f(0.6f, 0.04f, 0.07f), 1.4f), c.x, c.y, c.z, 14, 0.3, 0.3, 0.3, 0);
        level.playSound(null, target.blockPosition(), com.slop.projectminecraft.registry.ModSounds.SMILE_CHOMP.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
        boolean special = tourSpecial >= 0 ? tourSpecial == 1 : level.random.nextFloat() < SPECIAL_CHANCE;
        if (!special) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 3));
            lastHit = "normal";
            SmileResonance.devour(p, target);
            return true;
        }
        // the special: it slams into the ground, bursting it; Black to the target and those round it, everything near slowed
        Vec3 g = target.position();
        target.invulnerableTime = 0;
        target.hurt(black(level, p), SPECIAL_DAMAGE);
        int n = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(8))) {
            if (e == p || !e.isAlive() || e instanceof net.minecraft.world.entity.decoration.ArmorStand) continue;
            if (e != target && e.distanceToSqr(g) < 16) {
                e.invulnerableTime = 0;
                e.hurt(black(level, p), SPLASH);
                n++;
            }
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
        }
        var below = level.getBlockState(target.blockPosition().below());
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below.isAir() ? Blocks.STONE.defaultBlockState() : below), g.x, g.y + 0.2, g.z, 60, 1.6, 0.1, 1.6, 0.25);
        level.sendParticles(ParticleTypes.EXPLOSION, g.x, g.y + 0.3, g.z, 1, 0, 0, 0, 0);
        level.sendParticles(new DustParticleOptions(new Vector3f(0.5f, 0.03f, 0.06f), 2.2f), g.x, g.y + 0.6, g.z, 50, 1.4, 0.4, 1.4, 0);
        level.playSound(null, target.blockPosition(), com.slop.projectminecraft.registry.ModSounds.SMILE_SLAM.get(), SoundSource.PLAYERS, 1.6f, 1.0f);
        for (ServerPlayer sp : level.players()) if (sp.distanceToSqr(g) < 12 * 12) MountainBreach.shake(sp, sp == p ? 0.45f : 0.3f);
        lastHit = "special, splash " + n;
        SmileResonance.devour(p, target);
        return true;
    }

    /** Use it, in resonance at stage 3: Putrid Vomit ({@link SmileResonance#vomit}), then a wait. */
    @Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level, Player p, net.minecraft.world.InteractionHand hand) {
        ItemStack stack = p.getItemInHand(hand);
        if (p.getCooldowns().isOnCooldown(this) || !SmileResonance.resonating(p) || SmileResonance.stage(p) < 3) return net.minecraft.world.InteractionResultHolder.pass(stack);
        if (p instanceof ServerPlayer sp && !SmileResonance.vomit(sp)) return net.minecraft.world.InteractionResultHolder.pass(stack);
        p.getCooldowns().addCooldown(this, SmileResonance.VOMIT_COOLDOWN);
        p.swing(hand);
        return net.minecraft.world.InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Upon striking, the monstrous mouth opens wide to devour the target.").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        tip.add(Component.literal("A blow slows what it hits.").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("30%: it slams the ground: +8 Black to the target, 4 to those near it, everything around slowed.").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Each kill: +half a heart and +0.5 damage, up to 10 kills a day.").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Resonance: it devours what it leaves under 15% health. Stage 3: use it, Putrid Vomit.").withStyle(ChatFormatting.AQUA));
    }
}
