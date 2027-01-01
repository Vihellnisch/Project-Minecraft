package com.slop.projectminecraft.index;

import com.slop.projectminecraft.pinky.PinkyData;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;

/**
 * What the Index has on a player, kept through death: whether they're a <b>member</b>, their <b>grace</b> (0-9) and <b>karma</b>
 * (0-100), how many Prescripts they've <b>obeyed</b> and <b>failed</b>, ticks till the <b>next</b>, the one that's open, and what the
 * Proselytes have <b>taken</b> off them. What of it others see (and the client) is {@link #STANDING}.
 */
public final class IndexData {
    private IndexData() {}

    public static final int MOST_GRACE = 9, MOST_KARMA = 100;
    static final int[] CLOAK_AT = {3, 10, 25};

    static final Supplier<AttachmentType<CompoundTag>> DATA = PinkyData.ATTACHMENTS.register("index",
            () -> AttachmentType.builder(() -> new CompoundTag()).serialize(CompoundTag.CODEC).copyOnDeath().build());
    /** Everyone's client has it: the cloak (0-3), grace &lt;&lt; 4, karma &lt;&lt; 8, member &lt;&lt; 16. */
    static final Supplier<AttachmentType<Integer>> STANDING = PinkyData.ATTACHMENTS.register("index_standing", () -> AttachmentType.builder(() -> 0).sync(ByteBufCodecs.VAR_INT).build());

    static void init() {}

    static CompoundTag data(Player p) {
        return p.getData(DATA);
    }

    static void edit(ServerPlayer p, Consumer<CompoundTag> f) {
        CompoundTag t = data(p).copy();
        f.accept(t);
        p.setData(DATA, t);
    }

    public static boolean member(Player p) {
        return data(p).getBoolean("member");
    }

    public static int grace(Player p) {
        return data(p).getInt("grace");
    }

    public static int karma(Player p) {
        return data(p).getInt("karma");
    }

    public static int obeyed(Player p) {
        return data(p).getInt("obeyed");
    }

    public static int failed(Player p) {
        return data(p).getInt("failed");
    }

    public static void setGrace(ServerPlayer p, int n) {
        edit(p, t -> t.putInt("grace", Mth.clamp(n, 0, MOST_GRACE)));
        show(p);
    }

    static int cloak(Player p) {
        int n = obeyed(p), c = 0;
        while (c < CLOAK_AT.length && n >= CLOAK_AT[c]) c++;
        return c;
    }

    public static int standing(Player p) {
        return p.getData(STANDING);
    }

    /** Tells the clients, if anything's changed. */
    static void show(ServerPlayer p) {
        int s = member(p) ? cloak(p) | grace(p) << 4 | karma(p) << 8 | 1 << 16 : 0;
        if (p.getData(STANDING) != s) p.setData(STANDING, s);
        IndexAdvancements.look(p);
    }

    // ------------------------------------------------------------------ the one that's open

    static void save(ServerPlayer p, PrescriptTracker.Live l) {
        edit(p, t -> {
            t.remove("open");
            if (l.open == null) return;
            CompoundTag o = write(l.open);
            o.putBoolean("read", l.read);
            o.putInt("delivered", l.sinceDelivery);
            if (l.helping != null) o.putUUID("helping", l.helping);
            t.put("open", o);
        });
    }

    static PrescriptTracker.Live load(ServerPlayer p) {
        PrescriptTracker.Live l = new PrescriptTracker.Live();
        if (!data(p).contains("open", Tag.TAG_COMPOUND)) return l;
        CompoundTag o = data(p).getCompound("open");
        l.open = read(o);
        l.stepWas = l.open.at;
        l.read = o.getBoolean("read");
        l.sinceDelivery = o.getInt("delivered");
        if (o.hasUUID("helping")) l.helping = o.getUUID("helping");
        return l;
    }

    static CompoundTag write(Prescript q) {
        CompoundTag o = new CompoundTag();
        o.putLong("id", q.id);
        o.putString("kind", q.kind.name());
        o.putString("text", q.text);
        o.putString("forbid", q.forbid);
        o.putString("who", q.who);
        ListTag says = new ListTag();
        for (String s : q.says) says.add(StringTag.valueOf(s));
        o.put("says", says);
        o.putInt("limit", q.limit);
        o.putInt("grace", q.grace);
        o.putBoolean("cruel", q.cruel);
        o.putBoolean("forged", q.forged);
        o.putBoolean("atonement", q.atonement);
        o.putInt("at", q.at);
        o.putInt("left", q.left);
        o.putDouble("progress", q.progress);
        ListTag steps = new ListTag();
        for (Prescript.Step s : q.steps) {
            CompoundTag c = new CompoundTag();
            c.putString("act", s.act());
            c.putString("target", s.target());
            c.putInt("n", s.n());
            ListTag conds = new ListTag();
            for (String x : s.conds()) conds.add(StringTag.valueOf(x));
            c.put("conds", conds);
            steps.add(c);
        }
        o.put("steps", steps);
        return o;
    }

    static Prescript read(CompoundTag o) {
        List<Prescript.Step> steps = new ArrayList<>();
        for (Tag t : o.getList("steps", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            List<String> conds = new ArrayList<>();
            for (Tag x : c.getList("conds", Tag.TAG_STRING)) conds.add(x.getAsString());
            steps.add(new Prescript.Step(c.getString("act"), c.getString("target"), c.getInt("n"), conds));
        }
        Prescript.Kind kind;
        try {
            kind = Prescript.Kind.valueOf(o.getString("kind"));
        } catch (IllegalArgumentException e) {
            kind = Prescript.Kind.PLAIN;
        }
        Prescript q = new Prescript(o.getLong("id"), kind, o.getString("text"), steps, o.getString("forbid"), o.getInt("limit"), o.getInt("grace"), o.getBoolean("cruel"), o.getBoolean("forged"),
                o.getBoolean("atonement"));
        q.who = o.getString("who");
        List<String> says = new ArrayList<>();
        for (Tag t : o.getList("says", Tag.TAG_STRING)) says.add(t.getAsString());
        q.says = says;
        q.at = o.getInt("at");
        q.left = o.getInt("left");
        q.progress = o.getDouble("progress");
        return q;
    }
}
