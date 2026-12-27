package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** One-shot visual effect: a type, a position, an optional second position/direction and an int of extra data. */
public record FxPayload(byte fx, double x, double y, double z, double x2, double y2, double z2, int data) implements CustomPacketPayload {
    public static final byte BOSS_SAY = 60;
    public static final byte MIDDLE_FLASH = 64;        // MY HAIR COUPONS!!!'s purple screen flash for anyone near pos
    public static final byte MIDDLE_SHATTER = 65;      // ...and the ground shattering round pos (gold shockwave, shake)
    public static final byte MIDDLE_MARKS = 66;        // your Vendetta Marks (data) for the HUD
    public static final byte MIDDLE_ARC = 68;
    public static final byte THUMB_ROUNDS = 69;        // Lei Heng's rounds for the HUD (data: rounds, savage << 5, your prey bit << 10, on << 11; 0 = off)          // the Big Brother's purple-arc spin kick at pos, facing pos2
    public static final byte RING_BURST = 71;          // Burst Forth's cutscene: pos = where they stood, pos2 = their feet, data = their (the caster's) id
    public static final byte LORD_FX = 72;            // the Lord of Hongyuan's crescents, pillars and rings (client/pinky/LordFx): pos, pos2 = facing, data = PinkyKit.fxAt's
    public static final byte INDEX_FX = 73;           // the Proxies' petals, rings, slams and hits (client/index/ProxyFx): pos, pos2 = facing, data = Proxy.FX_* | size x 10 << 4
    public static final byte YAN_SCENE = 74;          // Yan comes apart, or it's over (client/index/YanScenes): pos = his feet, pos2 = facing, data = Loom.SCENE_*
    public static final byte THUMB_FLURRY = 70;        // the Flurry's cutscene: pos = where they stood, pos2 = their feet, data = their (the caster's) id
    public static final byte MIDDLE_KICK = 67;         // Ricardo's fire-ring kick at pos
    public static final byte MIDDLE_CRASH = 63;        // Ricardo coming down out of the sky (MiddleClient.crash): pos = where
    public static final byte DASH = 62;                 // your own dash (Ecstasy's): pos2 = flat direction, data = ticks of push
    public static final byte SHAKE = 61;                // camera shake for whoever gets it: pos2.x = trauma (0-1)             // pos = boss eyes, pos2.x = speaker (BossClient), data = line (Roland.LINE_*)

    public static final Type<FxPayload> TYPE = new Type<>(ProjectMinecraft.id("fx"));
    public static final StreamCodec<FriendlyByteBuf, FxPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeByte(p.fx);
                buf.writeDouble(p.x);
                buf.writeDouble(p.y);
                buf.writeDouble(p.z);
                buf.writeDouble(p.x2);
                buf.writeDouble(p.y2);
                buf.writeDouble(p.z2);
                buf.writeInt(p.data);
            },
            buf -> new FxPayload(buf.readByte(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readInt()));

    public static FxPayload at(byte fx, Vec3 pos) {
        return new FxPayload(fx, pos.x, pos.y, pos.z, 0, 0, 0, 0);
    }

    public FxPayload to(Vec3 second) {
        return new FxPayload(fx, x, y, z, second.x, second.y, second.z, data);
    }

    public FxPayload data(int value) {
        return new FxPayload(fx, x, y, z, x2, y2, z2, value);
    }

    public Vec3 pos() {
        return new Vec3(x, y, z);
    }

    public Vec3 pos2() {
        return new Vec3(x2, y2, z2);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
