package com.slop.projectminecraft.index;

import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.network.MirrorPayload;
import com.slop.projectminecraft.network.Network;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** The Weaver, who minds the loom, and is so glad they came. To whoever's beaten Yan she'll offer the pick of three slips, and
 * once, if they've come away without it, his Identity Card. */
public class Moirai extends IndexMob {
    public static final int TALK = 1;
    /** Ticks of her clip; and between one pick and the next. */
    static final int TALK_T = 84, AGAIN = 12000;
    private int left;
    /** Whom the Mirror's to show his world to once she's done talking, and in how long. */
    @Nullable private UUID shown;
    private int till;
    static final int SAID = 118;

    public Moirai(EntityType<? extends Moirai> type, Level level) {
        super(type, level);
    }

    @Override
    public String figure() {
        return "moirai";
    }

    @Override
    public String clip(int state) {
        return state == TALK ? "talk" : null;
    }

    @Override
    public void setState(int s) {
        super.setState(s);
        left = s == TALK ? TALK_T : 0;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (left > 0 && --left == 0) setState(IDLE);
        if (shown != null && --till <= 0) {
            if (((ServerLevel) level()).getServer().getPlayerList().getPlayer(shown) instanceof ServerPlayer p) Network.sendTo(p, MirrorPayload.showVision(Identity.INDEX));
            shown = null;
        }
        Player p = level().getNearestPlayer(this, 12);
        if (p != null) getLookControl().setLookAt(p, 10, 20);
    }

    @Override
    protected InteractionResult mobInteract(Player who, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(who instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (!Loom.in(level()) || !Loom.beaten(p)) return InteractionResult.PASS;
        if (lacks(p) && !IndexData.data(p).getBoolean("card")) {
            gift(p);
            return InteractionResult.CONSUME;
        }
        long had = IndexData.data(p).getLong("picked"), now = level().getGameTime();
        int line = had > 0 && now - had < AGAIN && now >= had ? 9 + 1 : 8;                       // (never 9: that's the banner)
        if (line == 8 && !Choices.may(p)) return InteractionResult.CONSUME;
        Loom.say(p.serverLevel(), getEyePosition(), Loom.MOIRAI, line);
        setState(TALK);
        if (line == 8) Choices.offer(p, false);
        return InteractionResult.CONSUME;
    }

    /** Whether they've neither the Messenger's Identity nor its card on them. */
    static boolean lacks(ServerPlayer p) {
        return (Identity.extracted(p) & (1 << Identity.INDEX)) == 0 && p.getInventory().countItem(Index.INDEX_CARD.get()) == 0;
    }

    /** His card, for whoever beat him before he had one to drop (or left it lying); and the Mirror shows them the world it's from. */
    private void gift(ServerPlayer p) {
        IndexData.edit(p, t -> t.putBoolean("card", true));
        Loom.say(p.serverLevel(), getEyePosition(), Loom.MOIRAI, 11);
        setState(TALK);
        ItemStack card = new ItemStack(Index.INDEX_CARD.get());
        if (!p.getInventory().add(card)) p.drop(card, false);
        Members.sound(p, ModSounds.INDEX_PAGE.get(), 1f, 1f);
        if (Identity.sawVision(p, Identity.INDEX)) return;
        Identity.markVision(p, Identity.INDEX);
        shown = p.getUUID();
        till = SAID;
    }
}
