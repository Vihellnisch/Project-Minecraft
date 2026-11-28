package com.slop.projectminecraft.abno.siltcurrent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Blind Obsession's workings, worn and held:
 * <ul>
 * <li>The suit (cap, coat, trousers), each piece: -20% White, -15% Red, -10% Black; Pale untouched.</li>
 * <li>Abyssal Pressure (the coat): wet (in water, in rain, in the Siltcurrent's flood, in Rainbow Sea) you hit harder and move
 * faster.</li>
 * <li>Born of the Deep (coat and trousers): under water you breathe, see, swim and mine as on land.</li>
 * <li>The anchor at full Charge: its blows a third harder, and what they hit Sinks.</li>
 * <li>The gift (the tubes on your back): you and your allies near you breathe under water (and in the flood); a heavy blow
 * shatters a tube instead of hurting you, its shards cutting what's near (they grow back, one every half minute); and their
 * light lights the dark where you stand.</li>
 * </ul>
 */
public final class BlindObsession {
    private BlindObsession() {}

    public static final int TUBES = 6, REGROW = 600;
    public static final float BRITTLE_FROM = 6;

    static int pieces(LivingEntity e) {
        return (e.getItemBySlot(EquipmentSlot.HEAD).is(SiltItems.CAP.get()) ? 1 : 0) + (e.getItemBySlot(EquipmentSlot.CHEST).is(SiltItems.COAT.get()) ? 1 : 0)
                + (e.getItemBySlot(EquipmentSlot.LEGS).is(SiltItems.TROUSERS.get()) ? 1 : 0);
    }

    static boolean coat(LivingEntity e) {
        return e.getItemBySlot(EquipmentSlot.CHEST).is(SiltItems.COAT.get());
    }

    // ------------------------------------------------------------------ blows taken and given

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent e) {
        LivingEntity v = e.getEntity();
        DamageSource src = e.getSource();
        // the anchor lit: a third harder, and it drags what it hits down
        if (src.getEntity() instanceof ServerPlayer a && src.getDirectEntity() == a && Anchor.glowing(a)) e.setAmount(e.getAmount() * Anchor.GLOW_DAMAGE);
        if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || src.is(DamageTypes.STARVE) || src.is(DamageTypes.DROWN)) return;
        // the tubes: a heavy blow shatters one instead
        if (v instanceof ServerPlayer p && SiltItems.wearsGift(p) && e.getAmount() >= BRITTLE_FROM && tubes(p) > 0 && src.getEntity() != p
                && p.invulnerableTime <= 10 && !p.isDamageSourceBlocked(src)) {
            shatterTube(p, src);
            e.setCanceled(true);
            return;
        }
        int n = pieces(v);
        if (n == 0) return;
        boolean black = src.is(DamageTypes.WITHER) || src.is(DamageTypes.WITHER_SKULL);
        boolean white = src.is(DamageTypes.MAGIC) || src.is(DamageTypes.INDIRECT_MAGIC);
        boolean pale = !white && !black && src.is(DamageTypeTags.BYPASSES_ARMOR);
        float k = pale ? 1f : black ? 1f - 0.10f * n : white ? 1f - 0.20f * n : 1f - 0.15f * n;
        e.setAmount(e.getAmount() * k);
    }

    /** The lit anchor's blow landed: it drags what it hit down. */
    @SubscribeEvent
    public static void onDamaged(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e) {
        DamageSource src = e.getSource();
        if (e.getNewDamage() > 0 && src.getEntity() instanceof ServerPlayer a && src.getDirectEntity() == a && Anchor.glowing(a))
            SiltEffects.sink(e.getEntity(), 2, a);
    }

    /** The swing's strength as it began (vanilla resets it before the weapon hears of the hit): a half-charged swing builds nothing. */
    @SubscribeEvent
    public static void onAttack(net.neoforged.neoforge.event.entity.player.AttackEntityEvent e) {
        if (e.getEntity().getMainHandItem().getItem() instanceof Anchor) Anchor.SWING.put(e.getEntity().getUUID(), e.getEntity().getAttackStrengthScale(0.5f));
    }

    // ------------------------------------------------------------------ the tubes

    public static int tubes(Player p) {
        var t = p.getPersistentData();
        return t.contains("SiltTubes") ? t.getInt("SiltTubes") : TUBES;
    }

    static void setTubes(Player p, int n) {
        p.getPersistentData().putInt("SiltTubes", n);
        p.getPersistentData().putLong("SiltTubeAt", p.level().getGameTime());
    }

    static void shatterTube(ServerPlayer p, DamageSource src) {
        int left = tubes(p) - 1;
        setTubes(p, left);
        p.invulnerableTime = 20;
        ServerLevel level = p.serverLevel();
        level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.BLIND_SHATTER.get(), SoundSource.PLAYERS, 1.2f, 1f);
        level.sendParticles(ParticleTypes.GLOW, p.getX(), p.getY() + 1.4, p.getZ(), 30, 0.5, 0.5, 0.5, 0.2);
        level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.4, p.getZ(), 12, 0.4, 0.4, 0.4, 0.15);
        // its shards fly out and cut what's near
        for (LivingEntity o : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(3), o -> o != p && o.isAlive() && !o.isAlliedTo(p)
                && !(o instanceof Player) && !(o instanceof net.minecraft.world.entity.decoration.ArmorStand)
                && !(o instanceof net.minecraft.world.entity.OwnableEntity ow && p.getUUID().equals(ow.getOwnerUUID())))) {
            o.invulnerableTime = 0;
            o.hurt(com.slop.projectminecraft.registry.ModDamageTypes.source(level, DamageTypes.THORNS, null, p), 4);
        }
        p.displayClientMessage(Component.literal("A tube shatters instead (" + left + "/" + TUBES + " left)").withStyle(ChatFormatting.AQUA), true);
    }

    // ------------------------------------------------------------------ worn, each tick

    static final Map<UUID, BlockPos> LIGHTS = new HashMap<>();

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ServerLevel level = p.serverLevel();
        boolean gift = SiltItems.wearsGift(p);
        lantern(p, level, gift && p.isAlive() && !p.isSpectator());
        if (p.tickCount % 10 != 0) return;
        boolean wet = p.isInWaterRainOrBubble() || level.getBlockState(p.blockPosition()).is(com.slop.projectminecraft.abno.dreaming.DreamingBlocks.RAINBOW_SEA.get())
                || com.slop.projectminecraft.siltcurrent.SiltServer.floodedAt(p);
        if (coat(p) && wet) {
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 30, 0, true, false, true));
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 30, 0, true, false, true));
        }
        if (coat(p) && p.getItemBySlot(EquipmentSlot.LEGS).is(SiltItems.TROUSERS.get()) && p.isInWater())
            p.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, 40, 0, true, false, true));
        if (gift) {
            // breathing: you and your allies near you
            for (Player o : level.getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(8), o -> o == p || o.isAlliedTo(p) || p.getTeam() == null))
                o.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 60, 0, true, false, true));
            // a tube grows back now and then
            int n = tubes(p);
            if (n < TUBES && level.getGameTime() - p.getPersistentData().getLong("SiltTubeAt") > REGROW) {
                setTubes(p, n + 1);
                p.displayClientMessage(Component.literal("A tube grows back (" + (n + 1) + "/" + TUBES + ")").withStyle(ChatFormatting.DARK_AQUA), true);
            }
            if (p.tickCount % 20 == 0)
                level.sendParticles(ParticleTypes.GLOW, p.getX(), p.getY() + 1.6, p.getZ(), 1, 0.4, 0.3, 0.4, 0.01);
        }
    }

    /** The tubes light where you stand: an unseen light block at your head, moved as you move (only ever into air). */
    static void lantern(ServerPlayer p, ServerLevel level, boolean on) {
        BlockPos had = LIGHTS.get(p.getUUID());
        BlockPos want = on ? BlockPos.containing(p.getEyePosition()) : null;
        if (want != null && !level.getBlockState(want).isAir() && !want.equals(had)) want = null;
        if (java.util.Objects.equals(had, want)) return;
        if (had != null && level.isLoaded(had) && level.getBlockState(had).is(Blocks.LIGHT)) level.setBlock(had, Blocks.AIR.defaultBlockState(), 2);
        if (want != null) {
            level.setBlock(want, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 13), 2);
            LIGHTS.put(p.getUUID(), want.immutable());
        } else LIGHTS.remove(p.getUUID());
    }

    static void putOut(Player pl) {
        if (!(pl instanceof ServerPlayer p)) return;
        BlockPos had = LIGHTS.remove(p.getUUID());
        if (had != null && p.serverLevel().isLoaded(had) && p.serverLevel().getBlockState(had).is(Blocks.LIGHT))
            p.serverLevel().setBlock(had, Blocks.AIR.defaultBlockState(), 2);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        putOut(e.getEntity());
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        BlockPos had = LIGHTS.remove(e.getEntity().getUUID());
        if (had != null && e.getEntity() instanceof ServerPlayer p && p.server.getLevel(e.getFrom()) instanceof ServerLevel from
                && from.isLoaded(had) && from.getBlockState(had).is(Blocks.LIGHT)) from.setBlock(had, Blocks.AIR.defaultBlockState(), 2);
    }

    @SubscribeEvent
    public static void onStopping(net.neoforged.neoforge.event.server.ServerStoppingEvent e) {
        for (ServerPlayer p : e.getServer().getPlayerList().getPlayers()) putOut(p);
        LIGHTS.clear();
    }

    @SubscribeEvent
    public static void onDeath(net.neoforged.neoforge.event.entity.living.LivingDeathEvent e) {
        if (e.getEntity() instanceof Player p) putOut(p);
    }
}
