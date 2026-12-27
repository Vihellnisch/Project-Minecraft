package com.slop.projectminecraft.thumb;

import static com.slop.projectminecraft.tour.TextTour.*;

import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.identity.ThumbKit;
import com.slop.projectminecraft.registry.ModItems;
import java.util.List;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

/** What's written for the Thumb (tour/TextTour runs it). */
public final class ThumbTexts {
    private ThumbTexts() {}

    /** A Soldato of the first rank, three blocks ahead. */
    static void soldato(net.minecraft.server.level.ServerPlayer p) {
        quiet(p);
        p.connection.teleport(p.getX(), p.getY(), p.getZ(), 0, 0);
        ThumbSoldato s = com.slop.projectminecraft.registry.ModEntities.THUMB_SOLDATO.get().create(p.serverLevel());
        s.setRank(1);
        s.setPersistenceRequired();
        s.moveTo(p.getX(), p.getY(), p.getZ() + 2.6, 180, 0);
        p.serverLevel().addFreshEntity(s);
    }

    public static String[] script() {
        then(2, p -> p.getInventory().add(Respect.badge(2)));
        then(6, p -> {
            only(p, "root", "bow", "slight");
            p.getInventory().clearContent();
        });
        tooltips(() -> List.of(List.of(item("thumb_badge_1"), item("thumb_badge_capo"), item("soldato_rifle"), item("thumb_coat")), List.of(item("tigermark_round"), item("thumb_thread"), item("thumb_card"), item("tiantui_blade"))));
        commands("status", "!infractions 9", "!badge 5", "!leiheng win", "!leiheng spare", "!capo savage", "!capo ready");
        client(1, mc -> mc.options.keyShift.setDown(true));
        then(2, ThumbTexts::soldato);
        until("he tips his hat", 200, p -> has(p, "bow"));
        client(1, mc -> mc.options.keyShift.setDown(false));
        then(2, p -> only(p, "bow", "salute", "slight"));
        commands("badge 4");
        then(2, ThumbTexts::soldato);
        until("he salutes", 200, p -> has(p, "salute"));
        then(2, p -> {
            only(p, "salute", "slight", "rifle", "suit");
            p.getInventory().clearContent();
            soldato(p);
        });
        // an insult
        then(4, p -> p.serverLevel().getEntitiesOfClass(ThumbSoldato.class, p.getBoundingBox().inflate(20)).forEach(s -> s.hurt(p.damageSources().playerAttack(p), 1)));
        then(3, p -> {
            only(p, "slight", "sight");
            quiet(p);
        });
        commands("brawl");
        then(2, p -> {
            only(p, "brawl", "rifle");
            run(p, false, "brawl");
            quiet(p);
        });
        commands("gear");
        then(4, p -> {
            only(p, "rifle", "suit");
            for (var i : ThumbGear.suitPieces()) p.setItemSlot(i.get().getEquipmentSlot(), new ItemStack(i.get()));
        });
        then(4, p -> only(p, "suit"));
        commands("infractions 3");
        then(2, p -> only(p, "sight", "five"));
        commands("infractions 5");
        then(2, p -> only(p, "five", "spare", "finish"));
        commands("spawn 2 3", "spawn");
        // him: spared, his debt paid, called back, finished
        then(3, p -> {
            quiet(p);
            run(p, true, "leiheng");
            run(p, false, "leiheng");
        });
        commands("leiheng spare");
        then(2, p -> {
            only(p, "spare", "finish", "round", "debt");
            check("he owes them", Respect.debt(p));
            run(p, false, "leiheng spare");
        });
        until("he goes", 400, p -> ThumbSpawns.near(p, 100) == null);
        then(3, p -> {
            quiet(p);
            p.removeAllEffects();
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(foe(p, EntityType.ZOMBIE, 2)), 100000);
        });
        then(2, p -> only(p, "debt", "finish"));
        until("he goes again", 400, p -> ThumbSpawns.near(p, 100) == null);
        commands("debt", "debt false");
        then(3, p -> {
            p.setHealth(p.getMaxHealth());
            quiet(p);
            use(p, new ItemStack(ModItems.TIGERMARK_ROUND.get()));
        });
        commands("leiheng win");
        then(2, p -> {
            only(p, "finish", "capo");
            only(p, "round");
            check("and the Pinky's tab opens", has(p, "pinky/root") && !has(p, "pinky/hare"));
        });
        until("he's gone", 400, p -> ThumbSpawns.near(p, 100) == null);
        // the Capo
        commands("capo 3");
        then(3, p -> {
            quiet(p);
            only(p, "capo", "savage", "flurry");
            check("he's worn, at tier " + ThumbKit.tier(p), Identity.active(p) == Identity.THUMB && ThumbKit.tier(p) == 3);
            foe(p, EntityType.HUSK, 4);
            ThumbKit.tourSetup(p, 3, 0, 0, false);
        });
        then(4, p -> ThumbKit.use(p, false));      // (nothing loaded: the fight's first reload)
        until("the good rounds go in", 200, p -> has(p, "savage"));
        until("the reload's over", 200, p -> ThumbKit.skill(p) == 0);
        commands("capo savage", "capo ready");
        then(2, p -> {
            only(p, "savage", "flurry");
            ThumbKit.use(p, true);
        });
        then(3, p -> only(p, "flurry"));
        until("the Flurry's over", 500, p -> ThumbKit.skill(p) == 0);
        helpList();
        return new String[]{"root", "bow", "salute", "suit", "rifle", "brawl", "slight", "sight", "five", "finish", "spare", "debt", "round", "capo", "savage", "flurry"};
    }
}
