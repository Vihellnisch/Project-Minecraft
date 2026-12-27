package com.slop.projectminecraft.index;

import com.slop.projectminecraft.identity.Identity;
import net.minecraft.server.level.ServerPlayer;

/**
 * The Index's advancements (data/projectminecraft/advancement/index, written by tools/gen_index_advancements.py), all given from here. What
 * a player's standing says they've done is looked at whenever that's told to the clients, so whoever did it before there were any
 * gets it too; the rest when it happens.
 */
public final class IndexAdvancements {
    private IndexAdvancements() {}

    public static void grant(ServerPlayer p, String what) {
        com.slop.projectminecraft.finger.FingerAdvancements.award(p, "index/" + what);
    }

    static void look(ServerPlayer p) {
        if (!IndexData.data(p).getBoolean("joined")) return;
        grant(p, "root");
        grant(p, "worn");
        int obeyed = IndexData.obeyed(p), karma = IndexData.karma(p);
        if (obeyed > 0) grant(p, "obeyed");
        if (obeyed >= IndexData.CLOAK_AT[IndexData.CLOAK_AT.length - 1]) grant(p, "cloak");
        if (IndexData.grace(p) >= IndexData.MOST_GRACE) grant(p, "grace");
        if (karma >= Karma.AT[0]) grant(p, "noticed");
        if (karma >= Karma.AT[Karma.AT.length - 1]) grant(p, "pattern");
        if (Loom.beaten(p)) {
            grant(p, "loom");
            grant(p, "yan");
        }
        if ((Identity.synced(p) & 1 << Identity.INDEX) != 0) grant(p, "messenger");
    }
}
