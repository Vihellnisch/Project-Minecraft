package com.slop.projectminecraft.registry;

import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModTabs {
    private ModTabs() {}

    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ProjectMinecraft.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.projectminecraft"))
            .icon(() -> new ItemStack(ModItems.BLACK_SILENCE.get()))
            .displayItems((params, out) -> {
                for (var item : java.util.List.of(ModItems.SOLEMN_LAMENT, ModItems.MAGIC_BULLET, ModItems.FOURTH_MATCH_FLAME, ModItems.BLACK_SILENCE,
                        ModItems.LIBRARY_INVITATION, ModItems.BLACK_SILENCE_MASK, ModItems.ROLAND_SPAWN_EGG,
                        ModItems.BLACK_SILENCE_BOOK, ModItems.CLAW_MASK, ModItems.BROKEN_CLAW, ModItems.BROKEN_SERUM_K, ModItems.BROKEN_SERUM_R, ModItems.BROKEN_SERUM_W,
                        ModItems.CLAW_ARM, ModItems.SERUM_K, ModItems.SERUM_R, ModItems.SERUM_W, ModItems.HANDMADE_CLAW, ModItems.CLAW_SPAWN_EGG,
                        ModItems.HITLIST, ModItems.WHITE_HOT_GLADIUS, ModItems.VERGILIUS_EYES, ModItems.VERGILIUS_SPAWN_EGG,
                        ModItems.WILD_HUNT_THREAD, ModItems.BUS_CARD, ModItems.LCB_PDA, ModItems.WILD_HUNT_CARD,
                        ModItems.GOLD_CHAIN_LINK, ModItems.ENHANCEMENT_INK, ModItems.HAIR_COUPON, ModItems.BOOK_OF_VENGEANCE, ModItems.MIDDLE_THREAD,
                        ModItems.MIDDLE_SIBLING_SPAWN_EGG, ModItems.RICARDO_SPAWN_EGG,
                        ModItems.THUMB_BADGE_1, ModItems.THUMB_BADGE_2, ModItems.THUMB_BADGE_3, ModItems.THUMB_BADGE_CAPO, ModItems.SOLDATO_RIFLE,
                        ModItems.TIGERMARK_ROUND, ModItems.THUMB_THREAD, ModItems.THUMB_SOLDATO_SPAWN_EGG, ModItems.LEI_HENG_SPAWN_EGG)) {
                    out.accept(item.get());
                }
                for (var piece : com.slop.projectminecraft.thumb.ThumbGear.suitPieces()) out.accept(piece.get());
                out.accept(com.slop.projectminecraft.ring.Ring.BLOOD_BRUSH.get());
                for (int c = 1; c <= 3; c++) out.accept(com.slop.projectminecraft.ring.Ring.ring(c));
                out.accept(com.slop.projectminecraft.ring.Ring.CORRIDOR_PASS.get());
                out.accept(com.slop.projectminecraft.ring.Ring.GALLERY_INVITATION.get());
                out.accept(com.slop.projectminecraft.ring.Ring.RING_THREAD.get());
                out.accept(com.slop.projectminecraft.ring.Ring.RING_CARD.get());
                for (var piece : com.slop.projectminecraft.ring.Ring.suitPieces()) out.accept(piece.get());
                for (var b : com.slop.projectminecraft.ring.Ring.blocks()) out.accept(b.get());
                out.accept(com.slop.projectminecraft.ring.Ring.RUFO_SPAWN_EGG.get());
                out.accept(com.slop.projectminecraft.ring.Ring.STUDENT_SPAWN_EGG.get());
                out.accept(com.slop.projectminecraft.pinky.Pinky.MAO_ORDERS.get());
                out.accept(com.slop.projectminecraft.index.Index.BLINDFOLD.get());
                out.accept(com.slop.projectminecraft.index.Index.FORGERS_STAMP.get());
                out.accept(com.slop.projectminecraft.index.Index.UNSENT_PRESCRIPT.get());
                out.accept(com.slop.projectminecraft.index.Index.INDEX_CARD.get());
                out.accept(com.slop.projectminecraft.index.Index.INDEX_THREAD.get());
                out.accept(com.slop.projectminecraft.pinky.Pinky.MAO_HARE_SPAWN_EGG.get());
                out.accept(com.slop.projectminecraft.pinky.Pinky.SCHOLAR_SPAWN_EGG.get());
                out.accept(com.slop.projectminecraft.pinky.Pinky.JIA_QIU_SPAWN_EGG.get());
                out.accept(com.slop.projectminecraft.pinky.Pinky.ZILU_SPAWN_EGG.get());
                out.accept(com.slop.projectminecraft.pinky.Pinky.UNANSWERED_QUESTION.get());
                out.accept(com.slop.projectminecraft.pinky.Pinky.TIANGANG_STAFF.get());
                out.accept(com.slop.projectminecraft.pinky.Pinky.JIN_GANG_BOLUS.get());
                out.accept(com.slop.projectminecraft.pinky.Pinky.JIN_GANG_CASE.get());
                out.accept(com.slop.projectminecraft.pinky.Pinky.PINKY_CARD.get());
                out.accept(com.slop.projectminecraft.pinky.Pinky.PINKY_THREAD.get());
            })
            .build());

    /** The L Corp ruins' blocks, in a tab of their own. */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> LCORP = TABS.register("lcorp", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.projectminecraft.lcorp"))
            .withTabsBefore(MAIN.getKey())
            .icon(() -> new ItemStack(com.slop.projectminecraft.ruins.LCorpBlocks.TANK_GLASS.get()))
            .displayItems((params, out) -> {
                for (var b : com.slop.projectminecraft.ruins.LCorpBlocks.ALL) out.accept(b.get());
                out.accept(com.slop.projectminecraft.ruins.Intoxication.BOTTLE.get());
                for (var b : com.slop.projectminecraft.warzone.WarzoneBlocks.ALL) out.accept(b.get());
                for (var b : com.slop.projectminecraft.siltcurrent.SiltBlocks.ALL) out.accept(b.get());
                for (var b : com.slop.projectminecraft.toad.ToadBlocks.ALL) out.accept(b.get());
                out.accept(com.slop.projectminecraft.ruins.LCorpBlocks.CONTAINMENT_DOOR.get());
                // Der Freischütz
                out.accept(ModItems.MAGIC_BULLET.get());
                for (var i : com.slop.projectminecraft.abno.AbnoItems.ALL) out.accept(i.get());
                // Der Fluchschütze
                for (var i : com.slop.projectminecraft.abno.FellItems.ALL) out.accept(i.get());
                for (var i : com.slop.projectminecraft.abno.dreaming.DreamingItems.CANDY) out.accept(i.get());
                for (var i : com.slop.projectminecraft.abno.dreaming.DreamingItems.GEAR) out.accept(i.get());
                out.accept(com.slop.projectminecraft.abno.dreaming.DreamingBlocks.DISPLAY.get());
                for (var i : com.slop.projectminecraft.abno.onesin.OneSinItems.GEAR) out.accept(i.get());
                out.accept(com.slop.projectminecraft.abno.onesin.OneSinBlocks.DISPLAY.get());
                for (var i : com.slop.projectminecraft.abno.scorched.ScorchedItems.GEAR) out.accept(i.get());
                out.accept(com.slop.projectminecraft.abno.scorched.ScorchedItems.DISPLAY.get());
                for (var i : com.slop.projectminecraft.abno.mountain.MountainItems.GEAR) out.accept(i.get());
                out.accept(com.slop.projectminecraft.abno.mountain.MountainItems.DISPLAY.get());
                for (var i : com.slop.projectminecraft.abno.siltcurrent.SiltItems.GEAR) out.accept(i.get());
                out.accept(com.slop.projectminecraft.abno.siltcurrent.SiltItems.DISPLAY.get());
                for (var i : com.slop.projectminecraft.abno.toad.ToadItems.GEAR) out.accept(i.get());
                out.accept(com.slop.projectminecraft.toad.ToadBlocks.EGG_DISPLAY_ITEM.get());
                out.accept(com.slop.projectminecraft.abno.tools.OldFaith.BLOCK.get());
                out.accept(com.slop.projectminecraft.abno.tools.OldFaith.PORTABLE.get());
                out.accept(com.slop.projectminecraft.abno.tools.BackwardClock.BLOCK.get());
                out.accept(com.slop.projectminecraft.abno.tools.BackwardClock.PORTABLE.get());
            })
            .build());
}
