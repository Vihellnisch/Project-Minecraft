package com.slop.projectminecraft.client.pinky;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/**
 * The Tiangang staff in a player's hand, held as Jia Qiu holds it: the arm straight down at the side and near enough still as they
 * walk, the staff in line with them, its foot tipped down ahead and its head out behind (the staff's own angle in the fist is the
 * item model's display, tools/gen_pinky_models.py staff_3d: keep the two in step). Swings play on top as usual.
 */
public final class StaffHold implements IClientItemExtensions {
    /** The arm at rest: a little forward, a little out. */
    static final float FORWARD = -0.15f, OUT = 0.1f;

    public static final EnumProxy<HumanoidModel.ArmPose> POSE = new EnumProxy<>(HumanoidModel.ArmPose.class, false, (IArmPoseTransformer) (model, entity, arm) -> {
        boolean right = arm == HumanoidArm.RIGHT;
        ModelPart a = right ? model.rightArm : model.leftArm;
        a.xRot = a.xRot * 0.12f + FORWARD;
        a.yRot = 0;
        a.zRot = right ? OUT : -OUT;
    });

    @Override
    public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
        return POSE.getValue();
    }
}
