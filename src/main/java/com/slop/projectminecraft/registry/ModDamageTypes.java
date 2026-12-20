package com.slop.projectminecraft.registry;

import com.slop.projectminecraft.ProjectMinecraft;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/** Damage types are data driven: see data/projectminecraft/damage_type/*.json. */
public final class ModDamageTypes {
    private ModDamageTypes() {}

    public static final ResourceKey<DamageType> ULTIMATE = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectMinecraft.id("ultimate"));
    /** Serum W's slashes: through armour. */
    /** Dark Flame burn: not fire (nothing is immune), through armour, enchantments and Resistance. */
    public static final ResourceKey<DamageType> DARK_FLAME = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectMinecraft.id("dark_flame"));
    /** Der Fluchschütze's bullets (projectiles; armour and shields count). */
    public static final ResourceKey<DamageType> FELL_BULLET = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectMinecraft.id("fell_bullet"));
    /** His heavy aimed shots: through armour and shields. */
    public static final ResourceKey<DamageType> FELL_BULLET_TRUE = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectMinecraft.id("fell_bullet_true"));
    /** Bleed: the wound opens when you attack (through armour). */
    public static final ResourceKey<DamageType> BLEED = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectMinecraft.id("bleed"));
    /** The Dreaming Current's sea: Red damage (armour counts). */
    public static final ResourceKey<DamageType> DRUGGED = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectMinecraft.id("drugged"));
    /** Reverb, Cavernous Wailing's resonance: the croak itself (through armour, enchantments and Resistance). */
    public static final ResourceKey<DamageType> SONIC = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectMinecraft.id("sonic"));
    /** Burn (the Thumb's): not fire, through armour. */
    public static final ResourceKey<DamageType> BURN = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectMinecraft.id("burn"));
    public static final ResourceKey<DamageType> CLAW_WARP = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectMinecraft.id("claw_warp"));

    public static DamageSource source(Level level, ResourceKey<DamageType> key, @Nullable Entity direct, @Nullable Entity causing) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(key), direct, causing);
    }
}
