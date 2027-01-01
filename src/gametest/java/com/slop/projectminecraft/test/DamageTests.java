package com.slop.projectminecraft.test;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.AbnoItems;
import com.slop.projectminecraft.abno.DarkFlame;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/** ./gradlew runGameTestServer : damage that must stay a number, whatever multiplies it. */
@GameTestHolder(ProjectMinecraft.MODID)
@PrefixGameTestTemplate(false)
public class DamageTests {
    /** Somebody made up, but on the real way in: saved data, login event and all. */
    private static ServerPlayer join(GameTestHelper t, String name) {
        MinecraftServer server = t.getLevel().getServer();
        var who = new GameProfile(UUIDUtil.createOfflinePlayerUUID(name), name);
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        var cookie = CommonListenerCookie.createInitial(who, false);
        ServerPlayer p = new ServerPlayer(server, t.getLevel(), who, cookie.clientInformation());
        server.getPlayerList().placeNewPlayer(connection, p, cookie);
        p.setGameMode(GameType.SURVIVAL);
        Vec3 at = t.absoluteVec(new Vec3(3.5, 2, 3.5));
        p.teleportTo(t.getLevel(), at.x, at.y, at.z, 0, 0);
        return p;
    }

    private static void dies(GameTestHelper t, LivingEntity e, String how) {
        e.kill();
        float hp = e.getHealth();
        t.assertTrue(hp == 0 && e.isDeadOrDying(), how + ": /kill left health " + hp + ", absorption " + e.getAbsorptionAmount());
        t.succeed();
    }

    private static void leave(ServerPlayer p) {
        p.server.getPlayerList().remove(p);
    }

    @GameTest(template = "empty")
    public static void killWithoutGear(GameTestHelper t) {
        ServerPlayer p = join(t, "plain");
        try { dies(t, p, "no gear"); } finally { leave(p); }
    }

    @GameTest(template = "empty")
    public static void killInMagicBulletSuit(GameTestHelper t) {
        ServerPlayer p = join(t, "suit");
        p.setItemSlot(EquipmentSlot.CHEST, AbnoItems.MAGIC_BULLET_SUIT.get().getDefaultInstance());
        try { dies(t, p, "Magic Bullet suit"); } finally { leave(p); }
    }

    @GameTest(template = "empty")
    public static void killWhileFragile(GameTestHelper t) {
        ServerPlayer p = join(t, "fragile");
        p.addEffect(new MobEffectInstance(DarkFlame.FRAGILE, 200, 2));
        try { dies(t, p, "Fragile III"); } finally { leave(p); }
    }

    @GameTest(template = "empty")
    public static void killFragileMob(GameTestHelper t) {
        LivingEntity pig = t.spawn(EntityType.PIG, new BlockPos(3, 2, 3));
        pig.addEffect(new MobEffectInstance(DarkFlame.FRAGILE, 200, 0));
        dies(t, pig, "Fragile pig");
    }

    /** The guard may not touch the suit's weakness itself. */
    @GameTest(template = "empty")
    public static void suitStillWeak(GameTestHelper t) {
        LivingEntity zombie = t.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 2, 3));
        zombie.setItemSlot(EquipmentSlot.CHEST, AbnoItems.MAGIC_BULLET_SUIT.get().getDefaultInstance());
        float before = zombie.getHealth();
        zombie.hurt(zombie.damageSources().fellOutOfWorld(), 4);
        t.assertTrue(Math.abs(before - zombie.getHealth() - 6) < 0.01f, "4 armour-ignoring damage took " + (before - zombie.getHealth()) + ", not 6");
        t.succeed();
    }

    /** As it happened: they leave like that, it's saved like that, and they join again. */
    @GameTest(template = "empty")
    public static void brokenHealthHeals(GameTestHelper t) {
        ServerPlayer p = join(t, "broken");
        p.setHealth(Float.NaN);
        p.setAbsorptionAmount(Float.NaN);
        t.assertTrue(Float.isNaN(p.getHealth()) && Float.isNaN(p.getAbsorptionAmount()), "the test couldn't break the health");
        leave(p);
        p = join(t, "broken");
        try {
            t.assertTrue(p.getHealth() == p.getMaxHealth() && p.getAbsorptionAmount() == 0, "joined with health " + p.getHealth() + ", absorption " + p.getAbsorptionAmount());
        } finally { leave(p); }
        t.succeed();
    }
}
