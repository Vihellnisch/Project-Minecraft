package com.slop.projectminecraft.ring;

import com.slop.projectminecraft.arsenal.Gloves;
import com.slop.projectminecraft.compat.CuriosCompat;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * A player's standing with the Ring (kept through death, in the persisted tag "pm_ring"): failed critiques in a row (three and the
 * Students execute you), coils earned (1 Student, 2 Docent, 3 Maestro), whether the ring is cracked (betrayal: rank kept, Students
 * despise you), A-graded pieces made as a member.
 * <p>
 * A member wears The Ring (a Curios ring slot, or just carried): Students leave them be, and the Blood Brush hits harder per coil.
 */
public final class Membership {
    private Membership() {}

    public static final int FAILS_TO_DIE = 3;
    /** Extra brush damage per coil, for a member with the ring on them. */
    public static final float BRUSH_PER_COIL = 1.5f;

    static CompoundTag tag(Player p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        CompoundTag kept = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (!kept.contains("pm_ring")) kept.put("pm_ring", new CompoundTag());
        return kept.getCompound("pm_ring");
    }

    public static int fails(Player p) {
        return tag(p).getInt("fails");
    }

    public static void setFails(Player p, int n) {
        tag(p).putInt("fails", Math.max(0, n));
    }

    public static int coils(Player p) {
        return Math.max(0, Math.min(3, tag(p).getInt("coils")));
    }

    public static void setCoils(Player p, int n) {
        tag(p).putInt("coils", Math.max(0, Math.min(3, n)));
        if (p instanceof ServerPlayer sp) com.slop.projectminecraft.finger.FingerAdvancements.ring(sp);
    }

    public static boolean member(Player p) {
        return coils(p) > 0;
    }

    public static boolean cracked(Player p) {
        return tag(p).getBoolean("cracked");
    }

    public static void setCracked(Player p, boolean c) {
        tag(p).putBoolean("cracked", c);
        if (p instanceof ServerPlayer sp) com.slop.projectminecraft.finger.FingerAdvancements.ring(sp);
    }

    public static int pieces(Player p) {
        return tag(p).getInt("pieces");
    }

    public static void setPieces(Player p, int n) {
        tag(p).putInt("pieces", Math.max(0, n));
    }

    public static void addPiece(Player p) {
        tag(p).putInt("pieces", pieces(p) + 1);
    }

    public static void reset(Player p) {
        CompoundTag t = tag(p);
        for (String k : t.getAllKeys().toArray(String[]::new)) t.remove(k);
    }

    /** Whether they have The Ring on them (worn, in hand or carried). */
    public static boolean wearing(Player p) {
        if (Gloves.CURIOS && CuriosCompat.wearing(p, Ring.THE_RING.get())) return true;
        if (p.getOffhandItem().is(Ring.THE_RING.get())) return true;
        for (ItemStack s : p.getInventory().items) if (s.is(Ring.THE_RING.get())) return true;
        return false;
    }

    /** A member in good standing, ring on them: the Students' own. */
    public static boolean ally(Player p) {
        return member(p) && !cracked(p) && wearing(p);
    }

    /** A member's brush hits harder per coil. */
    static void onHurt(LivingIncomingDamageEvent e) {
        if (!(e.getSource().getDirectEntity() instanceof ServerPlayer p) || !p.getMainHandItem().is(Ring.BLOOD_BRUSH.get())) return;
        if (member(p) && wearing(p)) e.setAmount(e.getAmount() + BRUSH_PER_COIL * coils(p));
    }
}
