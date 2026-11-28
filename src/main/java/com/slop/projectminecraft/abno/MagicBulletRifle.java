package com.slop.projectminecraft.abno;

import com.slop.projectminecraft.apocalypse.ApocalypseServer;
import com.slop.projectminecraft.apocalypse.Destruction;
import com.slop.projectminecraft.arsenal.ArsenalEvents;
import com.slop.projectminecraft.arsenal.ArsenalTiming;
import com.slop.projectminecraft.arsenal.WeaponMath;
import com.slop.projectminecraft.network.MagicShotPayload;
import com.slop.projectminecraft.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Magic Bullet, his rifle (from the Extraction terminal). Everything it hits burns with Dark Flame.
 * <ul>
 * <li>Left-click: the butt-stroke, a melee blow. Each one stacks Dark Flame a level higher, up to 3.</li>
 * <li>Right-click, aim and let go quickly: a plain shot at the first thing on the line; Dark Flame 1.</li>
 * <li>Right-click, hold to charge (chargeTicks in the config) and let go: the next of the seven Magic Bullets. Bullet n pierces
 * everything on its line and burns it with Dark Flame n. The seventh is never yours to aim: it turns back on you, the one who
 * fired it, and burns you with Dark Flame 7.</li>
 * <li>Resonance: wearing his suit and his pipe with his rifle in hand, the charged bullets are his E.G.O. Bullet n strikes n
 * targets, leaping from one to the next through his circles. The seventh is the full E.G.O (the cut-in, the corridor of
 * circles): it strikes seven, then turns back and strikes you.</li>
 * <li>Sneak + right-click: a Request. The first thing your next shot hits becomes the Requested Target (+4 damage from you;
 * killing it gives a bullet back and doubles its drops).</li>
 * </ul>
 * Wearing his suit or his pipe, every shot does 3 more.
 */
public class MagicBulletRifle extends Item {
    public static final int AIM_TICKS = 4;
    /** The numbers are in the config (section magic_bullet). */
    static float cfg(net.neoforged.neoforge.common.ModConfigSpec.DoubleValue v) {
        return v.get().floatValue();
    }

    public static int chargeTicks() {
        return com.slop.projectminecraft.Config.RIFLE_CHARGE.get();
    }

    static int burn() {
        return com.slop.projectminecraft.Config.DF_SECONDS.get() * 20;
    }
    /** Who has a Request waiting for their next shot. */
    static final Map<UUID, Boolean> MARKING = new HashMap<>();
    /** Requested Targets: the target, and who requested it. */
    static final Map<UUID, UUID> REQUESTED = new HashMap<>();

    public MagicBulletRifle() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).attributes(net.minecraft.world.item.component.ItemAttributeModifiers.builder()
                .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, new net.minecraft.world.entity.ai.attributes.AttributeModifier(BASE_ATTACK_DAMAGE_ID, 6,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE), net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
                .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED, new net.minecraft.world.entity.ai.attributes.AttributeModifier(BASE_ATTACK_SPEED_ID, -3.0,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE), net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
                .build()));
    }

    // ------------------------------------------------------------------ state

    /** The bullets fired so far in this round of seven (0-6), kept on the rifle. */
    public static int count(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt("Bullets");
    }

    static void setCount(ItemStack stack, int n) {
        CompoundTag t = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        t.putInt("Bullets", n);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
    }

    /** For the tour: set where the round of seven stands. */
    public static void setCountForTour(ItemStack stack, int n) {
        setCount(stack, n);
    }

    static boolean dressed(Player p) {
        return p.getItemBySlot(EquipmentSlot.CHEST).is(AbnoItems.MAGIC_BULLET_SUIT.get()) || MouthSlot.worn(p);
    }

    /** Resonance: his suit, his pipe and his rifle, all at once. */
    public static boolean resonating(Player p) {
        return p.getItemBySlot(EquipmentSlot.CHEST).is(AbnoItems.MAGIC_BULLET_SUIT.get()) && MouthSlot.worn(p)
                && p.getMainHandItem().getItem() instanceof MagicBulletRifle;
    }

    /** How long the rifle has been raised (0 to 1 over AIM_TICKS), for the pose and the zoom. */
    public static float aim(LivingEntity e, float partial) {
        return Math.min(1, (e.getTicksUsingItem() + partial) / AIM_TICKS);
    }

    /** How far a bullet is charged (0 to 1 over the config's chargeTicks). */
    public static float charge(LivingEntity e, float partial) {
        return Math.min(1, (e.getTicksUsingItem() + partial) / chargeTicks());
    }

    // ------------------------------------------------------------------ using it

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
                MARKING.put(sp.getUUID(), true);
                sp.displayClientMessage(Component.literal("Request: your next shot names its target.").withStyle(ChatFormatting.LIGHT_PURPLE), true);
                sl.playSound(null, sp.blockPosition(), ModSounds.MAGIC_CIRCLE.get(), SoundSource.PLAYERS, 0.6f, 1.4f);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        // raise it and aim; the shot goes when the button is let go
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public net.minecraft.world.item.UseAnim getUseAnimation(ItemStack stack) {
        return net.minecraft.world.item.UseAnim.NONE;
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (!(level instanceof ServerLevel sl) || !(entity instanceof ServerPlayer sp)) return;
        int held = getUseDuration(stack, entity) - timeLeft;
        if (held < AIM_TICKS) return; // not raised yet
        if (held < chargeTicks()) shot(sl, sp, stack);
        else fire(sl, sp, stack);
    }

    /** The butt-stroke lands: a heavy knock back, a dull crack, and the Dark Flame a level higher (up to 3). */
    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        target.knockback(0.7, attacker.getX() - target.getX(), attacker.getZ() - target.getZ());
        DarkFlame.stack(target, com.slop.projectminecraft.Config.RIFLE_MELEE_CAP.get(), burn(), attacker);
        attacker.level().playSound(null, target.getX(), target.getY(), target.getZ(), net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.0f, 0.7f);
        return true;
    }

    /** The butt-stroke's damage comes from the config (the item's own attribute is replaced on every stack). */
    public static void onAttributes(net.neoforged.neoforge.event.ItemAttributeModifierEvent e) {
        if (!(e.getItemStack().getItem() instanceof MagicBulletRifle)) return;
        e.replaceModifier(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, new net.minecraft.world.entity.ai.attributes.AttributeModifier(BASE_ATTACK_DAMAGE_ID,
                cfg(com.slop.projectminecraft.Config.RIFLE_MELEE) - 1, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE), net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND);
    }

    // ------------------------------------------------------------------ the shots

    static Vec3 muzzle(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), dir = p.getLookAngle();
        return eye.add(dir.scale(1.2)).add(new Vec3(-dir.z, 0, dir.x).normalize().scale(0.25)).add(0, -0.15, 0);
    }

    /** Where the aim line ends (48 blocks, or the first block). */
    static Vec3 lineEnd(ServerLevel level, ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), far = eye.add(p.getLookAngle().scale(48));
        HitResult block = com.slop.projectminecraft.arsenal.WeaponMath.clip(level, new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return block.getType() == HitResult.Type.MISS ? far : block.getLocation();
    }

    /** Everything on the aim line, nearest first. */
    static List<LivingEntity> onLine(ServerLevel level, ServerPlayer p, Vec3 end) {
        Vec3 eye = p.getEyePosition();
        List<LivingEntity> hit = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1.5),
                e -> e != p && e.isAlive() && Destruction.canHit(p, e) && WeaponMath.segDist(e.getBoundingBox().getCenter(), eye, end) <= 0.6 + e.getBbWidth() * 0.5));
        hit.sort((a, b) -> Double.compare(a.distanceToSqr(eye), b.distanceToSqr(eye)));
        return hit;
    }

    /** One hit: the damage (with the dressed, Requested bonuses), the Dark Flame, a Request named if one was waiting. */
    static void strike(ServerLevel level, ServerPlayer p, LivingEntity e, float damage, int burn, boolean first) {
        if (first && MARKING.remove(p.getUUID()) != null) {
            REQUESTED.values().removeIf(p.getUUID()::equals);
            REQUESTED.put(e.getUUID(), p.getUUID());
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * 60, 0, false, false));
            p.displayClientMessage(Component.literal("Requested Target: ").withStyle(ChatFormatting.LIGHT_PURPLE).append(e.getDisplayName()), true);
        }
        float d = damage + (dressed(p) ? cfg(com.slop.projectminecraft.Config.RIFLE_DRESSED) : 0)
                + (p.getUUID().equals(REQUESTED.get(e.getUUID())) ? cfg(com.slop.projectminecraft.Config.RIFLE_REQUEST) : 0);
        e.hurt(level.damageSources().playerAttack(p), d);
        DarkFlame.set(e, burn, burn(), p);
    }

    static void fx(ServerLevel level, Vec3 a, Vec3 b, int warm, int fly, int circles, float scale) {
        PacketDistributor.sendToPlayersNear(level, null, a.x, a.y, a.z, 96, new MagicShotPayload(a, b, warm, fly, circles, scale));
    }

    /** A plain shot (aimed, not charged): the first thing on the line; Dark Flame 1. */
    static void shot(ServerLevel level, ServerPlayer p, ItemStack stack) {
        Vec3 end = lineEnd(level, p);
        List<LivingEntity> hit = onLine(level, p, end);
        if (!hit.isEmpty()) {
            LivingEntity t = hit.get(0);
            end = t.getBoundingBox().getCenter();
            strike(level, p, t, cfg(com.slop.projectminecraft.Config.RIFLE_SHOT), 1, true);
        }
        fx(level, muzzle(p), end, 1, 2, 0, 0.14f);
        Vec3 eye = p.getEyePosition();
        level.playSound(null, eye.x, eye.y, eye.z, ModSounds.MAGIC_BULLET.get(), SoundSource.PLAYERS, 0.9f, 1.6f + level.random.nextFloat() * 0.1f);
        p.getCooldowns().addCooldown(stack.getItem(), com.slop.projectminecraft.Config.RIFLE_SHOT_CD.get());
    }

    /** A charged shot: the next of the seven Magic Bullets (or, resonating, his E.G.O). */
    public static void fire(ServerLevel level, ServerPlayer p, ItemStack stack) {
        int n = count(stack) + 1;
        boolean ego = resonating(p);
        setCount(stack, n >= 7 ? 0 : n);
        if (ego) {
            if (n >= 7) egoSeventh(level, p);
            else egoBullet(level, p, n);
            p.getCooldowns().addCooldown(stack.getItem(), n >= 7 ? ArsenalTiming.EGO_CUTIN + ArsenalTiming.BULLET_TOTAL : com.slop.projectminecraft.Config.EGO_CD.get());
        } else {
            if (n >= 7) seventh(level, p);
            else bullet(level, p, n);
            p.getCooldowns().addCooldown(stack.getItem(), n >= 7 ? com.slop.projectminecraft.Config.RIFLE_SEVENTH_CD.get() : com.slop.projectminecraft.Config.RIFLE_BULLET_CD.get());
        }
    }

    /** Bullet n: pierces everything on the line; Dark Flame n. */
    static void bullet(ServerLevel level, ServerPlayer p, int n) {
        Vec3 end = lineEnd(level, p);
        boolean first = true;
        for (LivingEntity e : onLine(level, p, end)) {
            strike(level, p, e, cfg(com.slop.projectminecraft.Config.RIFLE_BULLET) + n * cfg(com.slop.projectminecraft.Config.RIFLE_BULLET_STEP), n, first);
            first = false;
        }
        fx(level, muzzle(p), end, 2, 2, 1, 0.2f + 0.02f * n);
        Vec3 eye = p.getEyePosition();
        level.playSound(null, eye.x, eye.y, eye.z, ModSounds.MAGIC_BULLET.get(), SoundSource.PLAYERS, 1.4f, 1.3f - 0.04f * n);
    }

    /** The seventh: it turns back on the one who fired it and burns them with Dark Flame 7 (Fell Bullet is the one that
     * finds your loved ones). */
    static void seventh(ServerLevel level, ServerPlayer p) {
        LivingEntity target = p;
        Vec3 c = target.getBoundingBox().getCenter();
        fx(level, c.add(0, 6, 0), c.add(0, -1, 0), 24, 3, 3, 0.8f);
        Vec3 eye = p.getEyePosition();
        level.playSound(null, eye.x, eye.y, eye.z, ModSounds.MAGIC_CIRCLE.get(), SoundSource.PLAYERS, 1.6f, 0.8f);
        AbnoGear.later(level, 26, () -> {
            if (!target.isAlive()) return;
            target.hurt(level.damageSources().magic(), cfg(com.slop.projectminecraft.Config.RIFLE_SEVENTH));
            int secs = com.slop.projectminecraft.Config.RIFLE_SEVENTH_BURN.get();
            if (secs > 0) DarkFlame.set(target, 7, secs * 20, p);
            level.playSound(null, c.x, c.y, c.z, ModSounds.MAGIC_BULLET.get(), SoundSource.PLAYERS, 2.0f, 0.8f);
        });
        p.sendSystemMessage(Component.literal("Der Freischütz: ").withStyle(ChatFormatting.BLUE)
                .append(Component.literal("\"And the seventh is mine to place. It comes back to you.\"").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)));
    }

    // ------------------------------------------------------------------ resonance: his E.G.O

    /** A bullet that strikes {@code n} targets: the first on the line, then leaping on through his circles to the nearest others. */
    static Vec3 chain(ServerLevel level, ServerPlayer p, int n, float damage, int burn, int startDelay) {
        Vec3 end = lineEnd(level, p);
        List<LivingEntity> line = onLine(level, p, end);
        List<LivingEntity> struck = new ArrayList<>();
        Vec3 from = muzzle(p), at = end;
        LivingEntity next = line.isEmpty() ? null : line.get(0);
        if (next == null) next = nearest(level, p, end, 8, struck);
        int delay = startDelay;
        if (next == null) {
            Vec3 a = from, b = end;
            AbnoGear.later(level, delay, () -> fx(level, a, b, 2, 3, 2, 0.45f));
            return end;
        }
        while (next != null && struck.size() < n) {
            LivingEntity t = next;
            boolean first = struck.isEmpty();
            struck.add(t);
            Vec3 a = from, b = t.getBoundingBox().getCenter();
            AbnoGear.later(level, delay, () -> {
                fx(level, a, b, 2, 2, 2, 0.45f);
                level.playSound(null, b.x, b.y, b.z, ModSounds.MAGIC_BULLET.get(), SoundSource.PLAYERS, 1.6f, 1.1f);
            });
            AbnoGear.later(level, delay + 4, () -> {
                if (t.isAlive()) strike(level, p, t, damage, burn, first);
            });
            delay += 5;
            from = b;
            at = b;
            next = nearest(level, p, b, 14, struck);
        }
        return at;
    }

    static LivingEntity nearest(ServerLevel level, ServerPlayer p, Vec3 at, double range, List<LivingEntity> not) {
        LivingEntity best = null;
        double bd = range * range;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(range),
                e -> e != p && e.isAlive() && !not.contains(e) && Destruction.canHit(p, e) && !(e instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID())))) {
            double d = e.getBoundingBox().getCenter().distanceToSqr(at);
            if (d < bd) {
                bd = d;
                best = e;
            }
        }
        return best;
    }

    /** E.G.O bullet n: strikes n, Dark Flame n. */
    static void egoBullet(ServerLevel level, ServerPlayer p, int n) {
        Vec3 eye = p.getEyePosition();
        level.playSound(null, eye.x, eye.y, eye.z, ModSounds.MAGIC_CIRCLE.get(), SoundSource.PLAYERS, 1.4f, 1.0f);
        chain(level, p, n, cfg(com.slop.projectminecraft.Config.EGO_BULLET) + n * cfg(com.slop.projectminecraft.Config.EGO_BULLET_STEP), n, 2);
    }

    /** The E.G.O seventh: the cut-in and the corridor of circles, then the bullet strikes seven and turns back to strike you. */
    static void egoSeventh(ServerLevel level, ServerPlayer p) {
        ArsenalEvents.setBullets(p.getUUID(), 6);
        ArsenalEvents.Ego show = new ArsenalEvents.Ego(level, p, ArsenalEvents.MAGIC_BULLET);
        show.showOnly = true;
        ApocalypseServer.start(show);
        int fire = ArsenalTiming.EGO_CUTIN + ArsenalTiming.BULLET_FIRE;
        AbnoGear.later(level, fire, () -> {
            Vec3 last = chain(level, p, 7, cfg(com.slop.projectminecraft.Config.EGO_SEVENTH), 7, 0);
            // when the cinematic is over, it comes back for you
            int back = Math.max(7 * 5 + 6, ArsenalTiming.BULLET_TOTAL - ArsenalTiming.BULLET_FIRE + 12);
            AbnoGear.later(level, back, () -> {
                if (!p.isAlive()) return;
                ApocalypseServer.unprotect(p);
                Vec3 me = p.getBoundingBox().getCenter();
                fx(level, last, me, 4, 3, 3, 0.6f);
                AbnoGear.later(level, 7, () -> {
                    if (!p.isAlive()) return;
                    p.hurt(level.damageSources().magic(), cfg(com.slop.projectminecraft.Config.EGO_RETURN));
                    int secs = com.slop.projectminecraft.Config.EGO_RETURN_SECONDS.get();
                    if (secs > 0) DarkFlame.set(p, 7, secs * 20, null);
                    level.playSound(null, me.x, me.y, me.z, ModSounds.MAGIC_BULLET.get(), SoundSource.PLAYERS, 2.0f, 0.7f);
                    p.sendSystemMessage(Component.literal("Der Freischütz: ").withStyle(ChatFormatting.BLUE)
                            .append(Component.literal("\"And the seventh is mine to place.\"").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)));
                });
            });
        });
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Bullet " + (count(stack) + 1) + " of 7 is next").withStyle(count(stack) == 6 ? ChatFormatting.RED : ChatFormatting.BLUE));
        tip.add(Component.literal("Left-click: butt-stroke (Dark Flame, stacks to 3)").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Right-click: shot (Dark Flame 1)").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Hold right-click to charge: Magic Bullet n (Dark Flame n)").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Sneak + right-click: Request").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Suit, pipe and rifle together: Resonance (his E.G.O)").withStyle(ChatFormatting.DARK_AQUA));
        tip.add(Component.literal("The seventh bullet is his.").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
