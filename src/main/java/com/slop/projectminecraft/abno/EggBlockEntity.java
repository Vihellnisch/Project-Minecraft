package com.slop.projectminecraft.abno;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Holds nothing: it is there so the egg is drawn by its renderer (flames that sway, a gem that glows). */
public class EggBlockEntity extends BlockEntity {
    public EggBlockEntity(BlockPos pos, BlockState s) {
        super(AbnoBlockEntities.EGG.get(), pos, s);
    }
}
