import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * The L Corp ruins' block textures, in Lobotomy Corporation's look: flat colours with dark outlines. The Control Team's
 * beige riveted panels, copper and green glass; the containment units' mint panels, cyan cylinders and round vents;
 * yellow-black hazard stripes; the brass containment door with its green light strip.
 *
 * Usage: java tools/GenLCorpTextures.java [resources dir]
 */
public class GenLCorpTextures {
    static BufferedImage img;
    static Random R;
    static final String BLOCK = "assets/projectminecraft/textures/block/", ITEM = "assets/projectminecraft/textures/item/";

    // the palette
    static final int BEIGE = 0xD8C69A, BEIGE_D = 0xC2AE80, BEIGE_L = 0xEDE0B6, LINE = 0x6E5C3C, RIVET = 0x9C8558;
    static final int BROWN = 0x8C6B42, BROWN_D = 0x6A4F2E, BROWN_L = 0xA7845A;
    static final int MINT = 0xB9CAB3, MINT_D = 0xA2B49D, MINT_L = 0xD0DECB, MINT_LINE = 0x5F705D;
    static final int GREY = 0x8E897C, GREY_D = 0x5E5A50, GREY_L = 0xA9A497, TAN = 0xA39479, TAN_D = 0x76694F, TAN_L = 0xBCAE90;
    static final int GLASS = 0x8FD6A9, GLASS_D = 0x6DB98C, GLASS_L = 0xC4F0D2;
    static final int HAZ_Y = 0xE9A23B, HAZ_K = 0x2B2A28;
    static final int EKP = 0x45E2BC, EKP_L = 0xA8FFE6;
    static final int OLIVE = 0x646B52, OLIVE_D = 0x474D3A, COPPER = 0xB86A45, COPPER_D = 0x8A4A30;

    public static void main(String[] args) throws IOException {
        String res = args.length > 0 ? args[0] : "src/main/resources";
        b(res, "lc_wall", () -> panel(BEIGE, BEIGE_D, BEIGE_L, LINE, RIVET, 0));
        b(res, "lc_wall_cracked", () -> {
            panel(BEIGE, BEIGE_D, BEIGE_L, LINE, RIVET, 0);
            cracks(LINE, 0x4A4A48);
        });
        b(res, "lc_wall_trim", GenLCorpTextures::trim);
        b(res, "lc_ceiling", GenLCorpTextures::ceiling);
        b(res, "lc_floor", GenLCorpTextures::floor);
        b(res, "lc_hazard", GenLCorpTextures::hazard);
        b(res, "lc_monitor", GenLCorpTextures::monitor);
        b(res, "lc_lamp", () -> lamp(0xFFF7D6, 0xFFFFFF, 0xE8DDB0));
        b(res, "lc_lamp_broken", () -> {
            lamp(0x5A5852, 0x6E6C66, 0x4A4842);
            cracks(0x2E2D2A, 0x2E2D2A);
        });
        b(res, "lc_emergency_lamp", GenLCorpTextures::emergency);
        // the facility's lamps while Der Freischütz is being suppressed
        b(res, "lc_lamp_blue", () -> lamp(0x7FA8FF, 0xE4EEFF, 0x3A6CD8));
        b(res, "lc_cell_wall", () -> panel(MINT, MINT_D, MINT_L, MINT_LINE, MINT_D, 1));
        b(res, "lc_cell_wall_cracked", () -> {
            panel(MINT, MINT_D, MINT_L, MINT_LINE, MINT_D, 1);
            cracks(MINT_LINE, 0x4A4A48);
        });
        b(res, "lc_cell_floor", GenLCorpTextures::cellFloor);
        b(res, "lc_vent", GenLCorpTextures::vent);
        b(res, "lc_cylinder", GenLCorpTextures::cylinder);
        for (int d = 0; d <= 9; d++) {
            int dd = d;
            b(res, "lc_unit_number_" + d, () -> number(dd));
        }
        poster(res);
        b(res, "containment_door_bottom", () -> door(false));
        b(res, "containment_door_top", () -> door(true));
        write(res, ITEM + "containment_door.png", GenLCorpTextures::doorItem);
        b(res, "observation_window", GenLCorpTextures::window);
        b(res, "work_console_front", GenLCorpTextures::consoleFront);
        b(res, "work_console_side", () -> panel(GREY, GREY_D, GREY_L, GREY_D, GREY_D, 2));
        b(res, "work_console_top", GenLCorpTextures::consoleTop);
        b(res, "extraction_terminal_front", GenLCorpTextures::terminalFront);
        b(res, "extraction_terminal_side", () -> panel(BEIGE, BEIGE_D, BEIGE_L, LINE, RIVET, 2));
        b(res, "extraction_terminal_top", GenLCorpTextures::consoleTop);
        b(res, "enkephalin_tank_base", () -> machine(false));
        b(res, "enkephalin_tank_cap", () -> machine(true));
        b(res, "enkephalin_tank_glass", GenLCorpTextures::tankGlass);
        sized(res, BLOCK + "enkephalin_liquid.png", 16, 16 * LIQUID_FRAMES, () -> liquid(false));
        sized(res, BLOCK + "enkephalin_liquid_top.png", 16, 16 * LIQUID_FRAMES, () -> liquid(true));
        for (int i = 0; i < 3; i++) {
            int ii = i;
            sized(res, "assets/projectminecraft/textures/particle/enkephalin_bubble_" + i + ".png", 8, 8, () -> bubble(ii));
        }
        b(res, "enkephalin_tank_post", () -> {
            for (int y = 0; y < 16; y++) {
                px(0, y, 0xD2B878);
                px(1, y, 0xB49A5E);
                for (int x = 2; x < 16; x++) px(x, y, 0x8E7642);
            }
        });
    }

    static void b(String res, String name, Runnable paint) throws IOException {
        write(res, BLOCK + name + ".png", paint);
    }

    static void write(String res, String path, Runnable paint) throws IOException {
        sized(res, path, 16, 16, paint);
    }

    static void sized(String res, String path, int w, int h, Runnable paint) throws IOException {
        img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        R = new Random(path.hashCode());
        paint.run();
        File out = new File(res, path);
        out.getParentFile().mkdirs();
        ImageIO.write(img, "png", out);
    }

    // ------------------------------------------------------------------ helpers

    static void px(int x, int y, int rgb) {
        if (x >= 0 && y >= 0 && x < img.getWidth() && y < img.getHeight()) img.setRGB(x, y, 0xFF000000 | rgb);
    }

    static void pxa(int x, int y, int argb) {
        if (x >= 0 && y >= 0 && x < img.getWidth() && y < img.getHeight()) img.setRGB(x, y, argb);
    }

    static void rect(int x0, int y0, int x1, int y1, int rgb) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) px(x, y, rgb);
    }

    static void frame(int x0, int y0, int x1, int y1, int rgb) {
        for (int x = x0; x <= x1; x++) {
            px(x, y0, rgb);
            px(x, y1, rgb);
        }
        for (int y = y0; y <= y1; y++) {
            px(x0, y, rgb);
            px(x1, y, rgb);
        }
    }

    /** A flat fill with a little grain, like the game's paper-textured paint. */
    static void grain(int x0, int y0, int x1, int y1, int rgb, int amount) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) px(x, y, shade(rgb, R.nextInt(amount * 2 + 1) - amount));
    }

    static int shade(int rgb, int d) {
        int r = clamp(((rgb >> 16) & 255) + d), g = clamp(((rgb >> 8) & 255) + d), b = clamp((rgb & 255) + d);
        return (r << 16) | (g << 8) | b;
    }

    static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    static void rivet(int x, int y, int dark, int light) {
        px(x, y, dark);
        px(x - 1, y - 1, light);
    }

    // ------------------------------------------------------------------ the textures

    /** A riveted wall panel: outline on the top and left edge (so panels tile into a grid), light bevel, rivets. style 1: rivet columns; 2: plain. */
    static void panel(int base, int dark, int light, int line, int rivet, int style) {
        grain(0, 0, 15, 15, base, 3);
        for (int i = 0; i < 16; i++) {
            px(i, 0, line);
            px(0, i, line);
            px(i, 1, light);
            px(1, i, light);
            px(i, 15, dark);
            px(15, i, dark);
        }
        if (style == 0) for (int[] p : new int[][]{{3, 3}, {12, 3}, {3, 12}, {12, 12}}) rivet(p[0], p[1], rivet, light);
        if (style == 1) {
            for (int y = 3; y <= 13; y += 5) {
                rivet(3, y, rivet, light);
                rivet(12, y, rivet, light);
            }
            // a seam down the middle
            for (int y = 2; y < 15; y++) px(8, y, dark);
        }
    }

    /** A crack running down from the top edge with a branch, and a chip knocked out of the corner. */
    static void cracks(int line, int hole) {
        int x = 6, light = shade(img.getRGB(8, 8) & 0xFFFFFF, 24);
        for (int y = 0; y < 13; y++) {
            px(x, y, line);
            px(x + 1, y, light);
            if (y == 5) for (int k = 1; k <= 5; k++) {
                px(x - k, y + k / 2 + 1, line);
                px(x - k, y + k / 2 + 2, light);
            }
            if (y % 3 == 2) x += y < 8 ? 1 : -1;
        }
        // the chip: rock showing through
        rect(12, 12, 15, 15, hole);
        px(11, 14, hole);
        px(13, 11, hole);
        for (int k = 11; k <= 15; k++) px(k, 11 + (15 - k) / 2, line);
    }

    static void trim() {
        grain(0, 0, 15, 15, BROWN, 4);
        for (int i = 0; i < 16; i++) {
            px(i, 0, BROWN_D);
            px(i, 1, BROWN_L);
            px(i, 14, BROWN_D);
            px(i, 15, 0x4A3720);
            px(i, 5, BROWN_D);
            px(i, 10, BROWN_D);
        }
        for (int x = 2; x < 16; x += 4) rivet(x, 8, 0x4A3720, BROWN_L);
    }

    static void ceiling() {
        grain(0, 0, 15, 15, GREY, 3);
        for (int x = 2; x < 14; x += 2) for (int y = 3; y <= 12; y++) px(x, y, GREY_D);
        for (int i = 0; i < 16; i++) {
            px(i, 0, BEIGE_D);
            px(i, 1, BEIGE);
            px(i, 14, BEIGE);
            px(i, 15, LINE);
        }
        for (int x = 2; x < 16; x += 4) {
            rivet(x, 1, RIVET, BEIGE_L);
            rivet(x, 14, RIVET, BEIGE_L);
        }
    }

    static void floor() {
        grain(0, 0, 15, 15, TAN, 3);
        // tread plate: little raised bars
        for (int x = 2; x < 16; x += 4) for (int y = 2; y < 16; y += 4) {
            px(x, y, TAN_L);
            px(x + 1, y + 1, TAN_D);
        }
        for (int i = 0; i < 16; i++) {
            px(i, 0, TAN_D);
            px(0, i, TAN_D);
            px(i, 1, TAN_L);
        }
    }

    static void hazard() {
        for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) px(x, y, shade(((x + y) / 4) % 2 == 0 ? HAZ_Y : HAZ_K, R.nextInt(7) - 3));
    }

    static void monitor() {
        grain(0, 0, 15, 15, GLASS, 2);
        for (int y = 9; y < 15; y++) for (int x = 1; x < 15; x++) px(x, y, shade(GLASS_D, R.nextInt(5) - 2));
        // glints
        for (int k = 0; k < 6; k++) {
            px(3 + k, 8 - k, GLASS_L);
            px(4 + k, 8 - k, GLASS_L);
        }
        px(11, 4, GLASS_L);
        px(12, 3, GLASS_L);
        frame(0, 0, 15, 15, BEIGE_D);
        for (int i = 1; i < 15; i++) px(i, 1, 0x557A63);
    }

    static void lamp(int tube, int hot, int glow) {
        grain(0, 0, 15, 15, GREY_L, 2);
        frame(0, 0, 15, 15, GREY_D);
        for (int y = 3; y <= 12; y++) {
            rect(3, y, 5, y, tube);
            rect(10, y, 12, y, tube);
            px(4, y, hot);
            px(11, y, hot);
        }
        for (int x = 2; x <= 13; x++) {
            px(x, 2, glow);
            px(x, 13, glow);
        }
    }

    static void emergency() {
        grain(0, 0, 15, 15, 0x3A3A38, 2);
        frame(0, 0, 15, 15, 0x222220);
        for (int x = 3; x <= 12; x++) for (int y = 3; y <= 12; y++) {
            double d = Math.hypot(x - 7.5, y - 7.5);
            if (d <= 5) px(x, y, d < 2 ? 0xFFB3A0 : d < 3.5 ? 0xF0503A : 0xB52A20);
        }
        for (int x = 3; x <= 12; x += 3) px(x, 7, 0x6E1A14);
    }

    static void cellFloor() {
        grain(0, 0, 15, 15, 0xA4AF9F, 3);
        for (int i = 0; i < 16; i++) {
            px(i, 0, 0x6F7A6B);
            px(0, i, 0x6F7A6B);
            px(i, 8, 0x8A9586);
            px(8, i, 0x8A9586);
        }
        for (int[] p : new int[][]{{2, 2}, {13, 2}, {2, 13}, {13, 13}}) px(p[0], p[1], 0x6F7A6B);
    }

    static void vent() {
        panel(MINT, MINT_D, MINT_L, MINT_LINE, MINT_D, 2);
        for (int x = 2; x <= 13; x++) for (int y = 2; y <= 13; y++) {
            double d = Math.hypot(x - 7.5, y - 7.5);
            if (d <= 6) px(x, y, d > 5 ? 0x8A9A88 : 0x2F3A33);
        }
        // the fan blades
        for (int k = -4; k <= 4; k++) {
            px(8 + k, 8, 0x4E5C52);
            px(8, 8 + k, 0x4E5C52);
        }
        px(8, 8, 0x8A9A88);
    }

    static void cylinder() {
        for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) {
            boolean edge = x == 0 || x == 15;
            pxa(x, y, edge ? 0xFF4E7A7E : (0xD0 << 24) | shade(0x6FD8E0, (x < 5 ? 18 : x > 11 ? -22 : 0) + R.nextInt(5) - 2));
        }
        for (int y = 1; y < 15; y++) {
            pxa(3, y, 0xF0E6FFFF);
            pxa(4, y, 0xC0C8FAFF);
        }
        // bubbles
        for (int k = 0; k < 5; k++) pxa(6 + R.nextInt(6), 2 + R.nextInt(12), 0xE0D8FFFF);
    }

    /** A chunky painted digit (the unit numbers), dark on a mint panel. */
    static void number(int d) {
        panel(MINT, MINT_D, MINT_L, MINT_LINE, MINT_D, 2);
        String[] font = {
                "111111", "110011", "110011", "110011", "110011", "110011", "110011", "111111",
                "001100", "011100", "111100", "001100", "001100", "001100", "001100", "111111",
                "111111", "000011", "000011", "111111", "110000", "110000", "110000", "111111",
                "111111", "000011", "000011", "011111", "000011", "000011", "000011", "111111",
                "110011", "110011", "110011", "111111", "000011", "000011", "000011", "000011",
                "111111", "110000", "110000", "111111", "000011", "000011", "000011", "111111",
                "111111", "110000", "110000", "111111", "110011", "110011", "110011", "111111",
                "111111", "000011", "000011", "000110", "001100", "001100", "001100", "001100",
                "111111", "110011", "110011", "111111", "110011", "110011", "110011", "111111",
                "111111", "110011", "110011", "111111", "000011", "000011", "000011", "111111"};
        for (int row = 0; row < 8; row++) for (int col = 0; col < 6; col++)
            if (font[d * 8 + row].charAt(col) == '1') rect(2 + col * 2, 2 + row * 12 / 8, 3 + col * 2, 1 + (row + 1) * 12 / 8, 0x262A27);
    }

    /** The Sephirot tree poster (L Corp's chart of the departments) on yellowed paper: 32x48, cut into six 16x16 parts. */
    static void poster(String res) throws IOException {
        BufferedImage big = new BufferedImage(32, 48, BufferedImage.TYPE_INT_ARGB);
        img = big;
        R = new Random(4044);
        grain(0, 0, 31, 47, 0xE6DAB4, 4);
        frame(0, 0, 31, 47, 0xA8966A);
        // header lines
        for (int x = 6; x <= 25; x++) px(x, 3, 0x6A5A3C);
        for (int x = 9; x <= 22; x++) px(x, 5, 0x9A8A64);
        // the ten Sephirot and their paths
        int[][] s = {{16, 10}, {24, 15}, {8, 15}, {24, 23}, {8, 23}, {16, 27}, {24, 33}, {8, 33}, {16, 38}, {16, 44}};
        int[][] paths = {{0, 1}, {0, 2}, {1, 2}, {1, 3}, {2, 4}, {3, 4}, {3, 5}, {4, 5}, {0, 5}, {3, 6}, {4, 7}, {5, 6}, {5, 7}, {6, 7}, {6, 8}, {7, 8}, {5, 8}, {8, 9}, {1, 5}, {2, 5}};
        for (int[] p : paths) {
            int[] a = s[p[0]], b = s[p[1]];
            int n = Math.max(Math.abs(b[0] - a[0]), Math.abs(b[1] - a[1]));
            for (int k = 0; k <= n; k++) px(a[0] + (b[0] - a[0]) * k / n, a[1] + (b[1] - a[1]) * k / n, 0x8A7A58);
        }
        for (int[] p : s) {
            for (int dx = -2; dx <= 2; dx++) for (int dy = -2; dy <= 2; dy++) if (dx * dx + dy * dy <= 5) px(p[0] + dx, p[1] + dy, dx * dx + dy * dy >= 4 ? 0x4A3E2A : 0xEFE6C8);
            px(p[0], p[1], 0x6A5A3C);
        }
        // a tear in a corner
        for (int k = 0; k < 4; k++) for (int j = 0; j <= k; j++) pxa(31 - j, 47 - (3 - k), 0);
        for (int part = 0; part < 6; part++) {
            BufferedImage sub = big.getSubimage((part % 2) * 16, (part / 2) * 16, 16, 16);
            img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
            img.getGraphics().drawImage(sub, 0, 0, null);
            File out = new File(res, BLOCK + "lc_sephirot_poster_" + part + ".png");
            out.getParentFile().mkdirs();
            ImageIO.write(img, "png", out);
        }
    }

    /** The containment door: brass frame, brown panel, the green light strip on the hinge side, a purple bar, a porthole up top. */
    static void door(boolean top) {
        R = new Random(top ? 71 : 72);
        grain(0, 0, 15, 15, 0x7A5C38, 3);
        for (int i = 0; i < 16; i++) {
            px(0, i, 0xB49A5E);
            px(15, i, 0xB49A5E);
            px(1, i, 0x8E7642);
            if (top) px(i, 0, 0xB49A5E);
            else px(i, 15, 0xB49A5E);
        }
        // the light strip, segmented
        for (int y = 1; y < 15; y++) {
            px(2, y, y % 3 == 0 ? 0x2E6E38 : 0x5CDB6E);
            px(3, y, y % 3 == 0 ? 0x2E6E38 : 0x8FF09A);
        }
        for (int y = 0; y < 16; y++) {
            px(10, y, 0x8E52B5);
            px(11, y, 0x6A3A8A);
        }
        if (top) {
            // the porthole
            for (int x = 4; x <= 9; x++) for (int y = 3; y <= 12; y++) {
                double d = Math.hypot((x - 6.5) * 1.6, y - 7.5);
                if (d <= 5) px(x, y, d > 4 ? 0x4A3A24 : x < 6 ? 0xCFF2E4 : 0x9FD8C8);
            }
        } else {
            // the handle wheel and a plate
            for (int x = 4; x <= 9; x++) for (int y = 3; y <= 8; y++) {
                double d = Math.hypot(x - 6.5, y - 5.5);
                if (d <= 2.8 && d >= 1.6) px(x, y, 0x3A3A3A);
            }
            px(6, 5, 0x3A3A3A);
            px(7, 6, 0x3A3A3A);
            rect(4, 11, 9, 13, 0xC8B27A);
            for (int x = 5; x <= 8; x++) px(x, 12, 0x6A5A3C);
        }
    }

    static void doorItem() {
        img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        rect(3, 0, 12, 15, 0x7A5C38);
        for (int y = 0; y < 16; y++) {
            px(3, y, 0xB49A5E);
            px(12, y, 0xB49A5E);
            px(4, y, y % 3 == 0 ? 0x2E6E38 : 0x5CDB6E);
            px(9, y, 0x8E52B5);
        }
        for (int x = 3; x <= 12; x++) {
            px(x, 0, 0xB49A5E);
            px(x, 15, 0xB49A5E);
        }
        rect(5, 2, 7, 5, 0x9FD8C8);
        px(6, 10, 0x3A3A3A);
        px(5, 10, 0x3A3A3A);
        px(7, 10, 0x3A3A3A);
        px(6, 9, 0x3A3A3A);
        px(6, 11, 0x3A3A3A);
    }

    static void window() {
        for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) pxa(x, y, 0x40B8E8D8);
        for (int i = 0; i < 16; i++) {
            pxa(i, 0, 0xFF5E6E62);
            pxa(0, i, 0xFF5E6E62);
            pxa(i, 15, 0xFF8A9A88);
            pxa(15, i, 0xFF8A9A88);
        }
        for (int k = 0; k < 7; k++) {
            pxa(3 + k, 10 - k, 0xA0FFFFFF);
            pxa(5 + k, 11 - k, 0x70FFFFFF);
        }
        // the wire mesh in the safety glass
        for (int x = 4; x < 16; x += 4) for (int y = 1; y < 15; y++) if (y % 2 == 0) pxa(x, y, 0x50404A44);
    }

    static void consoleFront() {
        panel(GREY, GREY_D, GREY_L, GREY_D, GREY_D, 2);
        rect(2, 2, 13, 8, 0x1E2A22);
        rect(3, 3, 12, 7, 0x3FA864);
        for (int x = 4; x <= 11; x += 2) px(x, 5, 0xB8F5C8);
        for (int x = 4; x <= 9; x++) px(x, 4, 0x7FE09A);
        // the four work buttons: Instinct, Insight, Attachment, Repression
        int[] c = {0xD94A3A, 0xE8D25A, 0x5A8AE0, 0x9A5AC8};
        for (int k = 0; k < 4; k++) {
            rect(2 + k * 3, 11, 3 + k * 3, 12, c[k]);
            px(2 + k * 3, 11, shade(c[k], 50));
        }
    }

    static void consoleTop() {
        grain(0, 0, 15, 15, GREY_D, 3);
        frame(0, 0, 15, 15, 0x3A3832);
        for (int x = 3; x <= 12; x += 3) for (int y = 3; y <= 12; y += 3) px(x, y, GREY_L);
    }

    static void terminalFront() {
        panel(BEIGE, BEIGE_D, BEIGE_L, LINE, RIVET, 2);
        rect(2, 2, 13, 9, 0x1C2620);
        rect(3, 3, 12, 8, 0x2F8F5A);
        // the E.G.O list: three rows with bars
        for (int k = 0; k < 3; k++) {
            int y = 4 + k * 2;
            px(4, y, 0xFFE07A);
            for (int x = 6; x <= 6 + 5 - k; x++) px(x, y, 0xA8F5C0);
        }
        // the Enkephalin gauge
        rect(3, 11, 12, 12, 0x2A2A26);
        rect(3, 11, 9, 12, EKP);
        rect(6, 14, 9, 14, LINE);
    }

    static void machine(boolean cap) {
        grain(0, 0, 15, 15, OLIVE, 4);
        for (int i = 0; i < 16; i++) {
            px(i, cap ? 15 : 0, COPPER);
            px(i, cap ? 14 : 1, COPPER_D);
            px(i, cap ? 0 : 15, OLIVE_D);
        }
        for (int x = 2; x < 16; x += 5) {
            rivet(x, cap ? 12 : 3, OLIVE_D, shade(OLIVE, 30));
            rivet(x, cap ? 4 : 12, OLIVE_D, shade(OLIVE, 30));
        }
        // a gauge
        for (int x = 5; x <= 10; x++) for (int y = 5; y <= 10; y++) {
            double d = Math.hypot(x - 7.5, y - 7.5);
            if (d <= 2.9) px(x, y, d > 2 ? 0x2A2E22 : cap ? 0xE6E0C8 : 0x8FF09A);
        }
        px(8, 7, 0xC83A2A);
    }

    static final int LIQUID_FRAMES = 16;

    /** The tank glass: a faint tint, no edges (panes side by side join into one sheet; the posts are their own model). */
    static void tankGlass() {
        for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) pxa(x, y, 0x40A8E8DC);
        // one soft streak of reflection, low and slanted
        for (int i = 0; i < 6; i++) pxa(3 + i, 12 - i, 0x60E8FFF8);
    }

    /**
     * Enkephalin, animated (16 frames, tiled down the sheet): green-cyan, glowing, with slow bands of light drifting up and
     * specks rising through it; the surface: brighter, with ripples rolling across it.
     */
    static void liquid(boolean top) {
        for (int f = 0; f < LIQUID_FRAMES; f++) {
            double ph = f * Math.PI * 2 / LIQUID_FRAMES;
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) {
                double v;
                if (top) v = Math.sin((x + y) * 0.7 + ph) * 0.5 + Math.sin((x - y) * 0.45 - ph * 2) * 0.5;
                else v = Math.sin(y * 0.55 + ph + Math.sin(x * 0.6) * 0.8) * 0.7 + Math.sin(x * 0.9 - ph) * 0.3;
                int d = (int) (v * (top ? 22 : 16));
                int base = top ? EKP_L : EKP;
                int a = top ? 0xE0 : 0xC8;
                pxa(x, f * 16 + y, (a << 24) | shade(base, d - (top ? 18 : 0)));
            }
            // specks drifting up through it
            if (!top) for (int k = 0; k < 4; k++) {
                int sx = (k * 5 + 2) % 16, sy = Math.floorMod(14 - f - k * 4, 16);
                pxa(sx, f * 16 + sy, 0xF0000000 | EKP_L);
            }
        }
    }

    /** A bubble of Enkephalin: a bright ring, clear inside, a glint at the top left. */
    static void bubble(int size) {
        double r = 1.6 + size * 0.9, c = 3.5;
        for (int x = 0; x < 8; x++) for (int y = 0; y < 8; y++) {
            double d = Math.hypot(x - c, y - c);
            if (d <= r + 0.5 && d >= r - 0.7) pxa(x, y, 0xF0000000 | EKP_L);
            else if (d < r - 0.7) pxa(x, y, 0x5045E2BC);
        }
        int g = (int) Math.round(c - r * 0.5);
        pxa(g, g, 0xFFFFFFFF);

    }
}
