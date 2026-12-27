package com.slop.projectminecraft.abno;

import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The server stopped (a singleplayer world closed): every static map of the abnormalities' state is emptied, so nothing of
 * that world (cooldowns counted in its game time, pending swings, marks, locks) carries into the next one opened.
 */
public final class ServerReset {
    private ServerReset() {}

    public static void onStopped(ServerStoppedEvent e) {
        WorkConsoleBlockEntity.WORKING.clear();
        com.slop.projectminecraft.middle.MiddleSpawns.clearStatics();
        com.slop.projectminecraft.thumb.ThumbSpawns.clearStatics();
        com.slop.projectminecraft.ring.RufoHunt.reset();
        com.slop.projectminecraft.index.PrescriptTracker.clearStatics();
        com.slop.projectminecraft.index.Loom.clearStatics();
        com.slop.projectminecraft.index.PrescriptTracker.clearSpawns();
        com.slop.projectminecraft.ring.Corridor.clearStatics();
        com.slop.projectminecraft.thumb.LeiHengDebt.clearStatics();
        com.slop.projectminecraft.thumb.ThumbGear.clearStatics();
        FreischutzFight.LOCKED.clear();
        MagicBulletRifle.MARKING.clear();
        MagicBulletRifle.REQUESTED.clear();
        FellBulletRifle.REFILLED.clear();
        FellGear.LAST_FIGHT.clear();
        FellGear.SUMMON_READY.clear();
        FellGear.LAST_HURT.clear();
        FellGear.CRIT_UNTIL.clear();
        AbnoGear.clearLater();
        com.slop.projectminecraft.abno.dreaming.DreamingGear.clearStatics();
        com.slop.projectminecraft.abno.dreaming.EcstasyShots.clearStatics();
        com.slop.projectminecraft.abno.onesin.OneSinGear.clearStatics();
        com.slop.projectminecraft.abno.scorched.MatchStrike.clearStatics();
        com.slop.projectminecraft.abno.mountain.MountainProfile.clearStatics();
        com.slop.projectminecraft.abno.mountain.SmileResonance.clearStatics();
        com.slop.projectminecraft.abno.siltcurrent.BlindResonance.clearStatics();
        com.slop.projectminecraft.abno.siltcurrent.Anchor.clearStatics();
        com.slop.projectminecraft.abno.toad.CavernousGear.clearStatics();
        com.slop.projectminecraft.abno.toad.CroohooResonance.clearStatics();
        com.slop.projectminecraft.siltcurrent.SiltServer.clearStatics();
        com.slop.projectminecraft.toad.ToadServer.clearStatics();
        com.slop.projectminecraft.identity.WildHuntKit.clearStatics();
        com.slop.projectminecraft.identity.BusCalls.clearStatics();
        com.slop.projectminecraft.identity.ThreadRuns.clearStatics();
        com.slop.projectminecraft.identity.MiddleKit.clearStatics();
        com.slop.projectminecraft.identity.ThumbKit.clearStatics();
        com.slop.projectminecraft.identity.RingKit.clearStatics();
        com.slop.projectminecraft.identity.PinkyKit.clearStatics();
        com.slop.projectminecraft.identity.IndexKit.clearStatics();
        com.slop.projectminecraft.abno.Enkephalin.clearStatics();
    }
}
