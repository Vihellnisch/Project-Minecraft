package com.slop.projectminecraft.ring;

import static com.slop.projectminecraft.tour.TextTour.*;

import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.identity.RingKit;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;

/** What's written for the Ring (tour/TextTour runs it). */
public final class RingTexts {
    private RingTexts() {}

    static BlockPos easel;
    static Mob foe;

    /** A judgement as the Students give it, of a piece worth that much. */
    static boolean judged(ServerPlayer p, int coverage, int colours, int structure, int rare, boolean copy) {
        FauvistStudent s = Ring.STUDENT.get().create(p.serverLevel());
        s.moveTo(p.getX() + 2, p.getY(), p.getZ());
        CanvasBlockEntity be = (CanvasBlockEntity) p.serverLevel().getBlockEntity(easel);
        CanvasData d = new CanvasData();
        Arrays.fill(d.px, 0xFFC02020);
        d.signed = true;
        d.title = "Piece";
        d.author = p.getGameProfile().getName();
        d.result = new Grading.Result(coverage, colours, structure, rare, copy);
        be.setData(d);
        boolean third = Critique.verdict(s, null, be, p);
        s.discard();
        return third;
    }

    public static String[] script() {
        then(2, p -> p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Ring.BLOOD_BRUSH.get())));
        then(6, p -> only(p, "root", "blood"));
        tooltips(() -> List.of(List.of(item("blood_brush"), item("blood_canvas"), Ring.ring(1), Ring.ring(3), item("corridor_pass")),
                List.of(item("gallery_invitation"), item("ring_jacket"), item("ring_thread"), item("ring_card"), item("rufo_claw"))));
        commands("status", "!coils 5", "!critique", "!vandal", "!rufo win", "!rufo fight", "!rufo nonsense");
        then(2, p -> foe(p, EntityType.COW, 3).hurt(p.damageSources().playerAttack(p), 2));
        then(2, p -> {
            only(p, "blood", "signed");
            quiet(p);
            easel = p.blockPosition().offset(0, 0, 4);
            p.serverLevel().setBlock(easel, Ring.EASEL.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH), 3);
        });
        // signed by hand, and the Students really come for it: a daub is an F
        then(3, p -> {
            CanvasBlockEntity be = (CanvasBlockEntity) p.serverLevel().getBlockEntity(easel);
            CanvasData d = new CanvasData();
            d.px[5] = 0xFF802020;
            be.setData(d);
            be.sign(p, "One Dot");
            only(p, "signed", "fail", "copy", "pass");
        });
        commands("critique");
        until("the Students come, and it's an F", 600, p -> has(p, "fail"));
        then(1, p -> only(p, "fail", "copy", "third", "pass"));
        until("and go", 600, p -> p.serverLevel().getEntitiesOfClass(FauvistStudent.class, p.getBoundingBox().inflate(40)).isEmpty());
        then(2, p -> {
            check("the second F isn't the last", !judged(p, 30, 20, 35, 15, true));
            only(p, "copy", "third", "pass");
            check("the third is", judged(p, 1, 0, 0, 0, false));
            only(p, "third", "pass");
        });
        then(2, p -> {
            int b = java.util.stream.IntStream.rangeClosed(0, 100).filter(i -> new Grading.Result(i, 0, 0, 0, false).grade() == Grading.B_PLUS).findFirst().orElse(0);
            judged(p, b, 0, 0, 0, false);
            only(p, "pass", "student", "corridor");
            judged(p, 30, 20, 35, 15, false);
            only(p, "student", "docent", "suit");
        });
        commands("gear");
        then(2, p -> {
            for (var i : Ring.suitPieces()) p.setItemSlot(i.get().getEquipmentSlot(), new ItemStack(i.get()));
        });
        then(4, p -> only(p, "suit", "docent"));
        commands("students", "fails 2", "fails 0", "crack 0", "corridor");
        then(5, p -> only(p, "corridor", "docent", "alarm"));
        until("she's in her hall", 300, p -> Corridor.hallRufo(p.serverLevel(), CorridorBuild.wingOf(p.blockPosition())) != null);
        then(1, p -> {
            // a word with her in her hall, a new piece on the wall; then two
            Rufo r = Corridor.hallRufo(p.serverLevel(), CorridorBuild.wingOf(p.blockPosition()));
            if (r == null) return;
            run(p, true, "pieces 0");
            Corridor.talk(r, p);
            check("nothing new, no coil", !has(p, "docent"));
            run(p, true, "pieces 1");
            Corridor.talk(r, p);
            only(p, "docent", "maestro");
            Corridor.talk(r, p);
            check("one piece doesn't do for the third", !has(p, "maestro"));
            run(p, true, "pieces 2");
            Corridor.talk(r, p);
            only(p, "maestro", "alarm");
        });
        commands("vandal");
        then(2, p -> only(p, "alarm", "rufo"));
        commands("corridor");
        then(20, p -> check("back out", !Corridor.inCorridor(p.level())));
        then(2, p -> {
            quiet(p);
            p.connection.teleport(p.getX(), p.getY(), p.getZ(), 0, 80);
        });
        commands("door", "hunt");
        until("she comes", 200, p -> !p.serverLevel().getEntitiesOfClass(Rufo.class, p.getBoundingBox().inflate(40)).isEmpty());
        then(30, p -> {
            run(p, false, "hunt");
            run(p, true, "rufo hp");
            run(p, true, "rufo win");
            run(p, false, "rufo win");
        });
        until("she's beaten", 300, p -> has(p, "rufo"));
        then(1, p -> {
            only(p, "invited", "teacher");
            only(p, "cracked", "palette");
        });
        commands("crack 0", "coils 1", "docent 3");
        then(3, p -> {
            quiet(p);
            only(p, "teacher", "palette", "burst");
            check("she's worn, at tier " + RingKit.tier(p), Identity.active(p) == Identity.RING && RingKit.tier(p) == 3);
            foe = foe(p, EntityType.HUSK, 4);
            foe.hurt(p.damageSources().playerAttack(p), 1);
            RingEffects.paint(foe, true, 1, p);
            RingEffects.paint(foe, false, 1, p);
            check("two of the three isn't it", !has(p, "palette"));
            RingEffects.touche(foe);
            only(p, "palette", "burst");
            foe.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 600));
            foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 600));
            foe.addEffect(new MobEffectInstance(MobEffects.POISON, 600));
            log("kinds of harm: " + RingEffects.kinds(foe));
        });
        commands("docent ready");
        then(3, p -> RingKit.use(p, true));
        then(3, p -> only(p, "burst"));
        until("it's over", 500, p -> RingKit.skill(p) == 0);
        helpList();
        return new String[]{"root", "blood", "signed", "fail", "copy", "third", "pass", "student", "suit", "docent", "maestro", "corridor", "alarm", "rufo", "invited", "cracked", "teacher", "palette", "burst"};
    }
}
