package com.slop.projectminecraft.pinky;

import static com.slop.projectminecraft.tour.TextTour.*;

import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.identity.PinkyKit;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;

/** What's written for the Pinky (tour/TextTour runs it). */
public final class PinkyTexts {
    private PinkyTexts() {}

    static ItemStack grown() {
        ItemStack s = item("jin_gang_case");
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, s, t -> {
            t.putInt("tier", 2);
            t.putInt("zhi", 34);
            t.putInt("yong", 60);
            t.putInt("ren", 12);
        });
        return s;
    }

    static JiaQiu qiu(ServerPlayer p) {
        return p.serverLevel().getEntitiesOfClass(JiaQiu.class, p.getBoundingBox().inflate(90)).stream().findFirst().orElse(null);
    }

    /** One of the Adepts' answers: ready, called at something that stands there, and waited out. */
    static void answer(int i) {
        then(5, p -> {
            quiet(p);
            PinkyKit.tourReady(p);
            PinkyKit.tourNext(p, i);
            PinkyKit.tourContamination(p, 0);
            foe(p, EntityType.HUSK, 4);
        });
        then(3, p -> PinkyKit.use(p, true));
        until("answer " + (i + 1) + " is called", 60, p -> PinkyKit.skill(p) != 0);
        until("and over", 700, p -> PinkyKit.skill(p) == 0);
    }

    public static String[] script() {
        tooltips(() -> List.of(List.of(Pinky.orders(new net.minecraft.core.BlockPos(320, 64, -112)), item("mao_orders"), item("unanswered_question"), item("tiangang_staff"), item("jin_gang_bolus")),
                List.of(grown(), item("pinky_thread"), item("pinky_card"), item("lord_guandao"))));
        commands("status", "!notice 3", "!residence tp", "!qiu win", "!qiu move answer", "!virtue luck 3", "!lord contamination 2", "notice 1");
        then(2, p -> only(p, "root", "hare", "orders"));
        // a pack, cut down; their orders, read
        commands("residence here", "hares");
        then(4, p -> {
            quiet(p);
            run(p, true, "ambush");
        });
        then(4, p -> p.serverLevel().getEntitiesOfClass(MaoHare.class, p.getBoundingBox().inflate(40)).forEach(h -> {
            h.invulnerableTime = 0;
            h.setState(MaoHare.IDLE, 20);
            h.hurt(p.damageSources().playerAttack(p), 1000);
        }));
        then(3, p -> {
            only(p, "hare", "orders");
            ItemEntity e = p.serverLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(40), i -> i.getItem().is(Pinky.MAO_ORDERS.get())).stream().findFirst().orElse(null);
            check("they leave their orders", e != null);
            use(p, e == null ? new ItemStack(Pinky.MAO_ORDERS.get()) : e.getItem().copy());
        });
        then(2, p -> {
            only(p, "orders", "gossip", "teacher");
            quiet(p);
            Villager v = EntityType.VILLAGER.create(p.serverLevel());
            v.moveTo(p.getX() + 3, p.getY(), p.getZ() + 2);
            p.serverLevel().addFreshEntity(v);
            Residence.get(p.server).heard.put(p.getUUID(), p.serverLevel().getGameTime() - Residence.GOSSIP_EVERY);
        });
        until("a villager talks", 100, p -> has(p, "gossip"));
        until("he's about", 100, p -> Residence.scholar(p.serverLevel(), Residence.village(p.server)) != null);
        commands("scholar");
        then(4, p -> {
            only(p, "gossip", "teacher");
            JiaQiuScholar s = Residence.scholar(p.serverLevel(), Residence.village(p.server));
            s.answered(p, "0", PinkyNet.Answer.WALKED);
            only(p, "teacher", "heard");
            s.answered(p, "012", PinkyNet.Answer.LEFT);
            only(p, "heard", "challenge");
            s.answered(p, "012", PinkyNet.Answer.CHALLENGED);
            only(p, "challenge", "yield", "zilu");
        });
        then(10, p -> {
            Zilu z = Pinky.ZILU.get().create(p.serverLevel());
            z.moveTo(p.getX() + 2, p.getY(), p.getZ());
            p.serverLevel().addFreshEntity(z);
            z.hurt(p.damageSources().playerAttack(p), z.getMaxHealth() * 0.9f);
            only(p, "zilu", "yield");
        });
        commands("!qiu", "qiu move answer", "!qiu move nonsense", "qiu win", "!qiu win");
        until("he yields", 200, p -> has(p, "yield"));
        then(1, p -> only(p, "yield", "again", "bolus"));
        until("he goes", 400, p -> qiu(p) == null);
        then(3, p -> use(p, new ItemStack(Pinky.UNANSWERED_QUESTION.get())));
        until("the Question calls him", 100, p -> qiu(p) != null);
        commands("qiu win");
        until("he yields again", 200, p -> has(p, "again"));
        until("he goes again", 400, p -> qiu(p) == null);
        // what he leaves
        commands("gear");
        then(3, p -> {
            quiet(p);
            ItemStack b = new ItemStack(Pinky.JIN_GANG_BOLUS.get());
            b.finishUsingItem(p.level(), p);
            only(p, "bolus", "jingang");
        });
        commands("bolus", "bolus eaten 0", "bolus eaten 1", "virtue zhi 100", "virtue yong 100");
        then(2, p -> {
            check("two of the three isn't tier V", !has(p, "jingang"));
            run(p, true, "virtue ren 100");
            only(p, "jingang", "staff");
            check("nobody there to Bind", TiangangStaff.plant(p.serverLevel(), p) == 0 && !has(p, "staff"));
            foe(p, EntityType.HUSK, 2);
            TiangangStaff.plant(p.serverLevel(), p);
            only(p, "staff", "lord");
        });
        commands("rupture 3 3", "rites 1", "orders", "residence clear", "residence here", "residence tp");
        // the Lord
        commands("lord 3");
        then(3, p -> {
            quiet(p);
            only(p, "lord", "blood", "four", "carve");
            check("he's worn, at tier " + PinkyKit.tier(p), Identity.active(p) == Identity.PINKY && PinkyKit.tier(p) == 3);
        });
        for (int i = 0; i < 4; i++) {
            answer(i);
            if (i == 2) then(1, p -> check("three of the four isn't it", !has(p, "four")));
        }
        then(2, p -> only(p, "four", "blood"));
        then(2, p -> {
            quiet(p);
            PinkyKit.tourReady(p);
            PinkyKit.tourNext(p, 0);
            foe(p, EntityType.HUSK, 4);
            run(p, true, "lord contamination 2");
            PinkyKit.use(p, true);
        });
        until("the Carve, in petals", 300, p -> has(p, "carve"));
        until("and it's over", 700, p -> PinkyKit.skill(p) == 0);
        then(40, p -> check("(the cutscene leaves them a second untouched; that is over)", true));
        commands("lord ready");
        then(3, p -> {
            quiet(p);
            p.removeAllEffects();
            p.invulnerableTime = 0;
            String was = PinkyKit.debug(p) + " hp " + p.getHealth() + " mode " + p.gameMode.getGameModeForPlayer() + " invulnerable " + p.isInvulnerable();
            java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent> in = e -> log("the blow: " + e.getAmount() + (e.isCanceled() ? " (called off)" : ""));
            java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingDeathEvent> died = e -> log("the death: " + e.getEntity().getName().getString() + (e.isCanceled() ? " (called off)" : ""));
            var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
            bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, true, in);
            bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, true, died);
            boolean hit = p.hurt(p.damageSources().mobAttack(foe(p, EntityType.ZOMBIE, 2)), 100000);
            bus.unregister(in);
            bus.unregister(died);
            log("a killing blow: " + hit + ", hp " + p.getHealth() + ", worn " + Identity.active(p) + "; before: " + was);
            only(p, "blood");
        });
        helpList();
        return new String[]{"root", "hare", "orders", "gossip", "teacher", "heard", "challenge", "zilu", "yield", "again", "staff", "bolus", "jingang", "lord", "blood", "four", "carve"};
    }
}
