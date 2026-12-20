package com.slop.projectminecraft.ring;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/**
 * A canvas's paint: 32 x 32 pixels (0 = bare linen, else 0xRRGGBB), the vivid bloods on it, and once signed its title, painter and
 * judgement. Kept on the canvas's block entity and, off the wall, on the item (custom data "canvas").
 */
public final class CanvasData {
    public final int[] px = new int[Grading.PIXELS];
    public final Set<Integer> vivid = new HashSet<>();
    public String title = "", author = "";
    public boolean signed;
    /** The Students have been to see it (its grade is out). */
    public boolean judged;
    @Nullable
    public Grading.Result result;

    public boolean blank() {
        for (int c : px) if (c != 0) return false;
        return !signed;
    }

    public int painted() {
        int n = 0;
        for (int c : px) if (c != 0) n++;
        return n;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putIntArray("px", px);
        t.putIntArray("vivid", vivid.stream().mapToInt(Integer::intValue).toArray());
        if (signed) {
            t.putBoolean("signed", true);
            t.putBoolean("judged", judged);
            t.putString("title", title);
            t.putString("author", author);
        }
        if (result != null) t.put("result", result.save());
        return t;
    }

    public static CanvasData load(CompoundTag t) {
        CanvasData d = new CanvasData();
        int[] a = t.getIntArray("px");
        System.arraycopy(a, 0, d.px, 0, Math.min(a.length, d.px.length));
        for (int v : t.getIntArray("vivid")) d.vivid.add(v);
        d.signed = t.getBoolean("signed");
        d.judged = !t.contains("judged") ? d.signed && t.contains("result") : t.getBoolean("judged");
        d.title = t.getString("title");
        d.author = t.getString("author");
        d.result = t.contains("result") ? Grading.Result.load(t.getCompound("result")) : null;
        return d;
    }

    public CanvasData copy() {
        return load(save());
    }

    /** The paint on a canvas item, or null for a blank one. */
    @Nullable
    public static CanvasData of(ItemStack stack) {
        CustomData d = stack.get(DataComponents.CUSTOM_DATA);
        if (d == null || !d.contains("canvas")) return null;
        return load(d.copyTag().getCompound("canvas"));
    }

    public ItemStack toItem() {
        ItemStack s = new ItemStack(Ring.CANVAS.get());
        if (!blank()) CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.put("canvas", save()));
        return s;
    }
}
