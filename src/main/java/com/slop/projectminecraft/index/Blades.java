package com.slop.projectminecraft.index;

import com.slop.projectminecraft.network.FxPayload;
import com.slop.projectminecraft.network.Network;
import com.slop.projectminecraft.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Things that land on a mark some time after it's drawn: the Distorted Blade, a Baleful Brand. (What they look like: client/index/YanFx.) */
public final class Blades {
    private Blades() {}

    /** FxPayload.INDEX_FX, past the Proxies' own: the blade; a brand; a chain thrown (to pos2, so many ticks from now); an order (from him to pos2; size: which, from 0.1); ink to stand on; a burst of what's inside him; letters left hanging round someone (pos2: a step the way they face) till they burst. */
    public static final int FX_BLADE = 7, FX_BRAND = 8, FX_CHAIN = 10, FX_ORDER = 11, FX_BLOT = 12, FX_FLASH = 13, FX_LETTERS = 14;
    /** Ticks from the mark to the blow. */
    public static final int BLADE_T = 26, BRAND_T = 20;
    public static final double BLADE_R = 3.1, BRAND_R = 2.4;

    private static final class Falling {
        final ServerLevel level;
        final Consumer<ServerLevel> land;
        int left;

        Falling(ServerLevel level, int left, Consumer<ServerLevel> land) {
            this.level = level;
            this.left = left;
            this.land = land;
        }
    }

    static final List<Falling> FALLING = new ArrayList<>();

    public static void after(ServerLevel sl, int ticks, Consumer<ServerLevel> f) {
        FALLING.add(new Falling(sl, ticks, f));
    }

    public static void fx(ServerLevel sl, int what, Vec3 at, Vec3 to, double size) {
        Network.sendNear(sl, at, 72, FxPayload.at(FxPayload.INDEX_FX, at).to(to).data(what | (int) Math.round(size * 10) << 4));
    }

    public static void shake(ServerLevel sl, Vec3 at, double r, double trauma) {
        for (ServerPlayer p : sl.getPlayers(p -> p.distanceToSqr(at) < r * r)) Network.sendTo(p, FxPayload.at(FxPayload.SHAKE, at).to(new Vec3(trauma, 0, 0)));
    }

    public static List<LivingEntity> round(ServerLevel sl, Vec3 at, double r, double high, Predicate<LivingEntity> foe) {
        return sl.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r + 1, high, r + 1), e -> foe.test(e) && Math.hypot(e.getX() - at.x, e.getZ() - at.z) - e.getBbWidth() / 2 <= r);
    }

    /** The Distorted Blade, down on {@code at} (a floor): {@code hit} everyone who's still there. */
    public static void blade(ServerLevel sl, Vec3 at, Predicate<LivingEntity> foe, Consumer<LivingEntity> hit) {
        fx(sl, FX_BLADE, at, at, BLADE_R);
        sl.playSound(null, at.x, at.y, at.z, ModSounds.INDEX_BLADE_CALL.get(), SoundSource.HOSTILE, 1.2f, 1f);
        after(sl, BLADE_T, l -> {
            l.playSound(null, at.x, at.y, at.z, ModSounds.INDEX_BLADE_FALL.get(), SoundSource.HOSTILE, 1.9f, 1f);
            l.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 0.3, at.z, 60, 1.4, 0.3, 1.4, 0.12);
            shake(l, at, 20, 0.55);
            for (LivingEntity e : round(l, at, BLADE_R, 5, foe)) hit.accept(e);
        });
    }

    static void brand(ServerLevel sl, Vec3 at, Predicate<LivingEntity> foe, Consumer<LivingEntity> hit) {
        fx(sl, FX_BRAND, at, at, BRAND_R);
        sl.playSound(null, at.x, at.y, at.z, ModSounds.INDEX_BRAND.get(), SoundSource.HOSTILE, 1.3f, 1f);
        after(sl, BRAND_T, l -> {
            l.playSound(null, at.x, at.y, at.z, ModSounds.INDEX_BRAND_BURST.get(), SoundSource.HOSTILE, 1.4f, 1f);
            for (LivingEntity e : round(l, at, BRAND_R, 4, foe)) hit.accept(e);
        });
    }

    static void onLevelTick(LevelTickEvent.Post e) {
        if (FALLING.isEmpty() || !(e.getLevel() instanceof ServerLevel sl)) return;
        for (Falling f : List.copyOf(FALLING)) if (f.level == sl && --f.left <= 0) {
            FALLING.remove(f);
            f.land.accept(sl);
        }
    }
}
