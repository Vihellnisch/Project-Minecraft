package com.slop.projectminecraft.index;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Three slips, and they may have one: from Moirai's own hand, or forged with the {@link ForgerStamp}. */
final class Choices {
    private Choices() {}

    /** Karma for every one forged. */
    static final int FORGERY = 8;

    static final Map<UUID, List<Prescript>> OFFERED = new HashMap<>();

    /** Whether they could do with one; if not, says why. */
    static boolean may(ServerPlayer p) {
        String no = !Blindfold.worn(p) ? "no_blindfold" : PrescriptTracker.live(p).open != null ? "one_open" : null;
        if (no != null) p.displayClientMessage(Component.translatable("msg.projectminecraft.index." + no).withStyle(ChatFormatting.WHITE), true);
        return no == null;
    }

    static void offer(ServerPlayer p, boolean forged) {
        List<Prescript> l = new ArrayList<>();
        PrescriptGrammar.Ctx c = Reading.ctx(p);
        for (int tries = 0; l.size() < 3 && tries < 40; tries++) {
            Prescript q = PrescriptGrammar.write(Members.DICE, c, Prescript.Kind.PLAIN, 1, false, forged);
            if (l.stream().noneMatch(o -> o.steps.get(0).act().equals(q.steps.get(0).act()))) l.add(q);
        }
        OFFERED.put(p.getUUID(), l);
        PacketDistributor.sendToPlayer(p, new IndexNet.Offer(l.stream().map(q -> q.text).toList(), l.stream().map(q -> PrescriptGrammar.limitWords(q.limit)).toList(), forged));
    }

    static void pick(ServerPlayer p, int i) {
        List<Prescript> l = OFFERED.remove(p.getUUID());
        if (l == null || i < 0 || i >= l.size() || !may(p)) return;
        Prescript q = l.get(i);
        Members.give(p, PrescriptTracker.live(p), q, q.forged ? "forged" : "moirai", null);
        if (q.forged) {
            IndexAdvancements.grant(p, "forged");
            Karma.set(p, IndexData.karma(p) + FORGERY);
        }
        else IndexData.edit(p, t -> t.putLong("picked", p.level().getGameTime()));
    }
}
