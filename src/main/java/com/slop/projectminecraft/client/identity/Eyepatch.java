package com.slop.projectminecraft.client.identity;

import com.mojang.blaze3d.platform.NativeImage;
import com.slop.projectminecraft.identity.Identity;

/**
 * The Wild Hunt's eyepatch and its strap on the gear's head (its outer box, at 32, 0 units, two pixels a unit), wherever the
 * player puts it: the same rules as tools/gen_heathcliff.gear_head (the patch with rounded corners and a lit rim; the strap
 * one loop round the head, up from the patch's top inner corner across the forehead to the right edge, round the right side
 * and the back, and along the left side into the patch's outer edge).
 */
public final class Eyepatch {
    private Eyepatch() {}

    static final int K = 2, U = 32 * K, V = 0, S = 8 * K;
    static final int STRAP = 0x181618, DARK = 0x101012, SHEEN = 0x3A3A40, RIM = 0x8E9096;

    /** Clears the head's outer box and paints the patch with its top-left at (px, py) (face px, x 0 the wearer's right). */
    static void paint(NativeImage img, int px, int py) {
        for (int y = 0; y < 2 * S; y++) for (int x = U; x < U + 4 * S; x++) img.setPixelRGBA(x, y, 0);
        int x1 = px + Identity.PATCH_W - 1, y1 = py + Identity.PATCH_H - 1;
        int high = Math.max(2, py - 4), low = (py + y1) / 2;
        float back = (high + low) / 2f;
        // faces: right (U, S), front (U + S, S), left (U + 2S, S), back (U + 3S, S)
        for (int y = 0; y < S; y++)
            for (int x = 0; x < S; x++) {
                Integer c = front(x, y, px, py, x1, y1, high);
                if (c != null) put(img, U + S + x, S + y, c);
                float edgeL = x, edgeR = S - 1 - x;      // 0 at the front edge
                if (Math.abs(y - (low + (back - low) * edgeL / (S - 1))) < 1.0f) put(img, U + 2 * S + x, S + y, STRAP);
                if (Math.abs(y - (high + (back - high) * edgeR / (S - 1))) < 1.0f) put(img, U + x, S + y, STRAP);
                if (Math.abs(y - back) < 1.0f) put(img, U + 3 * S + x, S + y, STRAP);
            }
    }

    static Integer front(int x, int y, int px0, int py0, int px1, int py1, int high) {
        if (x >= px0 && x <= px1 && y >= py0 && y <= py1) {
            boolean corner = (x == px0 || x == px1) && (y == py0 || y == py1);
            if (corner) return null;
            if (x == px1 - 1 && y == py0 + 1) return SHEEN;
            if (x == px1 && (y == py0 + 1 || y == py0 + 2)) return RIM;
            return DARK;
        }
        // from the patch's top inner corner up across the forehead to the right edge
        float dx = -px0, dy = high - py0, l2 = dx * dx + dy * dy;
        if (l2 > 0) {
            float t = ((x - px0) * dx + (y - py0) * dy) / l2;
            if (t >= 0 && t <= 1 && Math.abs((x - px0) * dy - (y - py0) * dx) / (float) Math.sqrt(l2) < 0.9f) return STRAP;
        }
        // from its outer edge to the left edge
        if (x > px1 && Math.abs(y - (py0 + py1) / 2f) < 1.0f) return STRAP;
        return null;
    }

    static void put(NativeImage img, int x, int y, int rgb) {
        // NativeImage is ABGR
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        img.setPixelRGBA(x, y, 0xFF000000 | b << 16 | g << 8 | r);
    }
}
