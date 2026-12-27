package com.slop.projectminecraft.index;

import com.slop.projectminecraft.arsenal.Gloves;
import com.slop.projectminecraft.compat.CuriosCompat;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Whoever wears it is of the Index: as a helmet, or in a Curios head slot. */
public class Blindfold extends Item implements Equipable {
    /** (The client's own standing: {@link IndexData#STANDING}.) */
    public static java.util.function.IntSupplier standing = () -> 0;

    public Blindfold(Properties p) {
        super(p);
    }

    /** (Under an Identity too, their own armor put away: they'd it on, and they've not taken it off.) */
    public static boolean worn(LivingEntity e) {
        return e instanceof net.minecraft.server.level.ServerPlayer p && com.slop.projectminecraft.identity.Identity.under(p, Index.BLINDFOLD.get()) || e.getItemBySlot(EquipmentSlot.HEAD).is(Index.BLINDFOLD.get()) || Gloves.CURIOS && CuriosCompat.wearing(e, Index.BLINDFOLD.get());
    }

    @Override
    public EquipmentSlot getEquipmentSlot() {
        return EquipmentSlot.HEAD;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        return swapWithEquipmentSlot(this, level, p, hand);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.projectminecraft.index_blindfold.how").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("item.projectminecraft.index_blindfold." + (Gloves.CURIOS ? "where_curios" : "where")).withStyle(ChatFormatting.GRAY));
        int s = standing.getAsInt(), grace = s >> 4 & 15;
        if (s >> 16 != 0) {
            tip.add(Component.translatable("item.projectminecraft.index_blindfold.standing", grace, s >> 8 & 255, Karma.level(s >> 8 & 255)).withStyle(ChatFormatting.WHITE));
            for (int g = 3; g <= IndexData.MOST_GRACE; g += 3) tip.add(Component.translatable("item.projectminecraft.index_blindfold.grace" + g).withStyle(grace >= g ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY));
        }
        tip.add(Component.translatable("item.projectminecraft.index_blindfold.desc").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
