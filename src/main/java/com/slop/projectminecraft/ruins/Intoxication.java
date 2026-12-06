package com.slop.projectminecraft.ruins;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.registry.ModDamageTypes;
import com.slop.projectminecraft.registry.ModItems;
import com.slop.projectminecraft.registry.ModSounds;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.EffectCure;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Bottled Enkephalin, poured at the tap, and what it does to you. Each drink heals (less each time) and adds a stack of
 * <b>Intoxication</b>, one wearing off every couple of minutes: nausea, then slowness and weakness, then blackouts and a
 * pounding heart, and at the overdose your heart stops. The stacks are kept on the player; the effect shows them (its level)
 * and how long until they've all worn off. Milk does nothing for it.
 */
public final class Intoxication {
    private Intoxication() {}

    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ProjectMinecraft.MODID);
    public static final DeferredHolder<MobEffect, High> HIGH = EFFECTS.register("enkephalin_high", High::new);
    public static final DeferredItem<Item> BOTTLE = ModItems.ITEMS.register("bottled_enkephalin", Bottle::new);
    public static final ResourceKey<DamageType> OVERDOSE = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectMinecraft.id("overdose"));

    static final String STACKS = "pmIntox", NEXT = "pmIntoxNext", SKIP = "pmIntoxSkip";

    /** Touched from the mod's constructor so the registers fill in time. */
    public static void init() {
    }

    public static int stacks(Player p) {
        return p.getPersistentData().getInt(STACKS);
    }

    static int decay() {
        return Config.INTOX_DECAY.get() * 20;
    }

    /** Sets the stacks and shows them: the effect's level, its time until the last one wears off. */
    static void set(ServerPlayer p, int stacks, long next) {
        CompoundTag d = p.getPersistentData();
        p.removeEffect(HIGH);
        if (stacks <= 0) {
            d.remove(STACKS);
            d.remove(NEXT);
            d.remove(SKIP);
            return;
        }
        d.putInt(STACKS, stacks);
        d.putLong(NEXT, next);
        long now = p.level().getGameTime();
        int left = (int) Math.max(20, (stacks - 1L) * decay() + (next - now));
        p.addEffect(new MobEffectInstance(HIGH, left, Math.min(stacks, 255) - 1, false, false, true));
    }

    /** A bottle drunk. */
    public static void drink(ServerPlayer p) {
        int before = stacks(p), refinery = Facility.level(p.server, "refinery");
        float[] heals = {12, 8, 6, 4};
        float heal = (before < heals.length ? heals[before] : 2) + 2 * refinery;
        p.heal(heal);
        if (before == 0) {
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 1200, 0));
        }
        // the Refinery's second level: every second drink adds nothing
        boolean skip = false;
        if (refinery >= 2) {
            skip = p.getPersistentData().getBoolean(SKIP);
            p.getPersistentData().putBoolean(SKIP, !skip);
        }
        int after = before + (skip ? 0 : 1), od = Config.INTOX_OVERDOSE.get();
        long now = p.level().getGameTime();
        long next = before == 0 ? now + decay() : p.getPersistentData().getLong(NEXT);
        if (after >= od) {
            p.level().playSound(null, p.blockPosition(), ModSounds.OD_HEARTBEAT.get(), SoundSource.PLAYERS, 1.2f, 0.6f);
            p.invulnerableTime = 0;
            p.hurt(ModDamageTypes.source(p.level(), OVERDOSE, null, null), 100000f);
            // a totem (or creative) kept you alive: you're on the edge
            if (p.isAlive()) set(p, od - 1, now + decay());
            else set(p, 0, 0);
            return;
        }
        set(p, after, next);
        if (after == before) return;
        String line = null;
        ChatFormatting c = ChatFormatting.AQUA;
        if (after == 1) line = "Warmth floods through you.";
        else if (after == od - 1) {
            line = "Your heart stumbles. One more will stop it.";
            c = ChatFormatting.DARK_RED;
        } else if (after == Config.INTOX_HEAVY.get()) {
            line = "Your heart is pounding. Don't drink any more.";
            c = ChatFormatting.RED;
        } else if (after == Config.INTOX_SLOW.get()) {
            line = "Your limbs go heavy.";
            c = ChatFormatting.GOLD;
        } else if (after == Config.INTOX_NAUSEA.get()) {
            line = "The room starts to tilt.";
            c = ChatFormatting.YELLOW;
        }
        if (line != null) {
            if (c == ChatFormatting.RED || c == ChatFormatting.DARK_RED) p.sendSystemMessage(Component.literal(line).withStyle(c));
            else p.displayClientMessage(Component.literal(line).withStyle(c), true);
        }
    }

    /** Each second: a stack wears off when its time is up, and the symptoms for how many are left. */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post ev) {
        if (!(ev.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        int stacks = stacks(p);
        if (stacks <= 0) return;
        // cleared some other way (/effect clear, death): the stacks go with it
        if (!p.hasEffect(HIGH) || !p.isAlive()) {
            p.getPersistentData().remove(STACKS);
            p.getPersistentData().remove(NEXT);
            p.getPersistentData().remove(SKIP);
            return;
        }
        long now = p.level().getGameTime(), next = p.getPersistentData().getLong(NEXT);
        if (now >= next) {
            stacks--;
            set(p, stacks, now + decay());
            if (stacks <= 0) return;
        }
        if (stacks >= Config.INTOX_NAUSEA.get()) p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 160, 0, true, false, false));
        boolean heavy = stacks >= Config.INTOX_HEAVY.get();
        if (stacks >= Config.INTOX_SLOW.get()) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, heavy ? 1 : 0, true, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, false, false));
        }
        if (heavy) {
            p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 60, 0, true, false, false));
            if (p.getRandom().nextInt(8) == 0) p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, true, false, false));
            if (p.tickCount % 40 == 0) p.playNotifySound(ModSounds.OD_HEARTBEAT.get(), SoundSource.PLAYERS,
                    stacks >= Config.INTOX_OVERDOSE.get() - 1 ? 1.0f : 0.6f, stacks >= Config.INTOX_OVERDOSE.get() - 1 ? 1.25f : 1.0f);
        }
    }

    /** Intoxication: shown on the HUD; does nothing by itself (the stacks do), and nothing cures it. */
    public static final class High extends MobEffect {
        High() {
            super(MobEffectCategory.NEUTRAL, 0x5FE8C8);
        }

        @Override
        public void fillEffectCures(Set<EffectCure> cures, MobEffectInstance inst) {
        }
    }

    /** Bottled Enkephalin: drunk like a potion, the bottle back. */
    public static final class Bottle extends Item {
        Bottle() {
            super(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            return ItemUtils.startUsingInstantly(level, p, hand);
        }

        @Override
        public UseAnim getUseAnimation(ItemStack stack) {
            return UseAnim.DRINK;
        }

        @Override
        public int getUseDuration(ItemStack stack, LivingEntity e) {
            return 32;
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity e) {
            if (e instanceof ServerPlayer p) {
                drink(p);
                p.awardStat(net.minecraft.stats.Stats.ITEM_USED.get(this));
            }
            if (e instanceof Player p && !p.getAbilities().instabuild) {
                stack.shrink(1);
                if (stack.isEmpty()) return new ItemStack(Items.GLASS_BOTTLE);
                if (!p.getInventory().add(new ItemStack(Items.GLASS_BOTTLE))) p.drop(new ItemStack(Items.GLASS_BOTTLE), false);
            }
            return stack;
        }

        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.projectminecraft.bottled_enkephalin.desc1").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("item.projectminecraft.bottled_enkephalin.desc2").withStyle(ChatFormatting.DARK_RED));
        }
    }
}
