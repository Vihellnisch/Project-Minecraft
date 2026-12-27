package com.slop.projectminecraft.index;

import com.slop.projectminecraft.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A slip nailed flat to a door: a click takes it down; if the door moves, it falls. */
public class NailedSlip extends Entity {
    static final EntityDataAccessor<ItemStack> SLIP = SynchedEntityData.defineId(NailedSlip.class, EntityDataSerializers.ITEM_STACK);
    private BlockPos door = BlockPos.ZERO;
    private int state;

    public NailedSlip(EntityType<? extends NailedSlip> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** On the side of the door at {@code b} that {@code p} is on, at eye height; false if it isn't one. */
    static boolean nail(ServerPlayer p, BlockPos b, ItemStack slip) {
        if (p.level().getBlockState(b.above()).is(BlockTags.DOORS)) b = b.above();
        BlockState s = p.level().getBlockState(b);
        NailedSlip n = Index.NAILED_SLIP.get().create(p.level());
        if (!s.is(BlockTags.DOORS) || n == null) return false;
        AABB a = s.getShape(p.level(), b).bounds().move(b);
        Vec3 c = a.getCenter();
        boolean x = a.getXsize() < a.getZsize();
        double side = x ? Math.signum(p.getX() - c.x) : Math.signum(p.getZ() - c.z);
        if (side == 0) side = 1;
        n.setPos(x ? c.x + side * (a.getXsize() / 2 + 0.03) : c.x, b.getY() + 0.02, x ? c.z : c.z + side * (a.getZsize() / 2 + 0.03));
        n.setYRot(x ? side > 0 ? -90 : 90 : side > 0 ? 0 : 180);
        n.door = b.immutable();
        n.state = net.minecraft.world.level.block.Block.getId(s);
        n.entityData.set(SLIP, slip);
        return p.level().addFreshEntity(n);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(SLIP, ItemStack.EMPTY);
    }

    public ItemStack slip() {
        return entityData.get(SLIP);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount % 5 == 0 && net.minecraft.world.level.block.Block.getId(level().getBlockState(door)) != state) {
            spawnAtLocation(slip());
            discard();
        }
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    private void take(Player p) {
        if (level().isClientSide || isRemoved()) return;
        ItemStack s = slip();
        discard();
        playSound(ModSounds.INDEX_UNNAIL.get(), 1, 1);
        if (p.getMainHandItem().isEmpty()) p.setItemInHand(InteractionHand.MAIN_HAND, s);
        else if (!p.getInventory().add(s)) p.drop(s, false);
    }

    @Override
    public InteractionResult interact(Player p, InteractionHand hand) {
        take(p);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (src.getDirectEntity() instanceof Player p) take(p);
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
        entityData.set(SLIP, ItemStack.parseOptional(registryAccess(), t.getCompound("slip")));
        door = BlockPos.of(t.getLong("door"));
        state = t.getInt("state");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
        t.put("slip", slip().saveOptional(registryAccess()));
        t.putLong("door", door.asLong());
        t.putInt("state", state);
    }
}
