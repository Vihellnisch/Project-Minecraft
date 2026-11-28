import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * Der Freischütz and his gear, painted after Lobotomy Corporation's art of him (_ref/freischutz/lobcorp/assets): his skin
 * (shadow head, dark grey military coat with belt, gold chain and a red brooch at the collar, blue gloves with gold cuffs),
 * the eye mask (two burning blue eyes), the extras sheet (blue cloth, gold trim, shadow, coat grey, the rifle's metal, gold
 * and blue, the bullet's glow), the Magic Bullet suit (armour layer and icon), the Darkflame Pipe, his materials (Magic
 * Bullet Shell, Dark Flame Ember) and the egg.
 *
 * Usage: java tools/GenFreischutzTextures.java [resources dir]
 */
public class GenFreischutzTextures {
    static BufferedImage img;
    static Random R;
    static final String TEX = "assets/projectminecraft/textures/";

    static final int SHADOW = 0x17171C, SHADOW_L = 0x24242B, COAT = 0x3B3B41, COAT_D = 0x2C2C31, COAT_L = 0x4A4A51;
    static final int BLUE = 0x2B3F8A, BLUE_D = 0x1D2B62, BLUE_L = 0x3D56B0, GOLD = 0xD9B13B, GOLD_D = 0x9C7A22, GOLD_L = 0xF3D77A;
    static final int GLOVE = 0x263A7A, GLOVE_D = 0x1A2856, BLACK = 0x0E0E12, RED = 0xC2302A, WHITE = 0xE8E4DA;
    static final int NAVY = 0x22304F, NAVY_L = 0x34486E;
    static final int EYE = 0x5AA8FF, EYE_HOT = 0xD8F0FF, METAL = 0x26272C, METAL_L = 0x3E4048;

    public static void main(String[] args) throws IOException {
        String res = args.length > 0 ? args[0] : "src/main/resources";
        write(res, TEX + "entity/freischutz/freischutz.png", 256, 256, GenFreischutzTextures::sheet);
        write(res, TEX + "entity/freischutz/freischutz_eyes.png", 256, 256, GenFreischutzTextures::eyes);
        write(res, TEX + "models/armor/magic_bullet_layer_1.png", 256, 128, GenFreischutzTextures::coatLayer);
        write(res, TEX + "item/magic_bullet_suit.png", 16, 16, GenFreischutzTextures::suitIcon);
        write(res, TEX + "item/magic_bullet.png", 16, 16, GenFreischutzTextures::rifleIcon);
        write(res, TEX + "entity/freischutz/rifle.png", 128, 128, GenFreischutzTextures::rifleModel);
        write(res, TEX + "entity/freischutz/pipe.png", 64, 64, GenFreischutzTextures::pipeModel);
        write(res, TEX + "entity/freischutz/pipe_glow.png", 64, 64, GenFreischutzTextures::pipeGlow);
        write(res, TEX + "block/dark_fire_0.png", 16, 512, () -> darkFire(0));
        write(res, TEX + "block/dark_fire_1.png", 16, 512, () -> darkFire(1));
        write(res, TEX + "mob_effect/dark_flame.png", 18, 18, GenFreischutzTextures::darkFlameIcon);
        write(res, TEX + "mob_effect/fragile.png", 18, 18, GenFreischutzTextures::fragileIcon);
        write(res, TEX + "item/darkflame_pipe.png", 16, 16, GenFreischutzTextures::pipeIcon);
        write(res, TEX + "item/magic_bullet_shell.png", 16, 16, GenFreischutzTextures::shellIcon);
        write(res, TEX + "item/dark_flame_ember.png", 16, 16, GenFreischutzTextures::emberIcon);
        write(res, TEX + "block/freischutz_egg.png", 16, 16, GenFreischutzTextures::egg);
        for (int i = 0; i < 4; i++) {
            int ii = i;
            write(res, TEX + "particle/dark_flame_" + i + ".png", 8, 8, () -> darkFlame(ii));
        }
        write(res, TEX + "block/freischutz_egg_shadow.png", 16, 16, GenFreischutzTextures::eggShadow);
        write(res, TEX + "block/freischutz_egg_flame.png", 16, 16, GenFreischutzTextures::eggFlame);
        write(res, TEX + "block/freischutz_egg_fog.png", 16, 16, GenFreischutzTextures::eggFog);
        write(res, TEX + "block/freischutz_egg_cape.png", 16, 16, () -> cloth(0, 0, 15, 15, BLUE, BLUE_D, BLUE_L));
        write(res, TEX + "block/freischutz_egg_gold.png", 16, 16, () -> grain(0, 0, 15, 15, GOLD, 10));
        write(res, TEX + "block/freischutz_egg_gem.png", 16, 16, GenFreischutzTextures::eggGem);
    }

    static void write(String res, String path, int w, int h, Runnable paint) throws IOException {
        img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        R = new Random(path.hashCode());
        paint.run();
        File out = new File(res, path);
        out.getParentFile().mkdirs();
        ImageIO.write(img, "png", out);
        System.out.println("wrote " + out);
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

    /** Cloth: a base with soft vertical folds. */
    static void cloth(int x0, int y0, int x1, int y1, int base, int dark, int light) {
        for (int x = x0; x <= x1; x++) {
            int fold = (x * 7 + 3) % 9;
            int c = fold == 0 ? dark : fold == 4 ? light : base;
            for (int y = y0; y <= y1; y++) px(x, y, shade(c, R.nextInt(5) - 2));
        }
    }

    // ------------------------------------------------------------------ him

    /**
     * His sheet (see FreischutzRenderer): the torso laid out for an 8x12x4 box at (0,0) (front face (4,4)-(11,15)), the head
     * for a 6x6x6 box at (0,16), and plain colour areas for everything else.
     */
    static void sheet() {
        // the torso (10x12x5 box at (0,0): front face (5,5)-(14,16)): grey coat all round; on the front, the coat's edge and its
        // buttons, the belt with its silver IOI buckle, the gold chain hanging in a loop from it
        cloth(0, 0, 29, 16, COAT, COAT_D, COAT_L);
        rect(5, 5, 14, 5, COAT_D);
        for (int y = 6; y <= 13; y++) px(10, y, COAT_D);
        for (int y = 8; y <= 12; y += 2) {
            px(8, y, GOLD);
            px(12, y, GOLD);
        }
        px(8, 8, GOLD_L);
        px(12, 8, GOLD_L);
        rect(0, 14, 29, 15, BLACK);
        rect(8, 14, 11, 15, GOLD);
        px(9, 14, GOLD_L);
        rect(9, 15, 10, 15, 0x3A2C0C);
        // the head (6x6x6 box at (0,17)): shadow, a little lighter where the face is
        grain(0, 17, 23, 28, SHADOW, 3);
        rect(6, 23, 11, 25, SHADOW_L);
        px(7, 25, BLACK);
        px(10, 25, BLACK);
        // coat grey, shadow black, blue cloth
        cloth(30, 0, 63, 23, COAT, COAT_D, COAT_L);
        grain(64, 0, 127, 31, BLACK, 3);
        for (int x = 64; x < 128; x += 5) for (int y = 0; y < 32; y++) if ((x + y * 3) % 11 == 0) px(x, y, SHADOW_L);
        cloth(0, 32, 63, 63, BLUE, BLUE_D, BLUE_L);
        // gold: long edges, flat edges
        grain(64, 32, 71, 79, GOLD, 8);
        for (int y = 32; y < 80; y++) px(66, y, GOLD_L);
        grain(72, 32, 127, 41, GOLD, 8);
        for (int x = 72; x < 128; x++) px(x, 33, GOLD_L);
        // the rifle: barrel metal, receiver gold (engraved), the bullet's glow
        grain(72, 42, 75, 89, 0x1C2440, 3);
        for (int y = 42; y < 90; y++) px(73, y, 0x2E3A62);
        grain(76, 42, 87, 57, GOLD, 10);
        for (int x = 76; x < 88; x++) for (int y = 42; y < 58; y++) if ((x + y) % 4 == 0) px(x, y, GOLD_D);
        for (int x = 104; x < 120; x++) for (int y = 42; y < 58; y++) px(x, y, shade(0xCFE8FF, R.nextInt(9) - 4));
        // the head (8x8x8 box at (128,0), front face (136,8)-(143,15)): shadow, the eyes on rows 3-4 (slanted, burning)
        grain(128, 0, 159, 15, SHADOW, 3);
        rect(137, 10, 142, 13, SHADOW_L);
        int[][] eyePx = {{137, 11}, {138, 11}, {138, 12}, {142, 11}, {141, 11}, {141, 12}};
        for (int[] e : eyePx) px(e[0], e[1], EYE);
        px(138, 12, EYE_HOT);
        px(141, 12, EYE_HOT);
        // hair: pitch-black shadow, a little see-through and ragged like fog, thinner toward the flames' tips (the tongues take
        // their lower, middle and top segments from columns 160, 184 and 208)
        for (int x = 160; x < 256; x++) for (int y = 0; y < 48; y++) {
            int base = x < 184 ? 240 : x < 208 ? 220 : 192;
            int alpha = Math.min(255, base - R.nextInt(40));
            // each tongue takes one of three bands (rows 0, 14, 28), each a different depth of shadow, so neighbouring flames part;
            // grey glints run down them like the light catching smoke, brighter toward the tips
            int band = Math.min(2, y / 14), col = x % 6, run = (y + x / 6 * 5) % 9;
            int c = band == 0 ? 0x09090B : band == 1 ? 0x111114 : 0x18181C;
            int lift = x < 184 ? 0 : x < 208 ? 3 : 6;
            if (col == 1 && run < 6) c = 0x232328;
            else if (col == 2 && run < 3) c = 0x2E2E34;
            else if (col == 4) c = 0x060608;
            pxa(x, y, (alpha << 24) | shade(c, lift + R.nextInt(5) - 2));
        }
        // pale (the pipe): bone-white, a cool shine
        for (int x = 160; x < 192; x++) for (int y = 80; y < 96; y++) px(x, y, shade((x + y) % 5 == 0 ? 0xF4F6FA : 0xD8DCE4, R.nextInt(7) - 3));
        // the egg's gem: faceted blue, light streaks across it
        for (int x = 128; x < 160; x++) for (int y = 80; y < 96; y++) {
            int k = (x - y + 64) % 6, c = k == 0 ? 0xCFE8FF : k < 3 ? 0x5AA0FF : 0x2F63E0;
            px(x, y, shade(c, R.nextInt(7) - 3));
        }
        // smoke (translucent shadow) and haze (fainter), ragged
        for (int x = 0; x < 64; x++) for (int y = 0; y < 32; y++) {
            pxa(128 + x, 48 + y, ((110 + R.nextInt(80)) << 24) | shade(SHADOW, R.nextInt(9) - 4));
            pxa(192 + x, 48 + y, ((30 + R.nextInt(45)) << 24) | shade(0x1C1C26, R.nextInt(9) - 4));
        }
        // mist: the shadow thinning out, ragged, downward (64 rows: dense at the top) and upward (dense at the bottom)
        for (int x = 0; x < 64; x++) for (int y = 0; y < 32; y++) {
            int down = Math.max(30, 235 - y * 12 - R.nextInt(40)), up = Math.max(165, 250 - (31 - y) * 3 - R.nextInt(30));
            pxa(x, 64 + y, (down << 24) | shade(SHADOW, R.nextInt(7) - 3));
            pxa(64 + x, 64 + y, (up << 24) | shade(SHADOW, R.nextInt(7) - 3));
        }
    }

    /** The glow sheet: dark except the two eyes (on the head's front face, just above the scarf) and the bullet. */
    static void eyes() {
        for (int x = 0; x < 128; x++) for (int y = 0; y < 128; y++) img.setRGB(x, y, 0xFF000000);
        int[][] eyePx = {{137, 11}, {138, 11}, {138, 12}, {142, 11}, {141, 11}, {141, 12}};
        for (int[] e : eyePx) px(e[0], e[1], EYE);
        px(138, 12, EYE_HOT);
        px(141, 12, EYE_HOT);
        px(138, 11, EYE_HOT);
        px(141, 11, EYE_HOT);
        int[][] halo = {{136, 11}, {137, 10}, {143, 11}, {142, 10}, {137, 12}, {142, 12}, {138, 13}, {141, 13}};
        for (int[] e : halo) px(e[0], e[1], shade(EYE, -110));
        for (int x = 104; x < 120; x++) for (int y = 42; y < 58; y++) px(x, y, 0xBFE0FF);
        for (int x = 128; x < 160; x++) for (int y = 80; y < 96; y++) px(x, y, (x - y + 64) % 6 == 0 ? 0x9FD0FF : 0x3A6CD8);
    }

    // ------------------------------------------------------------------ the suit

    interface Face {
        /** face: 0 top, 1 bottom, 2 side, 3 front, 4 side, 5 back; x, y within it; returns a colour (0 = leave it). */
        int at(int face, int x, int y, int w, int h);
    }

    /** Paints a box laid out the usual way at (u, v) for a w x h x d box. */
    static void box(int u, int v, int w, int h, int d, Face f) {
        int[][] faces = {{u + d, v, w, d}, {u + d + w, v, w, d}, {u, v + d, d, h}, {u + d, v + d, w, h}, {u + d + w, v + d, d, h}, {u + d + w + d, v + d, w, h}};
        for (int i = 0; i < 6; i++) {
            int[] r = faces[i];
            for (int x = 0; x < r[2]; x++) for (int y = 0; y < r[3]; y++) {
                int c = f.at(i, x, y, r[2], r[3]);
                if (c != 0) px(r[0] + x, r[1] + y, shade(c, R.nextInt(5) - 2));
            }
        }
    }

    static int cloth(int x, int y) {
        int fold = (x * 7 + 3) % 9;
        return fold == 0 ? BLUE_D : fold == 4 ? BLUE_L : BLUE;
    }

    static final int GREY = 0x8A8C92, GREY_D = 0x74767C, GREY_L = 0x9C9EA4, LINING = 0x141C44;

    static int trouser(int x, int y) {
        int f = (x * 5 + y / 3) % 7;
        return f == 0 ? GREY_D : f == 3 ? GREY_L : GREY;
    }

    /** A box laid out at (u, v) in model units, painted two pixels per unit. */
    static void box2(int u, int v, int w, int h, int d, Face f) {
        box(u * 2, v * 2, w * 2, h * 2, d * 2, f);
    }

    /** Navy cloth at two pixels per unit: soft vertical folds. */
    static int cloth2(int x, int y) {
        int f = (x * 2 + y / 9) % 13;
        return f == 0 ? shade(BLUE, -14) : f == 1 ? shade(BLUE, -6) : f == 7 ? shade(BLUE, 9) : BLUE;
    }

    /** A gold band two pixels deep: bright on top, shadowed below. */
    static int band(int row) {
        return row == 0 ? GOLD_L : GOLD_D;
    }

    /**
     * The suit, worn (MagicBulletCoatModel's layout in 128x64 units, painted at 256x128). On the skin: a white shirt with collar
     * points, a black tie with its knot, a grey waistcoat cut in a V with buttons, a black belt with a gold ring buckle, grey
     * trousers with a crease. The coat over it: navy with soft folds, open down the front and edged gold, lapels, a gold collar
     * band, shoulder boards, cuffs with gold bands and a button, a back vent with two buttons, panels hemmed gold and lined dark.
     */
    static void coatLayer() {
        // the waistcoat, on the skin (8x12x4 at (0,0))
        box2(0, 0, 8, 12, 4, (face, x, y, w, h) -> {
            if (face == 1) return 0;
            if (face == 0) return WHITE;
            if (face != 3) return y >= 19 ? GREY_D : GREY;
            double off = Math.abs(x - 7.5);
            // the belt and its ring buckle
            if (y >= 16 && y <= 18) {
                if (x >= 6 && x <= 9) return (x == 6 || x == 9 || y == 16 || y == 18) ? (y == 16 ? GOLD_L : GOLD) : BLACK;
                return y == 16 ? 0x24242A : BLACK;
            }
            if (y >= 19) return y == 19 ? 0x5E6066 : GREY_D;
            // the tie: the knot and a narrow blade
            if (y <= 2 && off <= 1.5) return y == 0 ? 0x1E1E24 : 0x2A2A30;
            if (y <= 12 && off <= 0.5) return y == 12 ? 0x1E1E24 : BLACK;
            // the shirt inside the V of the waistcoat, the collar points
            if (y < 12 - 2 * off && off <= 4.5) {
                if (y <= 3 && off >= 1.5 && off <= 3.5) return y == 3 ? 0xBDB9B0 : WHITE;
                return off >= 3.5 ? 0xCFCBC2 : WHITE;
            }
            if (y >= 12 - 2 * off && y <= 13 - 2 * off) return GREY_D;
            // the buttons of the waistcoat
            if ((x == 5 || x == 10) && (y == 10 || y == 13)) return 0x3A3B40;
            return (x == 3 || x == 12) ? GREY_D : GREY;
        });
        // the coat round it: open down the front, edged gold; the collar band; the back vent and buttons
        box2(24, 0, 8, 12, 4, (face, x, y, w, h) -> {
            int in = Math.min(x, w - 1 - x);
            if (face == 1) return 0;
            if (face == 0) {
                if (in >= 4 && y >= 3) return 0;
                if (y <= 1) return band(y);
                return in == 0 ? GOLD_D : (y == h - 1 && in >= 2) ? GOLD : cloth2(x, y);
            }
            if (face == 3) {
                if (in >= 4) return 0;
                if (in == 2) return GOLD;
                if (in == 3) return GOLD_D;
                return y == 0 ? GOLD : cloth2(x, y);
            }
            if (face == 5) {
                if (y <= 1) return band(y);
                if (y == 2) return BLUE_D;
                if ((x == 4 || x == 5 || x == 10 || x == 11) && (y == 16 || y == 17)) return y == 16 ? GOLD_L : GOLD_D;
                if (y >= 19 && (x == 7 || x == 8)) return x == 7 ? BLUE_D : LINING;
                return cloth2(x, y);
            }
            return y <= 1 ? band(y) : cloth2(x, y);
        });
        // the lapels (2x5x1): a triangle wide at the top, down to a point at the opening; gold round it
        for (int side = 0; side < 2; side++) {
            boolean right = side == 0;
            box2(right ? 48 : 56, 0, 2, 5, 1, (face, x, y, w, h) -> {
                if (face == 0) return GOLD;
                if (face == 1 || face == 5) return 0;
                if (face == 2 || face == 4) return (right ? face == 4 : face == 2) ? GOLD : 0;
                int in = right ? w - 1 - x : x;
                double limit = (h - 1 - y) * (w - 0.5) / (h - 1.0);
                if (in > limit) return 0;
                if (in >= limit - 1.2 || y == 0) return GOLD;
                if (in == 0) return GOLD_D;
                return y % 4 == 1 && in == 1 ? shade(BLUE_L, 12) : BLUE_L;
            });
        }
        // the panels below the waist: hemmed gold, lined dark; the back one carries the vent on
        box2(0, 16, 9, 8, 1, (face, x, y, w, h) -> {
            if (face == 0) return 0;
            if (face == 1) return GOLD;
            if (face == 3) return LINING;
            if (y >= h - 2) return band(y - (h - 2));
            if (face == 5 && (x == 8 || x == 9)) return x == 8 ? BLUE_D : LINING;
            return cloth2(x, y);
        });
        for (int u : new int[]{24, 40}) {
            boolean right = u == 24;
            box2(u, 16, 1, 8, 5, (face, x, y, w, h) -> {
                if (face == 0) return 0;
                if (face == 1) return GOLD;
                if (face == (right ? 4 : 2)) return LINING;
                return y >= h - 2 ? band(y - (h - 2)) : cloth2(x, y);
            });
        }
        for (int side = 0; side < 2; side++) {
            boolean right = side == 0;
            box2(right ? 0 : 8, 32, 2, 8, 1, (face, x, y, w, h) -> {
                if (face == 0) return 0;
                if (face == 1) return GOLD;
                if (face == 5) return LINING;
                if (face == 2 || face == 4) return (right ? face == 4 : face == 2) ? GOLD : y >= h - 2 ? band(y - (h - 2)) : cloth2(x, y);
                int in = right ? w - 1 - x : x;
                if (in == 0) return GOLD_D;
                if (in == 1) return GOLD;
                return y >= h - 2 ? band(y - (h - 2)) : cloth2(x, y);
            });
        }
        // the sleeves: gold at the shoulder seam
        Face sleeve = (face, x, y, w, h) -> {
            if (face == 1) return BLUE_D;
            if (face == 0) return x == 0 || y == 0 || x == w - 1 || y == h - 1 ? GOLD : cloth2(x, y);
            if (y <= 1) return band(y);
            return cloth2(x, y);
        };
        // the cuffs: a gold band, the navy turn-back with a gold button, a gold band
        Face cuff = (face, x, y, w, h) -> {
            if (face == 1) return LINING;
            if (face == 0) return GOLD;
            if (y <= 1) return band(y);
            if (y >= 4) return band(y - 4);
            if (face == 3 && (x == w / 2 - 1 || x == w / 2)) return y == 2 ? GOLD_L : GOLD_D;
            return cloth2(x, y);
        };
        // the shoulder boards: navy edged gold
        Face board = (face, x, y, w, h) -> {
            if (face == 1) return BLUE_D;
            if (face != 0) return band(y);
            if (x == 0 || y == 0 || x == w - 1 || y == h - 1) return GOLD;
            return cloth2(x, y);
        };
        box2(64, 0, 4, 9, 4, sleeve);
        box2(64, 16, 4, 9, 4, sleeve);
        box2(88, 0, 3, 9, 4, sleeve);
        box2(88, 16, 3, 9, 4, sleeve);
        box2(64, 32, 4, 3, 4, cuff);
        box2(84, 32, 4, 3, 4, cuff);
        box2(104, 32, 3, 3, 4, cuff);
        box2(104, 40, 3, 3, 4, cuff);
        box2(64, 48, 5, 1, 5, board);
        box2(88, 48, 5, 1, 5, board);
        box2(64, 56, 4, 1, 5, board);
        box2(88, 56, 4, 1, 5, board);
        // the trousers, on the skin: a crease down the front and back, a seam down the sides
        for (int u : new int[]{0, 16})
            box2(u, 48, 4, 12, 4, (face, x, y, w, h) -> {
                if (face == 0) return 0;
                if (face == 1) return GREY_D;
                if ((face == 3 || face == 5) && x == w / 2) return GREY_L;
                if ((face == 3 || face == 5) && x == w / 2 - 1) return GREY_D;
                if ((face == 2 || face == 4) && x == w / 2) return GREY_D;
                return y >= h - 2 ? GREY_D : (x * 5 + y / 4) % 9 == 0 ? GREY_D : GREY;
            });
    }

    /** The suit, worn: the grey coat with the belt and gold chain, the blue cloak's folds over the shoulders, blue gloves. */
    static void suitLayer() {
        // body (16,16)-(40,32)
        cloth(16, 16, 39, 31, COAT, COAT_D, COAT_L);
        rect(16, 16, 39, 17, BLUE);
        rect(20, 16, 27, 16, GOLD);
        px(22, 20, RED);
        rect(20, 27, 27, 28, BLACK);
        rect(28, 27, 39, 28, BLACK);
        rect(23, 27, 24, 28, 0xC8CCD2);
        int[] chain = {29, 30, 30, 31, 31, 30, 30, 29};
        for (int i = 0; i < 8; i++) px(20 + i, chain[i], (i % 2 == 0) ? GOLD : GOLD_L);
        for (int y = 18; y < 32; y++) px(25, y, COAT_D);
        // arms (40,16)-(56,32): the cloak over the shoulder, the sleeve, the glove
        cloth(40, 16, 55, 31, COAT, COAT_D, COAT_L);
        for (int x = 40; x < 56; x++) {
            for (int y = 16; y < 22; y++) px(x, y, shade(BLUE, R.nextInt(5) - 2));
            px(x, 21, GOLD);
            for (int y = 27; y < 32; y++) px(x, y, shade(GLOVE, R.nextInt(5) - 2));
            px(x, 26, GOLD_D);
        }
    }

    /** His rifle, corner to corner: the blue stock trimmed gold at the bottom left, the gold receiver, the long dark barrel. */
    static void rifleIcon() {
        for (int i = 0; i < 16; i++) {
            int x = i, y = 15 - i;
            if (i < 4) {
                px(x, y, BLUE);
                px(x + 1, y, BLUE_D);
                px(x, y - 1, BLUE_L);
                if (i == 0) px(x, y, GOLD);
            } else if (i < 7) {
                px(x, y, GOLD);
                px(x + 1, y, GOLD_D);
                if (i == 5) px(x, y + 1, GOLD_L);
            } else {
                px(x, y, i % 4 == 2 ? GOLD : 0x1C2440);
                if (i < 15) px(x + 1, y, 0x0E1220);
            }
        }
    }

    static void suitIcon() {
        // the navy greatcoat on its own: shoulder pads, open front over the shirt and tie, belt and buckle, skirt to the hem
        int[][] rows = {{1, 14}, {1, 14}, {2, 13}, {3, 12}, {3, 12}, {3, 12}, {3, 12}, {3, 12}, {3, 12}, {3, 12}, {2, 13}, {2, 13}, {2, 13}};
        for (int i = 0; i < rows.length; i++) for (int x = rows[i][0]; x <= rows[i][1]; x++) {
            int y = i + 2, c = BLUE;
            if (i == 0 && (x <= 3 || x >= 12)) c = GOLD;
            else if (i == 1 && (x == 1 || x == 14)) c = GOLD;
            else if (x == 6 || x == 9) c = i >= 2 ? GOLD : BLUE;
            else if (x == 7 || x == 8) c = i == 0 ? WHITE : i <= 4 ? (x == 7 ? BLACK : WHITE) : i == 7 ? (x == 7 ? GOLD : BLACK) : i <= 9 ? GREY : 0;
            if (i == rows.length - 1 && c == BLUE) c = GOLD;
            if (c == 0) continue;
            px(x, y, shade(c, R.nextInt(7) - 3));
        }
        px(7, 2, WHITE);
        px(8, 2, WHITE);
        for (int y = 9; y <= 11; y++) {
            px(3, y, GOLD);
            px(12, y, GOLD);
        }
        for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) {
            int c = img.getRGB(x, y);
            if ((c >>> 24) != 0) continue;
            // outline
            boolean edge = false;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int nx = x + d[0], ny = y + d[1];
                if (nx >= 0 && ny >= 0 && nx < 16 && ny < 16 && (img.getRGB(nx, ny) >>> 24) != 0 && img.getRGB(nx, ny) != 0xFF0A0A0E) edge = true;
            }
            if (edge) img.setRGB(x, y, 0xFF0A0A0E);
        }
    }

    // ------------------------------------------------------------------ the rifle and the pipe (GearModels)

    static final int WOOD = 0x22357A, WOOD_D = 0x16234F, WOOD_L = 0x3550A2, STEEL = 0x1C1E25, STEEL_D = 0x101116, STEEL_L = 0x383C47, STEEL_H = 0x5C6170;

    /** Blue lacquered wood, the grain running along the length (y). */
    static int wood(int x, int y) {
        int g = (x * 7 + (y / 5) * 3 + (y % 5 == 0 ? 1 : 0)) % 9;
        return g == 0 ? WOOD_D : g == 4 ? WOOD_L : g == 7 ? shade(WOOD, -8) : WOOD;
    }

    /** Engraved gold: a diamond lattice cut dark, a bright fleck in each diamond. */
    static int engraved(int x, int y) {
        if ((x + y * 2) % 7 == 0) return GOLD_D;
        if ((x * 3 + y) % 11 == 5) return GOLD_L;
        return GOLD;
    }

    /** Gold edged: bright on its top row, shadowed on its bottom row. */
    static int gold(int y, int h) {
        return y == 0 ? GOLD_L : y == h - 1 ? GOLD_D : GOLD;
    }

    /**
     * The rifle (GearModels.createRifle's layout, 128x128, a pixel a unit at 2x): blue lacquered wood with gold inlay lines along
     * the stock's edges and a gold star on each side of the butt, a chequered wrist, an engraved gold receiver with a polished
     * frame, gold bands and buttplate, a blued steel barrel with a light running down its top, steel sights.
     */
    static void rifleModel() {
        // the butt (3x11x7): its sides carry the inlay lines and the star; up is the face toward -z
        box(0, 0, 3, 11, 7, (face, x, y, w, h) -> {
            if (face == 0) return GOLD;
            if (face == 1) return WOOD_D;
            if (face == 2 || face == 4) {
                if (x == 1 || x == w - 2) return y % 3 == 0 ? GOLD_L : GOLD;
                // a small four-pointed star inlaid on the side
                int cx = w / 2, cy = 4, dx = Math.abs(x - cx), dy = Math.abs(y - cy);
                if ((dx == 0 && dy <= 2) || (dy == 0 && dx <= 1)) return dx + dy == 0 ? 0x9FD0FF : GOLD_L;
                return wood(x, y);
            }
            return face == 3 ? (x == 1 ? WOOD_L : wood(x, y)) : (x == 1 ? GOLD_D : WOOD_D);
        });
        box(0, 20, 3, 1, 7, (face, x, y, w, h) -> face == 0 ? ((x + y) % 2 == 0 ? GOLD_D : GOLD) : face == 1 ? GOLD_D : x == 0 || x == w - 1 ? GOLD_D : GOLD_L);
        // the wrist (3x9x4): chequered in the middle, gold lines along its edges
        box(24, 0, 3, 9, 4, (face, x, y, w, h) -> {
            if (face == 0 || face == 1) return WOOD_D;
            if (face == 2 || face == 4) {
                if (x == 0 || x == w - 1) return GOLD;
                if (y >= 2 && y <= 6) return (x + y) % 2 == 0 ? WOOD_D : WOOD_L;
                return wood(x, y);
            }
            return face == 3 ? WOOD_L : WOOD_D;
        });
        // the receiver (3x12x5): a polished frame round engraved panels, a dark pin, the breech
        box(40, 0, 3, 12, 5, (face, x, y, w, h) -> {
            if (face == 0 || face == 1) return GOLD_D;
            boolean edge = x == 0 || y == 0 || x == w - 1 || y == h - 1;
            if (face == 2 || face == 4) {
                if (edge) return y == 0 || x == 0 ? GOLD_L : GOLD_D;
                if (x == 2 && y == 3) return STEEL;
                if (x == 2 && y == 8) return STEEL;
                return engraved(x, y);
            }
            if (face == 3) return x == 1 ? GOLD_L : GOLD;
            return edge ? GOLD_D : GOLD;
        });
        // the guard, the lever, the trigger
        Face lever = (face, x, y, w, h) -> face == 3 ? GOLD_L : face == 5 ? GOLD_D : (face == 0 || face == 1) ? GOLD_D : GOLD;
        box(24, 16, 1, 1, 3, lever);
        box(32, 16, 1, 5, 1, lever);
        box(24, 20, 1, 1, 3, lever);
        box(36, 16, 1, 11, 1, lever);
        box(24, 26, 1, 2, 1, (face, x, y, w, h) -> face == 3 ? STEEL_H : STEEL_L);
        // the fore-end (3x14x3)
        box(60, 0, 3, 14, 3, (face, x, y, w, h) -> {
            if (face == 0 || face == 1) return WOOD_D;
            if (face == 2 || face == 4) return x == 0 ? WOOD_L : wood(x, y);
            return face == 3 ? WOOD_L : WOOD_D;
        });
        // the barrel (2x52x2): blued steel, a light down its top, darker underneath, the bore at the muzzle
        box(0, 32, 2, 52, 2, (face, x, y, w, h) -> {
            if (face == 1) return x == 0 && y == 0 ? STEEL_D : 0x050506;
            if (face == 0) return STEEL_D;
            if (face == 3) return x == 0 ? STEEL_H : STEEL_L;
            if (face == 5) return STEEL_D;
            return x == 0 ? STEEL_L : (y % 13 == 6 ? STEEL_L : STEEL);
        });
        // the bands and the sights
        box(76, 0, 3, 1, 4, (face, x, y, w, h) -> face == 0 ? GOLD_L : face == 1 ? GOLD_D : x == 0 ? GOLD_L : GOLD);
        box(76, 8, 2, 1, 2, (face, x, y, w, h) -> face == 0 ? GOLD_L : face == 1 ? GOLD_D : x == 0 ? GOLD_L : GOLD);
        box(76, 12, 2, 2, 1, (face, x, y, w, h) -> face == 3 ? (y == 0 ? STEEL_H : STEEL_L) : STEEL);
        box(76, 16, 1, 1, 1, (face, x, y, w, h) -> GOLD_L);
    }

    static final int BONE = 0xE6DFCF, BONE_D = 0xC4BAA4, BONE_L = 0xF7F2E8, BRIAR = 0x1B1E30, BRIAR_D = 0x111320, BRIAR_L = 0x2B3150;
    static final int FLAME = 0x6FB8FF, FLAME_HOT = 0xD8F0FF, FLAME_D = 0x2A5FD0;

    /**
     * The pipe (GearModels.createPipe's layout, 64x64, a pixel a unit at 4x): a black mouthpiece with a sheen, the bone stem
     * shaded round, a gold band, the dark briar bowl with its grain and a thin gold ring, the gold rim, the Dark Flame inside.
     */
    static void pipeModel() {
        // the mouthpiece (2x2x4)
        box(0, 0, 2, 2, 4, (face, x, y, w, h) -> face == 0 ? 0x2C2C34 : (face == 2 || face == 4) && y == 0 ? 0x34343E : face == 3 ? 0x24242C : 0x141418);
        // the stem (3x3x8): pale on top, shadowed underneath
        box(0, 8, 3, 3, 8, (face, x, y, w, h) -> {
            if (face == 0) return (x + y) % 5 == 0 ? BONE : BONE_L;
            if (face == 1) return BONE_D;
            if (y == 0) return BONE_L;
            if (y == h - 1) return BONE_D;
            return (x * 3 + y) % 7 == 0 ? BONE_D : BONE;
        });
        // the band (4x4x2)
        box(24, 0, 4, 4, 2, (face, x, y, w, h) -> face == 0 ? GOLD_L : face == 1 ? GOLD_D : gold(y, h));
        // the shank (3x3x2)
        box(24, 8, 3, 3, 2, (face, x, y, w, h) -> face == 0 ? BRIAR_L : y == h - 1 ? BRIAR_D : BRIAR);
        // the bowl (6x9x6 with 7x9x4 and 4x9x7 rounding it): briar grain curling up, a gold ring two thirds up
        Face briar = (face, x, y, w, h) -> {
            if (face == 0 || face == 1) return BRIAR_D;
            if (y == 2) return GOLD;
            if (y == 3) return GOLD_D;
            if (y == h - 1) return BRIAR_D;
            int g = (x * 2 + y + (x * y) % 3) % 6;
            return g == 0 ? BRIAR_L : g == 3 ? BRIAR_D : BRIAR;
        };
        box(0, 24, 6, 9, 6, briar);
        box(30, 42, 7, 9, 4, briar);
        box(0, 48, 4, 9, 7, briar);
        box(24, 56, 5, 1, 5, (face, x, y, w, h) -> BRIAR_D);
        // the rim (6x1x6): gold, its hole showing the flame
        box(30, 24, 6, 1, 6, (face, x, y, w, h) -> {
            if (face == 0) return x == 0 || y == 0 || x == w - 1 || y == h - 1 ? GOLD_L : x == 1 || y == 1 || x == w - 2 || y == h - 2 ? GOLD : 0;
            return face == 1 ? GOLD_D : GOLD;
        });
        // the flame (4x1x4)
        box(30, 34, 4, 1, 4, (face, x, y, w, h) -> {
            if (face != 0) return FLAME_D;
            int d = Math.max(Math.abs(2 * x - 3), Math.abs(2 * y - 3));
            return d == 1 ? FLAME_HOT : FLAME;
        });
    }

    /** The pipe's glow: black except the flame (and a faint glint on the rim's inner edge). */
    static void pipeGlow() {
        for (int x = 0; x < 64; x++) for (int y = 0; y < 64; y++) img.setRGB(x, y, 0xFF000000);
        box(30, 34, 4, 1, 4, (face, x, y, w, h) -> {
            if (face != 0) return 0x1A3A90;
            int d = Math.max(Math.abs(2 * x - 3), Math.abs(2 * y - 3));
            return d == 1 ? FLAME_HOT : FLAME;
        });
    }

    // ------------------------------------------------------------------ Dark Flame burn (the fire on burning things)

    /**
     * Dark fire, 32 frames of 16x16 stacked (an animated block-atlas sprite, like fire_0 and fire_1): tongues of flame licking up,
     * black at the root, deep navy in the body, a blue rim and pale blue tips, gaps flickering through near the top.
     */
    static void darkFire(int variant) {
        double ph = variant * 2.3;
        for (int f = 0; f < 32; f++) {
            double t = f / 32.0 * Math.PI * 2;
            for (int x = 0; x < 16; x++) {
                // each column's flame height: a few slow waves, travelling, plus a quick flicker
                double hgt = 9.5 + 3.2 * Math.sin(x * 0.85 + t * 2 + ph) + 2.2 * Math.sin(x * 1.9 - t * 3 + ph * 1.7)
                        + 1.3 * Math.sin(x * 3.7 + t * 5) + (variant == 1 ? -1.5 + 2.5 * Math.cos(x * 0.4 - t) : 0);
                for (int y = 0; y < 16; y++) {
                    double up = 15 - y; // 0 at the bottom row
                    double k = up / Math.max(3, hgt);
                    if (k > 1) continue;
                    // holes eaten out near the top
                    double hole = Math.sin(x * 2.9 + y * 1.7 + t * 4 + ph) + Math.sin(x * 1.3 - y * 2.3 - t * 3);
                    if (k > 0.55 && hole > 1.25 - k * 0.6) continue;
                    int c;
                    if (k > 0.9) c = 0xA8D2FF;
                    else if (k > 0.78) c = 0x4F7FEA;
                    else if (k > 0.62) c = 0x2546B8;
                    else if (k > 0.4) c = 0x121C4A;
                    else if (k > 0.2) c = 0x0A0E24;
                    else c = 0x05060E;
                    // the rim: a blue edge where the flame meets air beside it
                    boolean edge = x == 0 || x == 15 || up / Math.max(3, 9.5 + 3.2 * Math.sin((x + 1) * 0.85 + t * 2 + ph)) > 1;
                    if (edge && k > 0.3 && k <= 0.62) c = 0x2546B8;
                    px(x, f * 16 + y, shade(c, R.nextInt(7) - 3));
                }
            }
        }
    }

    /** Fragile's icon: a pale shield cracked through, a blue glint in the break. */
    static void fragileIcon() {
        for (int y = 2; y < 17; y++) for (int x = 2; x < 16; x++) {
            double w = y < 10 ? 6.5 : 6.5 - (y - 10) * 0.95;
            if (Math.abs(x + 0.5 - 9) > w) continue;
            boolean rim = Math.abs(x + 0.5 - 9) > w - 1.2 || y == 2;
            px(x, y, rim ? 0x8A8E9C : (x + y) % 5 == 0 ? 0xC9CCD6 : 0xB4B8C4);
        }
        int[][] crack = {{9, 2}, {9, 3}, {8, 4}, {8, 5}, {9, 6}, {10, 7}, {10, 8}, {9, 9}, {8, 10}, {8, 11}, {9, 12}, {9, 13}, {10, 14}, {7, 8}, {6, 9}, {11, 11}, {12, 12}};
        for (int[] c : crack) px(c[0], c[1], 0x15161C);
        px(9, 7, 0x6FA0F4);
        px(8, 11, 0x4F7FEA);
        for (int x = 0; x < 18; x++) for (int y = 0; y < 18; y++) {
            if ((img.getRGB(x, y) >>> 24) != 0) continue;
            for (int[] dd : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int nx = x + dd[0], ny = y + dd[1];
                if (nx >= 0 && ny >= 0 && nx < 18 && ny < 18 && (img.getRGB(nx, ny) >>> 24) != 0 && img.getRGB(nx, ny) != 0xFF07080F) {
                    img.setRGB(x, y, 0xFF07080F);
                    break;
                }
            }
        }
    }

    /** The effect's icon: a single black flame with a blue rim and a pale tip, outlined dark. */
    static void darkFlameIcon() {
        for (int y = 1; y < 17; y++) for (int x = 1; x < 17; x++) {
            double cx = 9 + (y < 9 ? 0.9 * Math.sin(y * 0.8) : 0);
            double w = y < 3 ? 0.55 : y < 11 ? 0.55 + (y - 3) * 0.68 : Math.sqrt(Math.max(0, 36 - (y - 11) * (y - 11) * 1.2));
            double d = Math.abs(x + 0.5 - cx);
            if (d > w) continue;
            double k = d / Math.max(0.6, w);
            int c = y < 4 ? 0xA8D2FF : k > 0.72 ? 0x4F7FEA : k > 0.45 ? 0x2546B8 : y > 9 ? 0x05060E : 0x121C4A;
            if (y >= 4 && y < 7 && k < 0.4) c = 0x6FA0F4;
            px(x, y, c);
        }
        for (int x = 0; x < 18; x++) for (int y = 0; y < 18; y++) {
            if ((img.getRGB(x, y) >>> 24) != 0) continue;
            for (int[] dd : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int nx = x + dd[0], ny = y + dd[1];
                if (nx >= 0 && ny >= 0 && nx < 18 && ny < 18 && (img.getRGB(nx, ny) >>> 24) != 0 && img.getRGB(nx, ny) != 0xFF07080F) {
                    img.setRGB(x, y, 0xFF07080F);
                    break;
                }
            }
        }
    }

    // ------------------------------------------------------------------ the gift and the materials

    static void pipeIcon() {
        // a black pipe side on: the bowl on the right with Dark Flame glowing in it, the stem running left, a gold band, smoke
        for (int y = 5; y <= 11; y++) for (int x = 9; x <= 13; x++) {
            boolean round = !((y == 11 && (x == 9 || x == 13)));
            if (round) px(x, y, x == 9 ? 0x2A2A32 : BLACK);
        }
        rect(10, 5, 12, 5, 0x3A6CFF);
        px(11, 5, 0xBFE0FF);
        rect(10, 6, 12, 6, 0x1E3A9A);
        for (int x = 1; x <= 8; x++) {
            int y = 9 - (8 - x) / 4;
            px(x, y, 0x2A2A32);
            px(x, y + 1, BLACK);
        }
        px(8, 9, GOLD);
        px(8, 10, GOLD_D);
        px(0, 7, BLACK);
        int[][] smoke = {{11, 3}, {12, 2}, {11, 1}, {10, 0}};
        for (int[] sm : smoke) pxa(sm[0], sm[1], 0xB0B8C8E8);
    }

    static void shellIcon() {
        // a brass casing standing up, its rim, and the blue-white bullet in it
        rect(6, 7, 9, 13, GOLD);
        for (int y = 7; y <= 13; y++) {
            px(6, y, GOLD_L);
            px(9, y, GOLD_D);
        }
        rect(5, 14, 10, 14, GOLD_D);
        px(5, 14, 0x6A5216);
        rect(6, 6, 9, 6, GOLD_D);
        rect(6, 4, 9, 5, 0x3A6CFF);
        rect(7, 2, 8, 3, 0x8FC0FF);
        px(7, 2, 0xD8F0FF);
        px(6, 4, 0x8FC0FF);
        pxa(7, 1, 0x80D8F0FF);
        pxa(8, 0, 0x50D8F0FF);
    }

    static void emberIcon() {
        // Dark Flame: a black flame with a blue heart
        int[][] rows = {{7, 8}, {6, 8}, {6, 9}, {5, 9}, {5, 10}, {4, 10}, {4, 11}, {4, 11}, {4, 11}, {5, 11}, {5, 10}, {6, 9}};
        for (int i = 0; i < rows.length; i++) for (int x = rows[i][0]; x <= rows[i][1]; x++) px(x, i + 3, (x + i) % 3 == 0 ? 0x1C1C2A : BLACK);
        int[][] heart = {{7, 8}, {7, 8}, {6, 9}, {6, 9}, {7, 8}};
        for (int i = 0; i < heart.length; i++) for (int x = heart[i][0]; x <= heart[i][1]; x++) px(x, i + 8, i == 2 ? 0x8FC0FF : 0x3A6CFF);
        px(7, 1, BLACK);
        px(9, 2, BLACK);
        pxa(10, 0, 0x803A6CFF);
    }

    /** The egg's core: shadow, black with charcoal streaks. */
    static void eggShadow() {
        for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) {
            int c = (x * 5 + y * 3) % 7 == 0 ? 0x1E1E23 : (x + y * 2) % 11 == 0 ? 0x2A2A30 : 0x0C0C0F;
            px(x, y, shade(c, R.nextInt(5) - 2));
        }
    }

    /** A tongue of black flame: wide at the bottom, ragged, licking up to a point, with bites out of its edges; a grey rim. */
    static void eggFlame() {
        double lean = 2.0;
        for (int y = 0; y < 16; y++) {
            double t = (15 - y) / 15.0;                       // 0 at the bottom, 1 at the tip
            double half = 7.5 * Math.pow(1 - t, 0.8) + 0.4;
            double cx = 7.5 + lean * t * t + Math.sin(t * 7) * 0.8;
            for (int x = 0; x < 16; x++) {
                double d = Math.abs(x - cx);
                if (d > half) continue;
                // bites: notches cut into the edges
                if (d > half - 1.8 && ((y * 7 + x * 3) % 9 == 0 || (y % 5 == 2 && x < cx))) continue;
                boolean rim = d > half - 1.0;
                int c = rim ? 0x5A5A64 : d > half - 2.2 ? 0x22222A : ((x + y) % 6 == 0 ? 0x18181D : 0x0A0A0D);
                int a = rim ? 225 : 248;
                pxa(x, y, (a << 24) | shade(c, R.nextInt(5) - 2));
            }
        }
    }

    /** Fog: a soft dark haze, thickest in the middle, ragged. */
    static void eggFog() {
        for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) {
            double dx = (x - 7.5) / 7.5, dy = (y - 9.0) / 8.0;
            double d = Math.sqrt(dx * dx + dy * dy);
            int a = (int) Math.max(0, (1 - d) * 175 - R.nextInt(40));
            if (a > 0) pxa(x, y, (a << 24) | shade(0x14141A, R.nextInt(7) - 3));
        }
    }

    /** The blue star: four long points, each face cut in two shades like a gem, a dark outline and a bright glint. */
    static void eggGem() {
        int[] shades = {0xCFE8FF, 0x6FB4FF, 0x2F63E0, 0x1E3FA8};
        for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) {
            double dx = Math.abs(x - 7.5) / 7.5, dy = Math.abs(y - 7.5) / 7.5;
            double f = Math.sqrt(dx) + Math.sqrt(dy);
            if (f > 1.0) continue;
            int c;
            if (f > 0.86) c = 0x0E1A3A;
            else {
                boolean left = x < 8, top = y < 8, steep = dy > dx;
                int q = top ? (left ? 0 : 1) : (left ? 2 : 3);
                c = shades[q];
                if (steep) c = shade(c, -22);
            }
            px(x, y, c);
        }
        px(6, 6, 0xFFFFFF);
        px(7, 6, 0xFFFFFF);
        px(6, 7, 0xFFFFFF);
        px(7, 3, 0xE8F4FF);
    }

    /** Dark Flame, frame i of 4: a black tongue with a blue rim, licking up, thinner each frame. */
    static void darkFlame(int f) {
        double sway = (f % 2 == 0 ? 0.6 : -0.6);
        for (int y = 0; y < 8; y++) {
            double t = (7 - y) / 7.0;
            double half = (3.4 - f * 0.45) * Math.pow(1 - t, 0.7) + 0.3, cx = 3.5 + sway * t * t;
            if (y < f) continue;
            for (int x = 0; x < 8; x++) {
                double d = Math.abs(x - cx);
                if (d > half) continue;
                boolean rim = d > half - 0.7 || (y == f && d > half - 1.2);
                int c = rim ? 0x2A4FCC : d > half - 1.4 ? 0x10162E : 0x050508;
                pxa(x, y, ((rim ? 235 : 245) << 24) | c);
            }
        }
    }

    static void egg() {
        // a sealed dark shell, blue light leaking from rune cracks
        grain(0, 0, 15, 15, 0x1E2230, 4);
        for (int x = 0; x < 16; x++) px(x, 0, 0x2C3244);
        int[][] crack = {{3, 2}, {4, 3}, {4, 4}, {5, 5}, {6, 5}, {7, 6}, {7, 7}, {8, 8}, {10, 8}, {11, 9}, {11, 10}, {12, 11}, {9, 9}, {9, 10}, {8, 11}, {8, 12}};
        for (int[] c : crack) px(c[0], c[1], 0x4C8DFF);
        px(7, 6, 0xBFE0FF);
        px(11, 10, 0xBFE0FF);
        // a ring of runes round the middle
        for (int x = 1; x < 16; x += 3) {
            px(x, 13, 0x3A6CFF);
            px(x + 1, 14, 0x2A4CB0);
        }
    }
}
