package com.slop.projectminecraft.middle;

import static com.slop.projectminecraft.tour.TextTour.*;

import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.identity.MiddleKit;
import com.slop.projectminecraft.network.MiddleActionPayload;
import com.slop.projectminecraft.registry.ModItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** What's written for the Middle (tour/TextTour runs it). */
public final class MiddleTexts {
    private MiddleTexts() {}

    public static String[] script() {
        then(2, p -> p.getInventory().add(new ItemStack(ModItems.GOLD_CHAIN_LINK.get(), 40)));
        then(6, p -> only(p, "root", "written", "chain"));
        tooltips(() -> List.of(List.of(item("gold_chain_link"), item("enhancement_ink"), item("hair_coupon")), List.of(item("book_of_vengeance"), item("middle_thread"), item("middle_card"), item("middle_knuckles"))));
        commands("status", "!grudge 9", "!spawn 40", "!ricardo win", "!brother tattoo 3", "spawn 1");
        then(4, p -> p.serverLevel().getEntitiesOfClass(MiddleSibling.class, p.getBoundingBox().inflate(40)).forEach(s -> s.hurt(p.damageSources().playerAttack(p), 1000)));
        then(4, p -> only(p, "written", "five", "coupon", "tag"));
        // his coupon, off the ground
        then(2, p -> {
            quiet(p);
            ItemEntity e = new ItemEntity(p.serverLevel(), p.getX(), p.getY(), p.getZ(), new ItemStack(ModItems.HAIR_COUPON.get()));
            e.setNoPickUpDelay();
            p.serverLevel().addFreshEntity(e);
        });
        then(10, p -> only(p, "coupon", "five", "ricardo"));
        commands("reset", "status", "grudge 2", "grudge offend 1", "settle", "settle false", "gear");
        then(4, p -> {
            quiet(p);
            BlockPos b = p.blockPosition();
            for (int x = -3; x <= 3; x++) for (int y = 0; y < 3; y++) p.serverLevel().setBlock(b.offset(x, y, 5), Blocks.STONE.defaultBlockState(), 3);
        });
        commands("tag");
        then(2, p -> only(p, "tag", "five"));
        // the chain, wound by hand
        then(2, p -> use(p, new ItemStack(ModItems.GOLD_CHAIN_LINK.get(), 64)));
        then(2, p -> only(p, "chain", "full"));
        for (int i = 0; i < 3; i++) then(6, p -> use(p, p.getMainHandItem()));
        then(4, p -> only(p, "full", "six"));
        // the ink, spent from the chart
        then(2, p -> Middle.action(p, new MiddleActionPayload(MiddleActionPayload.TATTOO, 0, "")));
        then(2, p -> only(p, "ink", "inked"));
        for (int i = 1; i < Middle.TATTOOS.length; i++) {
            int n = i;
            then(2, p -> Middle.action(p, new MiddleActionPayload(MiddleActionPayload.TATTOO, n, "")));
        }
        then(4, p -> only(p, "inked", "book"));
        // the Book: a zombie's blows
        then(2, p -> MiddlePowers.write(p, foe(p, EntityType.ZOMBIE, 6), 1));
        then(2, p -> only(p, "book", "filled"));
        then(25, p -> MiddlePowers.write(p, foe(p, EntityType.ZOMBIE, 6), 9));      // (a name goes in once a second at most)
        then(2, p -> only(p, "filled", "five"));
        commands("tattoos none", "tattoos all", "chains 0", "chains 4", "grudge 5");
        then(2, p -> only(p, "five", "ricardo"));
        // him, twice
        then(2, p -> {
            quiet(p);
            run(p, true, "ricardo");
        });
        then(5, p -> run(p, false, "ricardo"));
        until("he lands, and yields", 600, p -> Ricardo.near(p, 64) instanceof Ricardo r && r.entrance() < 0 && Ricardo.win(p));
        until("Ricardo beaten", 60, p -> has(p, "ricardo"));
        then(1, p -> only(p, "ricardo", "again", "brother"));
        until("he goes", 400, p -> Ricardo.near(p, 100) == null);
        then(5, p -> use(p, new ItemStack(ModItems.HAIR_COUPON.get())));
        until("the coupon calls him, and he yields", 600, p -> Ricardo.near(p, 64) instanceof Ricardo r && r.entrance() < 0 && Ricardo.win(p));
        until("beaten again", 60, p -> has(p, "again"));
        until("he goes again", 400, p -> Ricardo.near(p, 100) == null);
        // the Big Brother
        commands("brother 3");
        then(4, p -> {
            only(p, "brother", "six", "exterm");
            check("he's worn, at tier " + MiddleKit.tier(p), Identity.active(p) == Identity.MIDDLE && MiddleKit.tier(p) == 3);
        });
        commands("chains 6", "brother book 12", "brother tattoo 15", "brother ready");
        then(4, p -> {
            only(p, "six", "exterm");
            foe(p, EntityType.HUSK, 5);
        });
        then(5, p -> MiddleKit.use(p, true));
        then(4, p -> only(p, "exterm"));
        until("it lands", 200, p -> MiddleKit.skill(p) == 0);
        helpList();
        return new String[]{"root", "written", "tag", "five", "ricardo", "again", "coupon", "chain", "full", "ink", "inked", "book", "filled", "brother", "six", "exterm"};
    }
}
