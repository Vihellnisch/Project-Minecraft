package com.slop.projectminecraft.pinky;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.registry.ModSounds;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.brewing.PlayerBrewedPotionEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The Jin Gang Bolus (Xichun's, from her Spring Cultivation): eaten once, it stays in them. Every blow they take hardens them a
 * moment (Resistance) and their next blow lands heavier. It grows with them through Xichun's three classes, <b>Zhi</b> (智, wisdom),
 * <b>Yong</b> (勇, courage) and <b>Ren</b> (仁, humanity), each counted to {@link #CAP}; a tier needs all three:
 * <ul>
 * <li>Zhi: enchanting (a point, and one per enchantment), levels spent at the anvil, potions brewed, maps drawn.</li>
 * <li>Yong: elites felled (30+ health), raid captains, and the great ones (150+ health; Jia Qiu's yield).</li>
 * <li>Ren: zombie villagers cured, raids won for a village, iron golems mended, animals bred.</li>
 * </ul>
 * It only ever grows: nothing takes a virtue back. Each tier adds armor, a little damage, speed and health. What's left of it, the empty case, shows how far they've come.
 */
public final class JinGang {
    private JinGang() {}

    /** All three virtues must reach a threshold for the next tier (tier 1 is eating it). */
    public static final int[] NEED = {0, 10, 30, 60, 100};
    public static final int CAP = 100, MAX_TIER = 5;
    public static final String[] VIRTUES = {"zhi", "yong", "ren"};

    // ------------------------------------------------------------------ the items

    public static class Bolus extends Item {
        public Bolus() {
            super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
        }

        @Override
        public UseAnim getUseAnimation(ItemStack s) {
            return UseAnim.EAT;
        }

        @Override
        public int getUseDuration(ItemStack s, LivingEntity e) {
            return 40;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            if (eaten(p)) {
                if (!level.isClientSide) p.displayClientMessage(Component.translatable("msg.projectminecraft.jin_gang.already").withStyle(ChatFormatting.GOLD), true);
                return InteractionResultHolder.fail(p.getItemInHand(hand));
            }
            p.startUsingItem(hand);
            return InteractionResultHolder.consume(p.getItemInHand(hand));
        }

        @Override
        public ItemStack finishUsingItem(ItemStack s, Level level, LivingEntity e) {
            if (!(e instanceof ServerPlayer p) || eaten(p)) return s;
            eat(p);
            if (!p.getAbilities().instabuild) s.shrink(1);
            ItemStack c = caseFor(p);
            if (s.isEmpty()) return c;
            if (!p.getInventory().add(c)) p.drop(c, false);
            return s;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.translatable("item.projectminecraft.jin_gang_bolus.how").withStyle(ChatFormatting.GRAY));
            com.slop.projectminecraft.finger.Fingers.how(tip, "jin_gang_bolus.grows");
            tip.add(Component.translatable("item.projectminecraft.jin_gang_bolus.desc").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
    }

    /** The empty case: how the bolus in them has grown (kept current while they carry it). */
    public static class Case extends Item {
        public Case() {
            super(new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            CustomData d = stack.get(DataComponents.CUSTOM_DATA);
            CompoundTag t = d == null ? new CompoundTag() : d.copyTag();
            int tier = Math.max(1, t.getInt("tier"));
            tip.add(Component.translatable("item.projectminecraft.jin_gang_case.tier", roman(tier)).withStyle(ChatFormatting.GOLD));
            int need = tier < MAX_TIER ? NEED[tier] : CAP;
            for (String v : VIRTUES)
                tip.add(Component.translatable("item.projectminecraft.jin_gang_case." + v, Math.min(t.getInt(v), CAP), need)
                        .withStyle(t.getInt(v) >= need ? ChatFormatting.YELLOW : ChatFormatting.GRAY));
            if (tier < MAX_TIER) for (String n : new String[]{"next", "next.zhi", "next.yong", "next.ren"}) com.slop.projectminecraft.finger.Fingers.note(tip, "jin_gang_case." + n);
            tip.add(Component.translatable("item.projectminecraft.jin_gang_case.desc").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
    }

    static String roman(int n) {
        return new String[]{"", "I", "II", "III", "IV", "V"}[Math.max(0, Math.min(5, n))];
    }

    static ItemStack caseFor(Player p) {
        ItemStack c = new ItemStack(Pinky.JIN_GANG_CASE.get());
        refresh(p, c);
        return c;
    }

    static void refresh(Player p, ItemStack c) {
        CompoundTag want = new CompoundTag();
        want.putInt("tier", tier(p));
        for (String v : VIRTUES) want.putInt(v, virtue(p, v));
        CustomData d = c.get(DataComponents.CUSTOM_DATA);
        if (d == null || !d.copyTag().equals(want)) c.set(DataComponents.CUSTOM_DATA, CustomData.of(want));
    }

    // ------------------------------------------------------------------ the standing (PinkyData)

    public static boolean eaten(Player p) {
        return PinkyData.data(p).getBoolean("bolus");
    }

    public static int virtue(Player p, String v) {
        return PinkyData.data(p).getInt(v);
    }

    /** 0 uneaten; 1 eaten; then each threshold all three virtues have reached. */
    public static int tier(Player p) {
        if (!eaten(p)) return 0;
        int t = 1;
        while (t < MAX_TIER && virtue(p, "zhi") >= NEED[t] && virtue(p, "yong") >= NEED[t] && virtue(p, "ren") >= NEED[t]) t++;
        return t;
    }

    static void eat(ServerPlayer p) {
        // what they answered him counts for something: each answer a few points toward its virtue
        String ans = PinkyData.answers(p);
        PinkyData.edit(p, t -> {
            t.putBoolean("bolus", true);
            for (char c : ans.toCharArray())
                if (c >= '0' && c <= '2') t.putInt(VIRTUES[c - '0'], t.getInt(VIRTUES[c - '0']) + 3);
        });
        ServerLevel sl = p.serverLevel();
        sl.sendParticles(JiaQiu.GOLD, p.getX(), p.getY(1.0), p.getZ(), 40, 0.4, 0.7, 0.4, 0);
        sl.playSound(null, p.blockPosition(), ModSounds.PINKY_BOLUS_EAT.get(), SoundSource.PLAYERS, 1f, 1f);
        p.sendSystemMessage(Component.translatable("msg.projectminecraft.jin_gang.eaten").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        ProjectMinecraft.LOGGER.info("Pinky: {} eats the Jin Gang Bolus (tier {})", p.getName().getString(), tier(p));
        apply(p);
    }

    /** {@code n} toward a virtue (only ever up); a tier gained is announced. */
    public static void add(ServerPlayer p, String v, int n, String why) {
        if (!eaten(p) || n <= 0) return;
        int before = tier(p);
        PinkyData.edit(p, t -> t.putInt(v, Math.max(0, Math.min(CAP, t.getInt(v) + n))));
        int now = virtue(p, v), after = tier(p);
        p.displayClientMessage(Component.translatable("msg.projectminecraft.jin_gang.gain",
                Component.translatable("msg.projectminecraft.jin_gang.v." + v), n, now).withStyle(ChatFormatting.GOLD), true);
        ProjectMinecraft.LOGGER.info("Pinky: {} {} +{} for {} (now {}, tier {})", p.getName().getString(), v, n, why, now, after);
        if (after != before) {
            p.sendSystemMessage(Component.translatable("msg.projectminecraft.jin_gang.tier_up", roman(after)).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            p.serverLevel().playSound(null, p.blockPosition(), ModSounds.PINKY_BOLUS_TIER.get(), SoundSource.PLAYERS, 0.8f, 1f);
            p.serverLevel().sendParticles(JiaQiu.GOLD, p.getX(), p.getY(1.0), p.getZ(), 30, 0.4, 0.7, 0.4, 0);
            apply(p);
        }
    }

    public static void set(ServerPlayer p, String v, int n) {
        PinkyData.edit(p, t -> t.putInt(v, Math.max(0, Math.min(CAP, n))));
        apply(p);
    }

    public static void setEaten(ServerPlayer p, boolean on) {
        PinkyData.edit(p, t -> t.putBoolean("bolus", on));
        apply(p);
    }

    // ------------------------------------------------------------------ what it does

    static final ResourceLocation ARMOR = ProjectMinecraft.id("jin_gang_armor"), DAMAGE = ProjectMinecraft.id("jin_gang_damage"),
            SPEED = ProjectMinecraft.id("jin_gang_speed"), HEALTH = ProjectMinecraft.id("jin_gang_health");
    /** Per tier: armor, attack damage, speed (fraction), max health. */
    public static final double ARMOR_PER = 1, DAMAGE_PER = 0.5, SPEED_PER = 0.02, HEALTH_PER = 2;

    /** Their tier's armor, damage, speed and health (removed if it isn't in them). */
    public static void apply(Player p) {
        int t = tier(p);
        mod(p.getAttribute(Attributes.ARMOR), ARMOR, ARMOR_PER * t, AttributeModifier.Operation.ADD_VALUE);
        mod(p.getAttribute(Attributes.ATTACK_DAMAGE), DAMAGE, DAMAGE_PER * t, AttributeModifier.Operation.ADD_VALUE);
        mod(p.getAttribute(Attributes.MOVEMENT_SPEED), SPEED, SPEED_PER * t, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        mod(p.getAttribute(Attributes.MAX_HEALTH), HEALTH, HEALTH_PER * t, AttributeModifier.Operation.ADD_VALUE);
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    static void mod(AttributeInstance a, ResourceLocation id, double v, AttributeModifier.Operation op) {
        if (a == null) return;
        AttributeModifier m = a.getModifier(id);
        if (v == 0) {
            if (m != null) a.removeModifier(id);
        } else if (m == null || m.amount() != v) a.addOrUpdateTransientModifier(new AttributeModifier(id, v, op));
    }

    /** (A blow taken: when they last hardened, and how heavy their next blow is, per player.) */
    static final Map<Player, int[]> HARD = new WeakHashMap<>();

    /** Hardened by what they take: Resistance a moment, and the next blow they land is heavier. */
    static void onDamaged(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getNewDamage() <= 0) return;
        int t = tier(p);
        if (t == 0) return;
        int[] h = HARD.computeIfAbsent(p, k -> new int[2]);
        if (p.tickCount - h[0] < 10) return;
        h[0] = p.tickCount;
        h[1] = t;
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 30 + 10 * t, t >= 4 ? 1 : 0, false, false, true));
        p.serverLevel().sendParticles(JiaQiu.GOLD, p.getX(), p.getY(0.6), p.getZ(), 6 + 2 * t, 0.35, 0.5, 0.35, 0);
        p.serverLevel().playSound(null, p.blockPosition(), ModSounds.PINKY_BOLUS_HARDEN.get(), SoundSource.PLAYERS, 0.45f, 1f);
    }

    /** Their next blow after hardening lands {@code 1 + tier} heavier. */
    static void onHurt(LivingIncomingDamageEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getSource().getDirectEntity() != p) return;
        int[] h = HARD.get(p);
        if (h == null || h[1] == 0) return;
        e.setAmount(e.getAmount() + 1 + h[1]);
        h[1] = 0;
        LivingEntity t = e.getEntity();
        p.serverLevel().sendParticles(ParticleTypes.CRIT, t.getX(), t.getY(0.6), t.getZ(), 12, 0.3, 0.3, 0.3, 0.3);
        p.serverLevel().sendParticles(JiaQiu.GOLD, t.getX(), t.getY(0.6), t.getZ(), 8, 0.3, 0.3, 0.3, 0);
    }

    static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 40 != 3) return;
        apply(p);
        if (!eaten(p)) return;
        for (ItemStack s : p.getInventory().items) if (s.is(Pinky.JIN_GANG_CASE.get())) refresh(p, s);
        if (p.getOffhandItem().is(Pinky.JIN_GANG_CASE.get())) refresh(p, p.getOffhandItem());
    }

    static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        apply(e.getEntity());
    }

    // ------------------------------------------------------------------ Zhi, Yong, Ren: where they're earned

    /** Levels spent at the anvil (the enchanting table takes its levels without asking: onEnchanted). */
    static void onLevels(PlayerXpEvent.LevelChange e) {
        if (e.getLevels() < 0 && e.getEntity() instanceof ServerPlayer p && p.isAlive()) add(p, "zhi", -e.getLevels(), "levels spent");
    }

    static void onEnchanted(net.neoforged.neoforge.event.entity.player.PlayerEnchantItemEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) add(p, "zhi", 1 + e.getEnchantments().size(), "an enchanting");
    }

    static void onBrewed(PlayerBrewedPotionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) add(p, "zhi", 1, "a potion brewed");
    }

    /** A map drawn (an empty map used), a cure begun (a golden apple to a weakened zombie villager), a golem mended. */
    static void onUseItem(PlayerInteractEvent.RightClickItem e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getItemStack().is(Items.MAP)) add(p, "zhi", 2, "a map drawn");
    }

    static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack s = e.getItemStack();
        if (e.getTarget() instanceof ZombieVillager z && s.is(Items.GOLDEN_APPLE) && z.hasEffect(MobEffects.WEAKNESS))
            z.getPersistentData().putUUID("pm_curer", p.getUUID());
        if (e.getTarget() instanceof IronGolem g && s.is(Items.IRON_INGOT) && g.getHealth() < g.getMaxHealth()) add(p, "ren", 1, "a golem mended");
    }

    static void onConverted(LivingConversionEvent.Post e) {
        if (!(e.getEntity() instanceof ZombieVillager z) || !(e.getOutcome() instanceof Villager) || !z.getPersistentData().hasUUID("pm_curer")) return;
        if (z.level().getPlayerByUUID(z.getPersistentData().getUUID("pm_curer")) instanceof ServerPlayer p) add(p, "ren", 8, "a villager cured");
    }

    static void onBred(BabyEntitySpawnEvent e) {
        if (e.getCausedByPlayer() instanceof ServerPlayer p) add(p, "ren", 1, "animals bred");
    }

    /** Hero of the Village: a raid won for them. */
    static void onEffect(MobEffectEvent.Added e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getEffectInstance().is(MobEffects.HERO_OF_THE_VILLAGE)
                && (e.getOldEffectInstance() == null)) add(p, "ren", 15, "a raid won");
    }

    static void onDeath(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        LivingEntity d = e.getEntity();
        if (d instanceof AbstractVillager || d instanceof IronGolem) return;     // (no courage in that)
        if (d.getMaxHealth() >= 150) add(p, "yong", 20, "a great one felled");
        else if (d instanceof Raider r && r.isCaptain()) add(p, "yong", 5, "a raid captain");
        else if (d instanceof Enemy && d.getMaxHealth() >= 30) add(p, "yong", 2, "an elite felled");
    }
}
