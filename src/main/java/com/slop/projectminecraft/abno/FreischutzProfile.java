package com.slop.projectminecraft.abno;

import com.slop.projectminecraft.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;

import java.util.function.Supplier;

/**
 * Der Freischütz (F-01-69, HE): Instinct, Insight, his Request in Attachment's place, Repression; Qliphoth 3, lowered by any
 * work short of Good; at 0 he shoots straight across the ruin. Talk and Suppress. Good work at observation 2+ may earn his pipe.
 */
public final class FreischutzProfile extends AbnoProfile {
    public static final FreischutzProfile INSTANCE = new FreischutzProfile();

    private FreischutzProfile() {
        super("freischutz", "DER FREISCHÜTZ", "Magic Bullet", "F-01-69", "HE", 0xFFF2DC3A, "BLACK", 0xFFC9A6E8, 48, "3 - 4", 3,
                new Work(WorkConsoleBlockEntity.INSTINCT, "Instinct", 0xFFC42A3A, 0, 0, 0.4f, 1),
                new Work(WorkConsoleBlockEntity.INSIGHT, "Insight", 0xFFE8E2C4, 64, 0, 0.5f, 1),
                new Work(WorkConsoleBlockEntity.REQUEST, "Request", 0xFF9B4FAE, 128, 0, 0.3f, 1),
                new Work(WorkConsoleBlockEntity.REPRESSION, "Repression", 0xFF34B8A6, 192, 0, 0.6f, 3));
    }

    @Override
    public boolean hasTalk() {
        return true;
    }

    @Override
    public boolean hasSuppress() {
        return true;
    }

    @Override
    public Supplier<? extends EntityType<?>> portrait() {
        return ModEntities.FREISCHUTZ;
    }

    @Override
    public String[] workTooltip(byte action, int obs) {
        return action == WorkConsoleBlockEntity.REQUEST ? new String[]{"His deal: name a target, and he shoots it.",
                "Costs a tenth of the Enkephalin (at least 10).", "Every seventh bullet is his."} : null;
    }

    @Override
    public boolean lowersQliphoth(int result, ServerPlayer worker) {
        return result < 2;
    }

    @Override
    public void meltdown(WorkConsoleBlockEntity console, ServerLevel level) {
        console.meltdown(level);
    }

    @Override
    public void giftRoll(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer p, int result, int obsBefore) {
        // his gift, now and then, for work done well
        if (giftLuck(p, "freischutz", result == 2 && obsBefore >= 2, obsBefore >= 4 ? 0.15f : 0.10f)) {
            ItemStack pipe = new ItemStack(AbnoItems.DARKFLAME_PIPE.get());
            if (!p.getInventory().add(pipe)) p.drop(pipe, false);
            p.sendSystemMessage(Component.literal("Der Freischütz: \"Something for the road. Light it when the night is long.\"").withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC));
        }
    }

    @Override
    public void keepInUnit(WorkConsoleBlockEntity console, ServerLevel level) {
        for (Freischutz f : level.getEntitiesOfClass(Freischutz.class, console.cell())) if (f.console == null) f.console = console.getBlockPos();
        if (level.getEntitiesOfClass(Freischutz.class, console.cell()).isEmpty()) {
            Freischutz f = ModEntities.FREISCHUTZ.get().create(level);
            if (f == null) return;
            var home = console.home();
            f.moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, level.random.nextFloat() * 360, 0);
            f.console = console.getBlockPos();
            f.finalizeSpawn(level, level.getCurrentDifficultyAt(home), MobSpawnType.STRUCTURE, null);
            level.addFreshEntity(f);
        }
    }

    @Override
    public Class<? extends Entity> resident() {
        return Freischutz.class;
    }

    @Override
    public boolean staysPut() {
        return false;
    }
}
