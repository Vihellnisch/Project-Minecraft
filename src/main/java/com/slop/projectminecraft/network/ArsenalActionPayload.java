package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Client -> server for the worn Black Silence: the wheel and the empty-handed attack. */
public record ArsenalActionPayload(byte action, double x, double y, double z, int[] ints, float[] floats) implements CustomPacketPayload {
    public static final byte GLOVE_SELECT = 5;   // ints = [weapon, or -1 toggle random, or -2 Furioso] (Black Silence wheel)
    public static final byte GLOVE_ATTACK = 6;   // an empty-handed attack with the worn Black Silence
    public static final byte CLAW_SELECT = 7;    // ints = [serum] (the Handmade Claw's wheel)
    public static final byte VERG_CHOICE = 8;    // ints = [Vergilius id, 1 = draw, 0 = show him the hitlist]
    public static final byte GLADIUS_SELECT = 9; // ints = [skill] (the gladius's wheel)
    public static final byte EYE_SLOT = 10;      // swap the carried stack with the eye slot (inventory screen)
    public static final byte WARP_STRUGGLE = 12; // (no data) the victim moved while Serum W held them
    public static final byte GIFT_SLOT = 14;
    public static final byte PDA_SLOT = 21;      // (no data) swap the carried LCB-PDA with its slot (inventory screen)
    public static final byte FELL_SUMMON = 15;   // (no data) Summon Targets, the Fell Bullet resonance's ability key     // ints = [slot]: swap the carried stack with that gift slot (the abnormalities' gifts)
    public static final byte ECSTASY_DASH = 16;
    public static final byte TOAD_REVERB = 22;   // (no data) Cavernous Wailing resonance's Amplitude Conversion: Reverb, on the ability key
    public static final byte BLIND_OBSESSION = 20; // (no data) Blind Obsession resonance's Ishmael's E.G.O, on the ability key
    public static final byte SMILE_SCREECH = 19;   // (no data) Smile resonance's Horrid Screech (stage 2), on the ability key
    public static final byte SCORCHED_STRIKE = 18; // (no data) Fourth Match Flame resonance's Strike the Match, on the ability key
    public static final byte ONESIN_CONFESS = 17; // (no data) Penitence resonance's Confession, on the ability key  // (no data) the Ecstasy resonance's dash, on the ability key
    public static final byte EYE_LOOK = 11;      // ints = [glow 1/0, face mask low 32 bits, high 32 bits] (the eyes' look)

    public static final Type<ArsenalActionPayload> TYPE = new Type<>(ProjectMinecraft.id("arsenal_action"));
    public static final StreamCodec<FriendlyByteBuf, ArsenalActionPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeByte(p.action);
                buf.writeDouble(p.x);
                buf.writeDouble(p.y);
                buf.writeDouble(p.z);
                buf.writeVarInt(p.ints.length);
                for (int i : p.ints) buf.writeVarInt(i + 1);
                buf.writeVarInt(p.floats.length);
                for (float f : p.floats) buf.writeFloat(f);
            },
            buf -> {
                byte action = buf.readByte();
                double x = buf.readDouble(), y = buf.readDouble(), z = buf.readDouble();
                int n = Math.min(buf.readVarInt(), 64);
                int[] ints = new int[n];
                for (int i = 0; i < n; i++) ints[i] = buf.readVarInt() - 1;
                int m = Math.min(buf.readVarInt(), 96);
                float[] floats = new float[m];
                for (int i = 0; i < m; i++) floats[i] = buf.readFloat();
                return new ArsenalActionPayload(action, x, y, z, ints, floats);
            });

    public static ArsenalActionPayload of(byte action) {
        return new ArsenalActionPayload(action, 0, 0, 0, new int[0], new float[0]);
    }

    public static ArsenalActionPayload at(byte action, Vec3 v, int... ints) {
        return new ArsenalActionPayload(action, v.x, v.y, v.z, ints, new float[0]);
    }

    public Vec3 pos() {
        return new Vec3(x, y, z);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
