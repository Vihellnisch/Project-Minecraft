package com.slop.projectminecraft.client.identity;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.identity.WildHuntKit;
import com.slop.projectminecraft.registry.ModItems;
import com.slop.projectminecraft.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

import static com.slop.projectminecraft.client.identity.MirrorFx.*;

/**
 * Faust's Mirror terminal (inside Mephistopheles' door), laid out as Limbus's Identity screen is: on the left your reflection in
 * the Wild Hunt's gear fills the half like ID art (faint glass cracks over it), a column of square icons at its top left
 * (leave, the kit's controls, Eyepatch, the Mirror Worlds, reflection only) and Status and Coffin at its foot. On the right your
 * name ghosted big, the emblem and the Identity's banner, the Sync box (Extract / Thread Run) and the tier box (the red-gold
 * bars and the yellow Uptie), the Summary / Skill / Uptie tabs and their panel: the skill row as seven-sided sin-coloured
 * badges with coin pips. An uptie or an extract plays its own cutscene ({@link MirrorCutscene}) once the server confirms it.
 * The server checks it all; this only asks.
 */
public class MirrorScreen extends Screen {
    /** What the terminal was told; by ID where it's per world (the {@code sel}ected one is read through vision() and the rest). */
    public record State(boolean first, int visions, int extracted, int synced, int[] threads, int cards, int[] tiers, int[] uptieCosts, int pe, int runCost) {
        int at(int[] a, int id) {
            return id >= 0 && id < a.length ? a[id] : 0;
        }
    }

    static final int LIST = 6;
    static final String[] ROMAN = {"I", "II", "III"};
    /** Wild Hunt Heathcliff's skills, by their sins in Limbus: Wrath, Envy, Gloom, Gloom, Lust (the defence, O Dullahan). */
    static final String[][] SKILLS_W = {{"beheading", "procession", "requiem", "lament", "dullahan"},
            // the Middle Big Brother's: Kicking (Wrath), Watch Your Back!, MY HAIR COUPONS!!!, EXTERMINATION, Payback (Envy, the defence)
            {"kicking", "watch_back", "coupons", "extermination", "payback"},
            // the Thumb East Capo IIII's: Double Slash - Blast (Sloth), Triple Slash - Blast (Lust), Tanglecleaver and the Flurry (Wrath),
            // "I'm Burning Up." (Sloth, the defence)
            {"double_slash", "triple_slash", "tanglecleaver", "flurry", "burning_up"},
            // the Ring Fauvist Docent's: Vehement Overpainting (Gloom), Expression of Primary Colors (Envy), Déchaînement Brutal and
            // Burst Forth (Lust), Trimming the Medium (Lust, the defence)
            {"overpainting", "primary_colors", "dechainement", "burst_forth", "trimming"},
            // the Lord of Hongyuan's: I Wish to Open the Path, Tarnished Blood's Absolute Cleaver, Answer Me, Heishou Packs, I Carve the
            // Path of a Lord (Lonesome Stand), Heishou Keenclaw (the defence)
            {"open_path", "absolute_cleaver", "answer_me", "carve_path", "keenclaw"},
            {"volition", "will", "brand", "distortion", "faith"}};
    static final int[][] SIN_W = {{0xFFE0322A, 0xFF9A4AD8, 0xFF2AA6C8, 0xFF2AA6C8, 0xFFF08A24},
            {0xFFE0322A, 0xFF9A4AD8, 0xFF9A4AD8, 0xFF9A4AD8, 0xFF9A4AD8},
            {0xFFE8B830, 0xFFF08A24, 0xFFE0322A, 0xFFE0322A, 0xFFE8B830},
            {0xFF2AA6C8, 0xFF9A4AD8, 0xFFF08A24, 0xFFF08A24, 0xFFF08A24},
            // (Gloom, Gluttony, Pride, Pride, Gluttony)
            {0xFF2AA6C8, 0xFF86AC2C, 0xFF3A62D8, 0xFF3A62D8, 0xFF86AC2C},
            // (Gloom, Pride, Envy, Envy, Pride)
            {0xFF2AA6C8, 0xFF3A62D8, 0xFF9A4AD8, 0xFF9A4AD8, 0xFF3A62D8}};
    static final int[][] COINS_W = {{2, 3, 2, 2, 2}, {3, 2, 3, 2, 1}, {2, 3, 3, 5, 1}, {1, 2, 4, 4, 2}, {3, 3, 1, 5, 3}, {3, 1, 1, 4, 2}};
    static final String[][] RANK_W = {{"I", "II", "III", "III", "DEF"}, {"I", "II", "III", "III", "DEF"}, {"I", "II", "III", "III", "DEF"},
            {"I", "II", "III", "III", "DEF"}, {"I", "II", "III", "III", "DEF"}, {"I", "II", "III", "EX", "DEF"}};
    static final ResourceLocation[][] GLYPH_W = {
            {tex("skill_beheading"), tex("skill_procession"), tex("skill_requiem"), tex("skill_lament"), tex("skill_dullahan")},
            {tex("skill_kicking"), tex("skill_watch_back"), tex("skill_coupons"), tex("skill_extermination"), tex("skill_payback")},
            {tex("skill_double_slash"), tex("skill_triple_slash"), tex("skill_tanglecleaver"), tex("skill_flurry"), tex("skill_burning_up")},
            {tex("skill_overpainting"), tex("skill_primary_colors"), tex("skill_dechainement"), tex("skill_burst_forth"), tex("skill_trimming")},
            {tex("skill_open_path"), tex("skill_absolute_cleaver"), tex("skill_answer_me"), tex("skill_carve_path"), tex("skill_keenclaw")},
            {tex("skill_volition"), tex("skill_will"), tex("skill_brand"), tex("skill_distortion"), tex("skill_faith")}};
    static final ResourceLocation ICON_TATTOO = tex("icon_tattoo"), ICON_ROUND = tex("icon_round"), ICON_COIL = tex("icon_coil"), ICON_BOLUS = tex("icon_bolus");

    /** The selected world's (the Wild Hunt's for the ones the Mirror can't reach). */
    int w() {
        return known() ? sel : Identity.WILD_HUNT;
    }

    String[] skills() {
        return SKILLS_W[w()];
    }

    int[] sin() {
        return SIN_W[w()];
    }

    int[] coins() {
        return COINS_W[w()];
    }

    String[] rank() {
        return RANK_W[w()];
    }

    ResourceLocation[] glyph() {
        return GLYPH_W[w()];
    }

    /** A skill chained until tier III: the Wild Hunt's Requiem and Lament, the Big Brother's HAIR COUPONS and EXTERMINATION (the
     *  Docent's Déchaînement Brutal is hers from the start: only Burst Forth waits). */
    boolean tierLocked(int i) {
        if (w() == Identity.RING || w() == Identity.INDEX) return tier() < 3 && i == 3;     // (the Messenger: Distortion)
        if (w() == Identity.PINKY) return false;     // (his moves are all his from the start; the upties add to them)
        return tier() < 3 && i >= 2 && i <= 3;
    }

    /** A per-world text: the Wild Hunt's under the old keys, the others under their world's name. */
    Component tw(String k, Object... args) {
        return tr(w() == Identity.WILD_HUNT ? k : Identity.IDS[w()] + "." + k, args);
    }
    static final int WRATH_TAG = 0xFFE0322A, ENVY = 0xFF9A4AD8;

    State st;
    int sel = Identity.WILD_HUNT, tab = 0, skill = 0;
    MirrorButton extract, uptie, run;
    MirrorButton[] icons = new MirrorButton[5];
    boolean info, focus;
    float opened = -1;
    boolean runSent;
    float last = -1, tabAt = -9, selAt = -9, runAt = -1, glintAt = -9, focusK, dustAcc;
    int glintBar = -1;
    float shake, flash;
    final Particles fx = new Particles();
    MirrorCutscene scene;
    // layout (init): the right column (rx, cw) and its inset left edge L; the art (the cutscenes use mcx/mw/mtop/mh)
    int cw, rx, L, mcx, mtop, mw, mh;
    int nameY = 18, rowY = 60, rowH = 26, tabY = 94, panelY = 116;
    List<float[][]> glassCracks, runCracks;

    public MirrorScreen(State st) {
        super(Component.translatable("gui.projectminecraft.mirror"));
        this.st = st;
    }

    void update(State s) {
        State old = st;
        st = s;
        refresh();
        if (old == null) return;
        int bit = 1 << sel, now = s.at(s.tiers, sel);
        if ((s.extracted & bit) != 0 && (old.extracted & bit) == 0) scene = MirrorCutscene.extract(this);
        else if (now > old.at(old.tiers, sel) && now >= 2) scene = MirrorCutscene.uptie(this, now);
    }

    /** A world the Mirror can reach (an ID there is); the rest read ???. */
    boolean known() {
        return sel < SKILLS_W.length;
    }

    boolean done() {
        return (st.extracted & (1 << sel)) != 0;
    }

    boolean synced() {
        return (st.synced & (1 << sel)) != 0;
    }

    boolean vision() {
        return (st.visions & (1 << sel)) != 0;
    }

    boolean card() {
        return (st.cards & (1 << sel)) != 0;
    }

    int threads() {
        return st.at(st.threads, sel);
    }

    int tier() {
        return Math.max(1, st.at(st.tiers, sel));
    }

    int uptieCost() {
        return st.at(st.uptieCosts, sel);
    }

    ItemStack threadIcon() {
        return new ItemStack(Identity.kind(known() ? sel : Identity.WILD_HUNT).thread().get());
    }

    static Component tr(String k, Object... args) {
        return Component.translatable("gui.projectminecraft.mirror." + k, args);
    }

    void refresh() {
        if (extract == null) return;
        boolean wild = known(), done = done(), show = wild && focusK < 0.5f;
        // the Sync box holds Extract (or Reprint) until it's extracted and the card's used or kept, then Thread Run
        boolean reprint = done && !synced() && !card();
        extract.visible = show && (!done || reprint);
        extract.setMessage(tr(reprint ? "reprint_short" : "extract"));
        extract.active = reprint || (!done && vision() && threads() > 0);
        extract.pulse = extract.active;
        extract.cost = reprint || done ? "" : "1";
        extract.icon = extract.cost.isEmpty() ? ItemStack.EMPTY : threadIcon();
        run.visible = show && done && !reprint;
        run.setMessage(tr("run_short"));
        run.cost = String.valueOf(st.runCost);
        run.icon = new ItemStack(com.slop.projectminecraft.ruins.Intoxication.BOTTLE.get());
        run.active = st.pe >= st.runCost && runAt < 0;
        // the tier box: Uptie for the next tier's Threads
        uptie.visible = show;
        uptie.setMessage(tr(tier() >= 3 && done ? "uptie_full" : "uptie_btn"));
        uptie.glyph = tier() >= 3 && done ? null : ICON_PLUS;
        uptie.cost = tier() >= 3 || !done ? "" : String.valueOf(uptieCost());
        uptie.icon = uptie.cost.isEmpty() ? ItemStack.EMPTY : threadIcon();
        uptie.active = done && synced() && tier() < 3 && threads() >= uptieCost();
        uptie.pulse = uptie.active;
    }

    @Override
    protected void init() {
        cw = Mth.clamp((int) (width * 0.47f), Math.min(228, Math.max(150, width - 90)), 400);
        rx = width - cw - 10;
        L = rx + (int) (cw * 0.1f);
        mtop = 0;
        mh = height;
        mw = Math.max(40, rx - 36);
        mcx = (36 + rx) / 2;
        glassCracks = cracks(1071, mcx + mw * 0.2f, height * 0.22f, 10, height * 0.55f, 4, 2, 2, rx, height - 2);
        runCracks = cracks(2203, mcx, height * 0.4f, 16, Math.max(width, height), 9, 0, 0, width, height);
        panelY = Math.min(116, (int) (height * 0.43f));
        tabY = panelY - 22;
        rowY = tabY - rowH - 8;
        nameY = Math.max(10, rowY - 42);

        // the Sync box (left) and the tier box (right) on the action row
        float bx1 = L, w1 = (rx + cw - L) * 0.5f - 3, bx2 = bx1 + w1 + 6, w2 = rx + cw - bx2;
        int bw1 = (int) Math.max(46, w1 * 0.46f), bw2 = (int) Math.max(54, w2 * 0.6f);
        extract = addRenderableWidget(new MirrorButton((int) (bx1 + w1 - bw1 - 4), rowY + 4, bw1, rowH - 8, Component.empty(), () ->
                IdentityClient.send(done() ? Identity.A_PRINT : Identity.A_EXTRACT, sel, 0)).style(MirrorButton.YELLOW, ICON_CHEVRON, null));
        run = addRenderableWidget(new MirrorButton((int) (bx1 + w1 - bw1 - 4), rowY + 4, bw1, rowH - 8, Component.empty(), () -> {
            runAt = now();
            runSent = false;
            sound(ModSounds.MIRROR_CRACK.get(), 1.0f, 0.9f);
            refresh();
        }).style(MirrorButton.YELLOW, ICON_CHEVRON, null));
        uptie = addRenderableWidget(new MirrorButton((int) (bx2 + w2 - bw2 - 4), rowY + 4, bw2, rowH - 8, Component.empty(),
                () -> IdentityClient.send(Identity.A_UPTIE, sel, 0)).style(MirrorButton.YELLOW, ICON_PLUS, null));
        // the icons down the art's left edge
        ResourceLocation[] ic = {ICON_BACK, ICON_INFO, ICON_EYEPATCH, ICON_SWAP, ICON_EXPAND};
        String[] tips = {"icon_back", "icon_info", "icon_eyepatch", "icon_swap", "icon_expand"};
        Runnable[] acts = {this::onClose, () -> info = !info, () -> Minecraft.getInstance().setScreen(new EyepatchScreen(this)), this::nextWorld, () -> {
            focus = !focus;
            info = false;
        }};
        for (int i = 0; i < 5; i++) {
            int x = i == 0 ? 8 : i == 1 ? 38 : 8, y = i == 0 ? 8 : i == 1 ? 9 : 10 + i * 22 - 12, w = i == 0 ? 26 : i == 1 ? 16 : 18, h = i == 0 ? 18 : i == 1 ? 16 : 18;
            icons[i] = addRenderableWidget(new MirrorButton(x, y, w, h, tr(tips[i]), acts[i]).style(MirrorButton.ICON, ic[i], tr(tips[i])));
        }
        refresh();
    }

    void nextWorld() {
        sel = (sel + 1) % LIST;
        selAt = now();
        tabAt = now();
        sound(ModSounds.MIRROR_TAB.get(), known() ? 1.0f : 0.8f, 0.6f);
        refresh();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    float t() {
        if (opened < 0) {
            opened = now();
            sound(ModSounds.MIRROR_OPEN.get(), 1.0f, 0.8f);
        }
        return now() - opened;
    }

    /** How far in part {@code i} has slid (0-1). */
    float enter(int i) {
        return outCubic(span(t(), 0.06f + i * 0.06f, 0.42f));
    }

    /** How far the right column is (1 = in place; 0 = slid away for the reflection-only view). */
    float colIn() {
        return 1 - focusK;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        float t = t(), ft = now();   // (t() first: it starts the clock)
        float in = outCubic(span(t, 0, 0.35f));
        // the backdrop: Limbus's ID art sits on a cold dark grey-teal; the right column on warm black
        g.fillGradient(0, 0, width, height, alpha(0xFF141618, in), alpha(0xFF0A0A0A, in));
        art(g, mouseX, mouseY, t, ft);
        fx.render(g, ft, false);
        float c = colIn();
        if (c > 0.01f) {
            g.pose().pushPose();
            g.pose().translate((1 - c) * (cw + 30), 0, 300);
            if (known()) column(g, mouseX - (int) ((1 - c) * (cw + 30)), mouseY, t, ft);
            else unknownWorld(g, t, ft);
            counters(g, t);
            g.pose().popPose();
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        float ft = now();
        float dt = last < 0 ? 0 : Math.min(0.1f, ft - last);
        last = ft;
        tick(dt, ft);
        float c = colIn();
        for (MirrorButton b : new MirrorButton[]{uptie, run, extract}) {
            b.dx = (1 - enter(1)) * 24 + (1 - c) * (cw + 30);
            b.fade = enter(1) * c;
        }
        for (int i = 0; i < 5; i++) {
            icons[i].dx = -(1 - enter(i == 0 ? 0 : 2)) * 30;
            icons[i].fade = enter(i == 0 ? 0 : 2);
        }
        g.pose().pushPose();
        if (shake > 0.05f) g.pose().translate((fx.r.nextFloat() - 0.5f) * shake * 2, (fx.r.nextFloat() - 0.5f) * shake * 2, 0);
        boolean busy = scene != null || runAt >= 0;   // (nothing under a cutscene hovers)
        super.render(g, busy ? -1000 : mouseX, busy ? -1000 : mouseY, partial);
        // over everything: the info panel and the icon tips
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        if (info) infoPanel(g, ft);
        for (MirrorButton b : icons)
            if (b.isHovered() && b.tip != null && scene == null && !(info && b == icons[1])) tag(g, b.tip, b.getX() + b.getWidth() + 4, b.getY() + b.getHeight() / 2f, 1);
        g.pose().popPose();
        // a Thread run begun: the glass cracks across everything, then the Mirror takes you
        if (runAt >= 0) {
            float k = ft - runAt;
            g.pose().pushPose();
            g.pose().translate(0, 0, 500);   // (over item icons, which draw 150 above their widget)
            lines(g, runCracks, outExpo(span(k, 0, 0.4f)), 1.4f, alpha(0xFFE8F6FF, 0.95f));
            g.fill(0, 0, width, height, alpha(0xFFFFFFFF, 0.5f * inQuad(span(k, 0.25f, 0.2f))));
            g.pose().popPose();
            if (k > 0.45f && !runSent) {
                runSent = true;
                IdentityClient.send(Identity.A_RUN, sel, 0);
            }
            if (k > 1.6f) {
                runAt = -1;
                refresh();
            }
        }
        if (scene != null) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 550);
            scene.render(this, g, mouseX, mouseY);
            g.pose().popPose();
            if (scene.done()) {
                if (scene.kind == MirrorCutscene.UPTIE) {
                    glintAt = now();
                    glintBar = scene.tier - 1;
                }
                scene = null;
            }
        }
        g.pose().pushPose();
        g.pose().translate(0, 0, 950);
        fx.render(g, ft, true);   // (sparks and glass over everything)
        if (flash > 0.01f) g.fill(0, 0, width, height, alpha(0xFFFFF8E8, flash));
        g.pose().popPose();
        g.pose().popPose();
    }

    void tick(float dt, float ft) {
        fx.tick(dt);
        shake *= (float) Math.pow(0.004, dt);
        flash *= (float) Math.pow(0.0015, dt);
        float was = focusK;
        focusK += ((focus ? 1 : 0) - focusK) * Math.min(1, dt * 9);
        if ((was < 0.5f) != (focusK < 0.5f)) refresh();
        // dust rising through the dark
        dustAcc += dt * 14;
        while (dustAcc > 1 && fx.list.size() < 90) {
            dustAcc -= 1;
            boolean warm = fx.r.nextFloat() < 0.8f;
            fx.add(DUST, fx.r.nextFloat() * width, height * (0.3f + fx.r.nextFloat() * 0.75f), (fx.r.nextFloat() - 0.5f) * 6,
                    -4 - fx.r.nextFloat() * 10, 3 + fx.r.nextFloat() * 4, 1.2f + fx.r.nextFloat() * 2.4f, warm ? 0xFFF2C878 : 0xFFE66A50);
        }
        if (dustAcc > 1) dustAcc = 0;
    }

    // ------------------------------------------------------------------ the left half: the art

    float youScale() {
        return Math.min(height * 0.4f, mw * 0.5f) * (1 + 0.12f * focusK);
    }

    float youFoot() {
        return height + youScale() * 0.12f;
    }

    float youX() {
        return Mth.lerp(focusK, mcx, width * 0.5f);
    }

    /** You, as the Identity's art: big, cut off at the knees, on cold dark grey, fading into the right column and the floor. */
    void art(GuiGraphics g, int mouseX, int mouseY, float t, float ft) {
        float in = outCubic(span(t, 0.02f, 0.5f));
        float slide = -(1 - in) * 40;
        float cx = youX() + slide, s = youScale();
        float edge = Mth.lerp(focusK, rx + 20, width);
        // a cold light behind you, the seven-sided fields turning slowly, a warm glow low
        glow(g, cx, height * 0.42f, s * 1.5f, alpha(0xFF3A5A6A, 0.35f * in));
        sprite(g, FIELD_ROPE, cx, height * 0.45f, s * 2.2f, ft * 0.05f, alpha(EMBER, 0.09f * in), true);
        sprite(g, FIELD_RUNE, cx, height * 0.45f, s * 1.7f, -ft * 0.08f, alpha(GOLD, 0.07f * in), true);
        glow(g, cx, height * 0.8f, s, alpha(0xFF8A2A1A, 0.25f * in));
        // diagonal red strokes, like the ID art's backdrop
        for (int i = 0; i < 3; i++) {
            float x = cx - s * 0.9f + i * s * 0.55f + Mth.sin(ft * 0.2f + i) * 3;
            poly(g, new float[][]{{x + s * 0.5f, 0}, {x + s * 0.53f, 0}, {x + 3, height}, {x, height}}, alpha(0xFF9A1A1A, 0.10f * in), alpha(0xFF9A1A1A, 0.02f * in));
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && known()) {
            g.enableScissor(0, 0, (int) edge, height);
            drawYou(g, mc.player, cx, youFoot(), s * (1 + 0.006f * Mth.sin(ft * 1.7f)), mouseX, mouseY, ft);
            g.disableScissor();
        }
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        if (!known() || !vision()) {
            // frosted: the reflection's not reached yet (or a world the Mirror can't reach)
            g.fillGradient(0, 0, (int) edge, height, alpha(0xFF1A2832, 0.9f * in), alpha(0xFF0E161C, 0.95f * in));
            blit(g, GRAIN, 0, 0, edge, height, alpha(0xFFB0C8D8, 0.16f * in), false);
            if (!known()) bigText(g, font, osBig("???"), cx, height * 0.45f, 0.8f, alpha(FAINT, in), true, false);
        }
        // the glint across the glass now and then, and its cracks
        float gp = (ft * 0.2f) % 1f;
        if (gp < 0.3f) {
            float k = gp / 0.3f, sx = -mw * 0.6f + (edge + mw) * k;
            poly(g, new float[][]{{sx, 0}, {sx + mw * 0.14f, 0}, {sx - height * 0.5f + mw * 0.14f, height}, {sx - height * 0.5f, height}},
                    alpha(0xFFFFFFFF, 0.07f * in), alpha(0xFFFFFFFF, 0.01f * in));
        }
        g.pose().pushPose();
        g.pose().translate(slide, 0, 0);
        lines(g, glassCracks, 1, 0.6f, alpha(0xFFE8F4FF, 0.32f * in));
        g.pose().popPose();
        // fades: into the column on the right, into the floor below, and a dark corner up top for the icons
        int fx0 = (int) (edge - 70);
        for (int i = 0; i < 14; i++) {
            float k = i / 14f;
            g.fill(fx0 + i * 5, 0, fx0 + i * 5 + 5, height, alpha(0xFF0A0A0A, inQuad(k) * in));
        }
        g.fill((int) edge, 0, width, height, alpha(0xFF0A0A0A, in * (1 - focusK)));
        g.fillGradient(0, (int) (height * 0.72f), (int) edge, height, 0x00000000, alpha(0xFF050505, 0.85f * in));
        g.fillGradient(0, 0, 90, 120, alpha(0xFF000000, 0.35f * in), 0x00000000);
        status(g, t, ft);
        g.pose().popPose();
        // the right column's warm backdrop and its faint frame
        float c = colIn();
        if (c > 0.01f) {
            float ox = (1 - c) * (cw + 30);
            glow(g, rx + cw * 0.6f + ox, nameY + 10, cw * 0.7f, alpha(0xFF6A4A20, 0.12f * in * c));
            blit(g, VIGNETTE, 0, 0, width, height, alpha(0xFF000000, 0.6f * in), false);
        }
    }

    /** You, drawn facing out of the glass, swaying a little and glancing at the mouse: your skin and the Identity's gear only
     *  (your armour and whatever's in your hands are put aside for the frame, without packets or sounds, and put back). */
    void drawYou(GuiGraphics g, LocalPlayer p, float cx, float footY, float scale, int mouseX, int mouseY, float ft) {
        int was = IdentityClient.preview;
        IdentityClient.preview = known() ? sel : Identity.WILD_HUNT;
        var inv = p.getInventory();
        ItemStack[] armor = new ItemStack[inv.armor.size()];
        for (int i = 0; i < armor.length; i++) {
            armor[i] = inv.armor.get(i);
            inv.armor.set(i, ItemStack.EMPTY);
        }
        int held = inv.selected;
        ItemStack main = Inventory.isHotbarSlot(held) ? inv.items.get(held) : ItemStack.EMPTY, off = inv.offhand.get(0);
        if (Inventory.isHotbarSlot(held)) inv.items.set(held, ItemStack.EMPTY);
        inv.offhand.set(0, ItemStack.EMPTY);
        ItemStack[] extra = com.slop.projectminecraft.identity.ExtraArmorCompat.hide(p);
        float bodyO = p.yBodyRot, yRot = p.getYRot(), yRotO = p.yRotO, xRot = p.getXRot(), xRotO = p.xRotO, head = p.yHeadRot, headO = p.yHeadRotO;
        float sway = Mth.sin(ft * 0.5f) * 14 - 16;
        float lookX = -(float) Math.atan((mouseX - cx) / 140f) * 20, lookY = (float) Math.atan((footY - scale * 1.6f - mouseY) / 140f) * 20;
        p.yBodyRot = 180 + sway;
        p.setYRot(180 + sway + lookX);
        p.yRotO = p.getYRot();
        p.setXRot(-lookY);
        p.xRotO = p.getXRot();
        p.yHeadRot = p.getYRot();
        p.yHeadRotO = p.getYRot();
        try {
            InventoryScreen.renderEntityInInventory(g, cx, footY, scale, new Vector3f(0, 0, 0), new Quaternionf().rotateZ(Mth.PI), null, p);
            // the gear reaches far forward in depth (the greatsword): clear it so everything drawn after sits over you
            g.flush();
            com.mojang.blaze3d.systems.RenderSystem.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        } finally {
            p.yBodyRot = bodyO;
            p.setYRot(yRot);
            p.yRotO = yRotO;
            p.setXRot(xRot);
            p.xRotO = xRotO;
            p.yHeadRot = head;
            p.yHeadRotO = headO;
            for (int i = 0; i < armor.length; i++) inv.armor.set(i, armor[i]);
            if (Inventory.isHotbarSlot(held)) inv.items.set(held, main);
            inv.offhand.set(0, off);
            com.slop.projectminecraft.identity.ExtraArmorCompat.restore(p, extra);
            IdentityClient.preview = was;
        }
    }

    /** Status (your HP, armour, attack) and Coffin (its ten marks), at the art's foot as Limbus has Status and Resistances. */
    void status(GuiGraphics g, float t, float ft) {
        float e = enter(4) * (1 - focusK);
        if (e < 0.02f) return;
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        float x = 10 - (1 - e) * 20, y = height - 32;
        labelTab(g, tr("status").getString(), x, y, e);
        float vx = x;
        int[] vals = {(int) p.getMaxHealth(), p.getArmorValue(), (int) Math.round(attack(p))};
        ResourceLocation[] ic = {ICON_HEART, ICON_SHIELD, ICON_SWORD};
        int[] col = {0xFFC8483A, 0xFFB8A890, 0xFFC8B48A};
        for (int i = 0; i < 3; i++) {
            blit(g, ic[i], vx, y + 14, 11, 11, alpha(col[i], e), false);
            Component v = osBig(String.valueOf(vals[i]));
            bigText(g, font, v, vx + 13, y + 20, 0.36f, alpha(INK, e), false, true);
            vx += 15 + font.width(v) * 0.36f + 6;
        }
        // Coffin, ten marks (the Big Brother: Vengeance Tattoo, a mark for every three)
        float cx = Math.max(vx + 10, x + 112);
        if (w() == Identity.THUMB) {
            // the Capo: the cylinder's twelve Tigermark Rounds (the Savage ones after, in red)
            labelTab(g, Component.translatable("gui.projectminecraft.kit.rounds").getString(), cx, y, e);
            int rounds = ThumbKitClient.rounds(p), savage = ThumbKitClient.savage(p);
            for (int i = 0; i < 12; i++) blit(g, ICON_ROUND, cx + i * 6, y + 15, 6, 10, alpha(i < rounds ? 0xFFE0AE3E : 0xFF3A2A1A, e), false);
            for (int i = 0; i < savage; i++) blit(g, ICON_ROUND, cx + 75 + i * 6, y + 15, 6, 10, alpha(0xFFE04020, e), false);
            return;
        }
        if (w() == Identity.RING) {
            // the Docent: The Ring's coils on you (Couleurs Sauvages reads paint, not a gauge)
            labelTab(g, Component.translatable("gui.projectminecraft.kit.coils").getString(), cx, y, e);
            int coils = com.slop.projectminecraft.client.ring.RingRenderers.coils(p);
            for (int i = 0; i < 3; i++) blit(g, ICON_COIL, cx + i * 12, y + 15, 10, 10, alpha(i < coils ? 0xFFDCE0E8 : 0xFF2A2C34, e), false);
            return;
        }
        if (w() == Identity.PINKY) {
            // the Lord: Bolus Contamination on you (the Carve grows by it)
            labelTab(g, Component.translatable("gui.projectminecraft.kit.bolus").getString(), cx, y, e);
            int bolus = PinkyKitClient.contamination(p);
            for (int i = 0; i < com.slop.projectminecraft.identity.PinkyKit.MAX_CONTAMINATION; i++)
                blit(g, ICON_BOLUS, cx + i * 11, y + 15, 10, 10, alpha(i < bolus ? 0xFFE8B048 : 0xFF34261A, e), false);
            return;
        }
        if (w() == Identity.INDEX) {
            // the Messenger: the nine seals of Grace, and what Karma there is
            IndexKitClient.Kit k = IndexKitClient.KIT.get(p.getId());
            Component gr = Component.translatable("gui.projectminecraft.kit.grace");
            labelTab(g, gr.getString(), cx, y, e);
            labelTab(g, Component.translatable("gui.projectminecraft.kit.karma").getString() + " " + (k == null ? 0 : k.karma), cx + font.width(os(gr)) + 15, y, e);
            SlipHud.grace(g, (int) cx, (int) y + 15, k == null ? 0 : k.grace, ft * 20);
            return;
        }
        if (w() == Identity.MIDDLE) {
            labelTab(g, Component.translatable("gui.projectminecraft.kit.tattoo").getString(), cx, y, e);
            int marks = MiddleKitClient.tattoo(p.getId()) / 3;
            for (int i = 0; i < 10; i++) blit(g, ICON_TATTOO, cx + i * 7, y + 15, 7, 10, alpha(i < marks ? 0xFFD078F8 : 0xFF3A3040, e), false);
            return;
        }
        labelTab(g, Component.translatable("gui.projectminecraft.kit.coffin").getString(), cx, y, e);
        KitClient.Kit k = KitClient.of(p);
        int coffin = k == null ? 0 : k.coffin;
        for (int i = 0; i < WildHuntKit.MAX_COFFIN; i++) {
            boolean on = i < coffin;
            blit(g, ICON_COFFIN, cx + i * 7, y + 15, 7, 10, alpha(on ? 0xFFE8D2A8 : 0xFF3A3430, e), false);
        }
    }

    /** Your attack with what's in your hand (the client is never told that attribute: it would always read 1). */
    static double attack(LocalPlayer p) {
        double[] v = {p.getAttributeBaseValue(Attributes.ATTACK_DAMAGE)};
        p.getMainHandItem().forEachModifier(net.minecraft.world.entity.EquipmentSlot.MAINHAND, (a, m) -> {
            if (a.is(Attributes.ATTACK_DAMAGE) && m.operation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE) v[0] += m.amount();
        });
        return v[0];
    }

    /** Limbus's little label tab: a dark box with a thin edge and gold Oswald in it. */
    void labelTab(GuiGraphics g, String s, float x, float y, float a) {
        Component c = os(s);
        float w = font.width(c) + 12;
        poly(g, rect(x, y, w, 11), alpha(0xE0181410, a), alpha(0xE0100C0A, a));
        outline(g, rect(x, y, w, 11), 0.6f, alpha(0xFF4A3E30, a), 1);
        midText(g, font, c, x + 6, y + 5.5f, 1, alpha(0xFFD8A848, a), false, false);
    }

    /** A small tooltip tag: dark, gold-edged, its text's middle at y. */
    void tag(GuiGraphics g, Component text, float x, float y, float a) {
        Component c = os(text);
        float w = font.width(c) + 8;
        poly(g, rect(x, y - 6, w, 12), alpha(0xF0100C0A, a), alpha(0xF0100C0A, a));
        outline(g, rect(x, y - 6, w, 12), 0.6f, alpha(GOLD_DK, a), 1);
        midText(g, font, c, x + 4, y, 1, alpha(INK, a), false, false);
    }

    /** The kit's controls, in a Limbus panel by the icons. */
    void infoPanel(GuiGraphics g, float ft) {
        float x = 60, y = 30, w = Math.max(120, Math.min(220, Math.min(rx - 70, width - x - 10)));
        // (a long one is set smaller, to stay clear of the status row)
        var lines = new java.util.ArrayList<FormattedCharSequence>();
        float sc = 1;
        for (float k : new float[]{1, 0.9f, 0.8f, 0.72f, 0.64f}) {
            sc = k;
            lines.clear();
            for (int i = 1; i <= 5; i++) lines.addAll(font.split(os(tw("info" + i)), (int) ((w - 16) / k)));
            if (y + 20 + lines.size() * 10 * k <= height - 42) break;
        }
        float h = 20 + lines.size() * 10 * sc;
        frame(g, x, y, w, h, 1, ft, 0xF0140F0C, 1);
        labelTab(g, tr("icon_info").getString(), x + 6, y - 5, 1);
        g.pose().pushPose();
        g.pose().translate(x + 8, y + 12, 0);
        g.pose().scale(sc, sc, 1);
        for (int i = 0; i < lines.size(); i++) line(g, lines.get(i), 0, i * 10, INK);
        g.pose().popPose();
    }

    // ------------------------------------------------------------------ the right half

    void column(GuiGraphics g, int mouseX, int mouseY, float t, float ft) {
        nameBlock(g, t, ft);
        actionRow(g, t, ft);
        tabs(g, mouseX, mouseY, t);
        float e3 = enter(3);
        float pt = tabAt < 0 ? 1 : outCubic(span(ft - tabAt, 0, 0.22f));
        float pw = rx + cw - L, ph = height - 22 - panelY;
        g.pose().pushPose();
        g.pose().translate((1 - e3) * 24, 0, 0);
        panel(g, L, panelY, pw, ph, e3, ft);
        g.pose().translate((1 - pt) * 8, 0, 0);
        float a = e3 * pt;
        if (tab == 0) summary(g, L + 8, panelY + 7, pw - 16, ph - 12, a, mouseX, mouseY, ft);
        else if (tab == 1) skillPage(g, L + 8, panelY + 7, pw - 16, ph - 12, a, mouseX, mouseY, ft);
        else tiers(g, L + 6, panelY + 6, pw - 12, ph - 10, a, ft);
        g.pose().popPose();
    }

    /** Limbus's panel: warm brown, a thin gold line, hatching in its top-left corner. */
    void panel(GuiGraphics g, float x, float y, float w, float h, float a, float ft) {
        poly(g, rect(x, y, w, h), alpha(0xE82A1E14, a), alpha(0xE81A120C, a));
        outline(g, rect(x, y, w, h), 1.0f, alpha(0xFF000000, 0.7f * a), 1);
        outline(g, rect(x + 1, y + 1, w - 2, h - 2), 0.6f, alpha(GOLD_DK, 0.8f * a), span(t(), 0.2f, 0.5f));
        hatch(g, x + 3, y + 3, Math.min(60, w * 0.3f), 5, alpha(HATCH, 0.35f * a));
    }

    /** Your name ghosted big, the emblem, the Identity's name in its banner, and under it what this is. */
    void nameBlock(GuiGraphics g, float t, float ft) {
        float e = enter(0);
        g.pose().pushPose();
        g.pose().translate((1 - e) * 30, 0, 0);
        LocalPlayer p = Minecraft.getInstance().player;
        String you = p == null ? "" : p.getGameProfile().getName();
        Component ghost = osBig(you);
        float gs = Math.min(0.62f, (cw - 60) / Math.max(1f, font.width(ghost)));
        bigText(g, font, ghost, rx + 34 + Mth.sin(ft * 0.15f) * 3, nameY - 5, gs, alpha(0xFFE8C88A, 0.22f * e), false, false);
        float by = nameY + 4, bh = 26, bx = rx + 22;
        float[][] band = slant(bx, by, cw - 22, bh, 8);
        poly(g, band, alpha(0xF02A1E16, e), alpha(0xF0120D0A, e));
        outline(g, band, 0.6f, alpha(GOLD_DK, e), span(t, 0.1f, 0.5f));
        g.fill((int) bx, (int) (by + bh), (int) (bx + cw - 22), (int) (by + bh) + 1, alpha(GOLD, 0.6f * e));
        hatch(g, rx + cw - 64, by + 3, 54, 5, alpha(HATCH, 0.35f * e));
        glow(g, rx + 16, by + bh / 2, 28, alpha(RED_HI, 0.3f * e));
        int who = known() ? sel : 0;
        blit(g, who == Identity.INDEX ? EMBLEM_INDEX : who == Identity.PINKY ? EMBLEM_PINKY : who == Identity.RING ? EMBLEM_RING : who == Identity.THUMB ? EMBLEM_THUMB : who == Identity.MIDDLE ? EMBLEM_MIDDLE : EMBLEM, rx, by + bh / 2 - 16, 32, 32, alpha(0xFFFFFFFF, e), false);
        String name = tr(Identity.IDS[known() ? sel : 0]).getString();
        int shown = Math.round(name.length() * span(t, 0.16f, 0.35f));
        Component full = osBig(name);
        float ns = fit(font, full, cw - 56, 0.6f);
        bigText(g, font, osBig(name.substring(0, shown)), bx + 18, by + bh / 2, ns, alpha(0xFFFFF4E0, e), false, true);
        if (shown < name.length() && shown > 0) {
            float cx = bx + 18 + font.width(osBig(name.substring(0, shown))) * ns + 2;
            g.fill((int) cx, (int) by + 5, (int) cx + 2, (int) (by + bh) - 5, alpha(GOLD, e));
        }
        // the Mirror's mark, top right, as Limbus has its eyes there
        sprite(g, FIELD_CORE, rx + cw - 8, nameY - 6, 14, ft * 0.3f, alpha(GOLD, 0.8f * e), true);
        Component sub = os(tr("faust").getString().toUpperCase());
        float ss = fit(font, sub, cw - 40, 1);
        midText(g, font, sub, rx + cw - font.width(sub) * ss, by + bh + 7, ss, alpha(DIM, e), false, false);
        g.pose().popPose();
    }

    /** The Sync box (state, a bar, Extract or Thread Run) and the tier box (three red-gold bars, Uptie). */
    void actionRow(GuiGraphics g, float t, float ft) {
        float e = enter(1);
        g.pose().pushPose();
        g.pose().translate((1 - e) * 24, 0, 0);
        float bx1 = L, w1 = (rx + cw - L) * 0.5f - 3, bx2 = bx1 + w1 + 6, w2 = rx + cw - bx2;
        boolean done = done();
        MirrorButton b1 = extract.visible ? extract : run;
        box(g, bx1, rowY, w1, rowH, b1.active && b1.visible, e, ft);
        box(g, bx2, rowY, w2, rowH, uptie.active, e, ft);
        // Sync: its label, where it stands, a bar
        float lw = b1.getX() - bx1 - 8;
        midText(g, font, os(tr("sync").getString().toUpperCase()), bx1 + 5, rowY + 7, 0.8f, alpha(0xFFD8A848, e), false, false);
        String state = tr(!done ? "sync_none" : synced() ? "sync_synced" : "sync_extracted").getString();
        Component sc = os(state);
        float ss = fit(font, sc, lw - 4, 1);
        midText(g, font, sc, bx1 + 5, rowY + 15, ss, alpha(INK, e), false, true);
        float prog = !done ? 0 : synced() ? 1 : 0.5f;
        g.fill((int) bx1 + 5, rowY + rowH - 5, (int) (bx1 + 5 + lw), rowY + rowH - 3, alpha(0xFF2A2420, e));
        if (prog > 0) g.fill((int) bx1 + 5, rowY + rowH - 5, (int) (bx1 + 5 + lw * prog), rowY + rowH - 3, alpha(0xFFE8B83A, e));
        // the tier: Limbus's red-gold bars, lit up to the tier
        float barsW = uptie.getX() - bx2 - 6;
        float bh = rowH - 8, bw = Math.min(6, (barsW - 8) / 3.6f);
        for (int i = 0; i < 3; i++) {
            float x = bx2 + 5 + i * (bw + 2.5f);
            boolean got = done && tier() > i;
            float gl = glintBar == i ? 1 - span(ft - glintAt, 0, 1.2f) : 0;
            float[][] s = slant(x, rowY + 4, bw, bh, 2);
            if (got) {
                glow(g, x + bw / 2, rowY + rowH / 2f, 10 + gl * 20, alpha(0xFFFF7A20, (0.25f + 0.1f * Mth.sin(ft * 2 + i)) * e + gl * 0.6f));
                poly(g, s, alpha(lerp(0xFFFFD040, 0xFFFFFFFF, gl), e), alpha(lerp(0xFFD83A14, GOLD_HI, gl), e));
            } else poly(g, s, alpha(0xFF2A1A14, e), alpha(0xFF180E0C, e));
            outline(g, s, 0.6f, alpha(got ? 0xFF4A1A06 : 0xFF3A2A20, e), 1);
        }
        g.pose().popPose();
    }

    /** One of the action row's boxes: dark, a thin edge, glowing yellow when its button can be pressed. */
    void box(GuiGraphics g, float x, float y, float w, float h, boolean hot, float a, float ft) {
        float pulse = hot ? 0.6f + 0.4f * Mth.sin(ft * 3) : 0;
        if (hot) glow(g, x + w / 2, y + h / 2, w * 0.6f, alpha(0xFFFFC830, 0.12f * pulse * a));
        poly(g, rect(x, y, w, h), alpha(0xE0141010, a), alpha(0xE00C0A08, a));
        outline(g, rect(x, y, w, h), hot ? 1.2f : 0.7f, alpha(hot ? lerp(0xFFC89A2A, 0xFFFFE070, pulse) : 0xFF4A4038, a), 1);
    }

    static final String[] TABS = {"tab_summary", "tab_skill", "tab_uptie"};

    float tabW() {
        return Math.min(70, (rx + cw - L - 8) / 3f);
    }

    void tabs(GuiGraphics g, int mouseX, int mouseY, float t) {
        float e = enter(2);
        g.pose().pushPose();
        g.pose().translate((1 - e) * 24, 0, 0);
        float tw = tabW();
        for (int i = 0; i < 3; i++) {
            float x = L + i * (tw + 4);
            boolean on = tab == i, hov = hitTab(mouseX, mouseY) == i;
            if (on) glow(g, x + tw / 2, tabY + 7, tw * 0.6f, alpha(GOLD, 0.15f * e));
            poly(g, rect(x, tabY, tw, 15), alpha(on ? 0xF02A2014 : hov ? 0xF0201A14 : 0xF0141110, e), alpha(on ? 0xF0181208 : 0xF00E0C0A, e));
            outline(g, rect(x, tabY, tw, 15), on ? 1.4f : 0.7f, alpha(on ? GOLD : hov ? GOLD_DK : 0xFF3E362E, e), 1);
            Component c = os(tr(TABS[i]).getString());
            midText(g, font, c, x + tw / 2, tabY + 7.5f, fit(font, c, tw - 6, 1), alpha(on ? GOLD_HI : hov ? INK : DIM, e), true, on);
            if (on) poly(g, new float[][]{{x + tw / 2 - 4, tabY + 16}, {x + tw / 2 + 4, tabY + 16}, {x + tw / 2, tabY + 20}}, alpha(GOLD, e), alpha(GOLD, e));
        }
        g.pose().popPose();
    }

    int hitTab(double mx, double my) {
        if (!known() || focusK > 0.1f || my < tabY || my >= tabY + 15) return -1;
        float tw = tabW();
        for (int i = 0; i < 3; i++) if (mx >= L + i * (tw + 4) && mx < L + i * (tw + 4) + tw) return i;
        return -1;
    }

    /** Summary: what the world is, what it still needs, and the skill row at the panel's foot. */
    void summary(GuiGraphics g, float x, float y, float w, float h, float a, int mouseX, int mouseY, float ft) {
        float rowH = Math.min(64, h * 0.52f), rowTop = y + h - rowH;
        int checks = !done() ? 2 : !synced() ? 1 : 0;
        float yy = para(g, os(tr(Identity.IDS[known() ? sel : 0] + "_desc")), x, y, w, rowTop - 8 - checks * 11, alpha(INK, 0.85f * a)) + 2;
        if (!done()) {
            yy = check(g, x, yy, w, vision(), tr("need_vision").getString(), a);
            check(g, x, yy, w, threads() > 0, tw("need_thread", threads()).getString(), a);
        } else if (!synced()) check(g, x, yy, w, false, tr("sync_hint").getString(), a);
        g.fill((int) x, (int) rowTop - 5, (int) (x + w), (int) rowTop - 4, alpha(GOLD_DK, 0.5f * a));
        skillRow(g, x, rowTop, w, rowH, a, mouseX, mouseY, ft);
    }

    /** The five skills as Limbus's badges: a key tag on top, the badge (sin-coloured), cooldown beside it, coin pips, the rank.
     *  Requiem and Lament (S3, S3-2) stay chained until tier III. */
    void skillRow(GuiGraphics g, float x, float y, float w, float h, float a, int mouseX, int mouseY, float ft) {
        float sw = w / 5;
        float bs = Math.min(Math.min(sw * 0.6f, 30), h * 0.5f);
        for (int i = 0; i < 5; i++) {
            float cx = x + sw * i + sw / 2, cy = y + 7 + bs / 2;
            float e = outCubic(span(ft - Math.max(tabAt, opened + 0.3f), i * 0.04f, 0.25f)) * a;
            boolean locked = !done() || tierLocked(i);
            boolean hov = hitSkill(mouseX, mouseY) == i;
            float k = locked ? 0.45f : 1;
            badge(g, i, cx, cy, bs * (hov ? 1.06f : 1), e, k, hov, ft);
            // its control on a tag above
            Component key = os(tw("skill." + skills()[i] + ".key").getString());
            float ks = fit(font, key, sw - 4, 0.75f);
            float kw = font.width(key) * ks + 6;
            poly(g, slant(cx - kw / 2, cy - bs / 2 - 7, kw, 8, 2), alpha(sin()[i], 0.85f * e * k), alpha(lerp(sin()[i], 0xFF000000, 0.4f), 0.85f * e * k));
            midText(g, font, key, cx - font.width(key) * ks / 2 + 1, cy - bs / 2 - 3, ks, alpha(0xFFFFFFFF, e * (locked ? 0.6f : 1)), false, false);
            // the cooldown, big at its left, when there's room
            int cd = cooldown(i);
            if (sw >= 52 && cd > 0) {
                Component n = osBig(String.valueOf(cd));
                bigText(g, font, n, cx - bs / 2 - 3 - font.width(n) * 0.34f, cy, 0.34f, alpha(lerp(INK, FAINT, 1 - k), e), false, true);
            }
            // coin pips
            float py = cy + bs / 2 + 2, pw = 6;
            for (int c = 0; c < coins()[i]; c++)
                blit(g, COIN, cx - coins()[i] * (pw + 1) / 2 + c * (pw + 1), py, pw, pw, alpha(locked ? 0xFF6A6460 : 0xFFFFFFFF, e), false);
            Component r = os(rank()[i]);
            midText(g, font, r, cx, py + 12, 0.85f, alpha(locked ? FAINT : 0xFFD8C8A8, e), true, false);
            if (tierLocked(i) && done()) {
                chain(g, cx - bs / 2 - 2, cy + bs / 2, cx + bs / 2 + 2, cy - bs / 2, 0, 1, 4, 2.6f, 0.8f * e, 0, 0, ft);
                sprite(g, LOCK_BODY, cx, cy + 2, 10, 10, 0, 0, 1, alpha(0xFFFFFFFF, e), false);
            }
        }
    }

    /** A skill's badge: the dark inside, its glyph, the sin-coloured seven-sided frame. */
    void badge(GuiGraphics g, int i, float cx, float cy, float s, float a, float k, boolean hov, float ft) {
        if (hov) glow(g, cx, cy, s * 1.1f, alpha(sin()[i], 0.35f * a));
        blit(g, BADGE_FILL, cx - s / 2, cy - s / 2, s, s, alpha(0xFFFFFFFF, a), false);
        blit(g, glyph()[i], cx - s * 0.3f, cy - s * 0.3f, s * 0.6f, s * 0.6f, alpha(lerp(0xFF6A6460, 0xFFF4EAD8, k), a), false);
        blit(g, BADGE_FRAME, cx - s / 2, cy - s / 2, s, s, alpha(lerp(0xFF4A4440, sin()[i], k), a), false);
    }

    int cooldown(int i) {
        try {
            if (w() == Identity.MIDDLE) return new int[]{0, 8, 20, 30, 7}[i];
            if (w() == Identity.THUMB) return new int[]{0, 5, 12, 20, 7}[i];
            if (w() == Identity.RING) return new int[]{0, 5, 12, 30, 7}[i];
            if (w() == Identity.PINKY) return new int[]{0, 6, 16, 0, 7}[i];
            if (w() == Identity.INDEX) return new int[]{0, 6, 14, 300, 10}[i];
            return switch (i) {
                case 1 -> Config.ID_PROCESSION_CD.get();
                case 2 -> Config.ID_REQUIEM_CD.get();
                case 3 -> Config.ID_LAMENT_CD.get();
                default -> 0;
            };
        } catch (IllegalStateException notLoaded) {
            return 0;
        }
    }

    int hitSkill(double mx, double my) {
        if (!known() || focusK > 0.1f || tab == 2) return -1;
        float x = L + 8, w = rx + cw - L - 16, ph = height - 22 - panelY - 12;
        float top, h;
        if (tab == 0) {
            h = Math.min(64, ph * 0.52f);
            top = panelY + 7 + ph - h;
        } else {
            h = 30;
            top = panelY + 7;
        }
        if (my < top || my >= top + h) return -1;
        int i = (int) ((mx - x) / (w / 5));
        return mx >= x && i >= 0 && i < 5 ? i : -1;
    }

    /** Skill: the five badges small along the top, the chosen one's card under them, and the Erlking's passive. */
    void skillPage(GuiGraphics g, float x, float y, float w, float h, float a, int mouseX, int mouseY, float ft) {
        float sw = w / 5;
        for (int i = 0; i < 5; i++) {
            float cx = x + sw * i + sw / 2, cy = y + 13;
            boolean locked = !done() || tierLocked(i), on = skill == i, hov = hitSkill(mouseX, mouseY) == i;
            if (on) {
                poly(g, rect(cx - sw / 2 + 2, y, sw - 4, 27), alpha(0x40FFFFFF, a * 0.4f), alpha(0x10FFFFFF, a * 0.4f));
                g.fill((int) (cx - sw / 2 + 2), (int) y + 27, (int) (cx + sw / 2 - 2), (int) y + 28, alpha(sin()[i], a));
            }
            badge(g, i, cx, cy, 22 * (hov || on ? 1.08f : 1), a, locked ? 0.45f : 1, hov || on, ft);
        }
        // the card
        float cy = y + 34, ch = h - 34;
        int i = skill;
        boolean locked = !done() || tierLocked(i);
        poly(g, rect(x, cy, w, ch), alpha(0xC0100C0A, a), alpha(0xC00A0806, a));
        outline(g, rect(x, cy, w, ch), 0.6f, alpha(lerp(sin()[i], 0xFF000000, 0.3f), a), 1);
        float bs = Math.min(34, ch * 0.4f);
        badge(g, i, x + 6 + bs / 2, cy + 6 + bs / 2, bs, a, locked ? 0.45f : 1, false, ft);
        float tx = x + bs + 12;
        Component nm = os(tw("skill." + skills()[i] + ".name").getString());
        float ns = fit(font, nm, w - bs - 30, 1);
        float tagW = font.width(nm) * ns + 10;
        poly(g, slant(tx, cy + 6, tagW, 12, 3), alpha(sin()[i], a), alpha(lerp(sin()[i], 0xFF000000, 0.45f), a));
        midText(g, font, nm, tx + 5, cy + 12, ns, alpha(0xFFFFFFFF, a), false, true);
        int cd = cooldown(i);
        String meta = tw("skill." + skills()[i] + ".key").getString() + "   ·   " + (cd > 0 ? tr("cooldown", cd).getString() : tr("no_cooldown").getString());
        Component mc = os(meta);
        midText(g, font, mc, tx, cy + 26, fit(font, mc, w - bs - 20, 1), alpha(0xFFD8A848, a), false, false);
        float yy = cy + Math.max(bs + 10, 36);
        if (locked) {
            Component lk = os(tr(done() ? "tier_lock" : "need_extract", ROMAN[2]).getString());
            midText(g, font, lk, x + 8, yy + 4, fit(font, lk, w - 16, 1), alpha(NO, a), false, false);
            yy += 12;
        }
        float passiveH = 38;
        boolean roomForPassive = cy + ch - yy > passiveH + 22;
        float textBottom = roomForPassive ? cy + ch - passiveH - 6 : cy + ch - 4;
        para(g, os(tw("skill." + skills()[i] + ".desc")), x + 8, yy, w - 16, textBottom, alpha(locked ? DIM : INK, a));
        if (roomForPassive) {
            // Call of the Erlking: the passive, Envy's purple, tier II
            float py = cy + ch - passiveH - 2;
            g.fill((int) x + 6, (int) py - 3, (int) (x + w - 6), (int) py - 2, alpha(GOLD_DK, 0.4f * a));
            boolean got = done() && tier() >= 2;
            labelTab(g, tr("passive").getString(), x + 6, py, a);
            Component pn = os(tw("erlking_name").getString());
            float pnx = x + 12 + font.width(os(tr("passive").getString())) + 12;
            poly(g, slant(pnx, py, font.width(pn) + 10, 11, 3), alpha(got ? ENVY : 0xFF3A3040, a), alpha(lerp(got ? ENVY : 0xFF3A3040, 0xFF000000, 0.45f), a));
            midText(g, font, pn, pnx + 5, py + 5.5f, 1, alpha(got ? 0xFFFFFFFF : DIM, a), false, false);
            para(g, os(tw(got ? "erlking_desc" : "erlking_locked")), x + 8, py + 15, w - 16, cy + ch - 1, alpha(got ? INK : DIM, a));
        }
    }

    /** A paragraph in (x, y, w), shrunk (down to 0.64x) until it fits above {@code bottom}; lines past it are dropped. Returns the y under it. */
    float para(GuiGraphics g, Component c, float x, float y, float w, float bottom, int col) {
        float sc = 1;
        List<FormattedCharSequence> ls = font.split(c, (int) w);
        for (float k : new float[]{0.9f, 0.8f, 0.72f, 0.64f}) {
            if (y + ls.size() * 10 * sc <= bottom) break;
            sc = k;
            ls = font.split(c, (int) (w / k));
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(sc, sc, 1);
        float yy = 0;
        for (var l : ls) {
            if (y + (yy + 9) * sc > bottom + 1) break;
            line(g, l, 0, yy, col);
            yy += 10;
        }
        g.pose().popPose();
        return y + yy * sc;
    }

    void line(GuiGraphics g, FormattedCharSequence l, float x, float y, int col) {
        if ((col >>> 24) >= 6) g.drawString(font, l, (int) x, (int) y, col, false);
    }

    /** A diamond (gold filled when it's met) and the text beside it on one line; returns the y under it. */
    float check(GuiGraphics g, float x, float y, float w, boolean ok, String text, float a) {
        float cx = x + 4, cy = y + 4.5f;
        float[][] d = {{cx, cy - 4}, {cx + 4, cy}, {cx, cy + 4}, {cx - 4, cy}};
        if (ok) {
            glow(g, cx, cy, 8, alpha(GOLD, 0.3f * a));
            poly(g, d, alpha(GOLD_HI, a), alpha(GOLD, a));
        } else poly(g, d, alpha(0xFF2A1612, a), alpha(0xFF1A0E0C, a));
        outline(g, d, 0.6f, alpha(ok ? GOLD_HI : NO, a), 1);
        Component c = os(text);
        midText(g, font, c, x + 13, cy, fit(font, c, w - 14, 1), alpha(ok ? INK : DIM, a), false, false);
        return y + 11;
    }

    /** The Uptie page: a card per tier, what it gives, owned (a corner tag) / next (its Threads) / locked (chained along its foot). */
    void tiers(GuiGraphics g, float x, float y, float w, float h, float a, float ft) {
        float ch = (h - 6) / 3;
        boolean done = done();
        for (int i = 0; i < 3; i++) {
            float cy = y + i * (ch + 3);
            float e = outCubic(span(ft - Math.max(tabAt, opened + 0.3f), i * 0.05f, 0.25f)) * a;
            boolean got = done && tier() > i, next = done && tier() == i;
            int fill = got ? 0xF0302214 : next ? 0xF0241A12 : 0xF0141110;
            poly(g, rect(x, cy, w, ch), alpha(fill, e), alpha(lerp(fill, 0xFF0A0806, 0.5f), e));
            outline(g, rect(x, cy, w, ch), got ? 0.9f : 0.5f, alpha(got ? GOLD : next ? GOLD_DK : 0xFF342C24, e), 1);
            // its tier bars as the badge
            float bh = Math.min(ch - 8, 18), bw = 4;
            for (int b = 0; b <= i; b++) {
                float[][] s = slant(x + 6 + b * (bw + 2), cy + ch / 2 - bh / 2, bw, bh, 1.5f);
                poly(g, s, alpha(got ? 0xFFFFD040 : 0xFF3A2A20, e), alpha(got ? 0xFFD83A14 : 0xFF241812, e));
            }
            float tx = x + 6 + 3 * (bw + 2) + 6;
            // OWNED, or the Threads it costs, as a tag in the card's top-right corner
            float tagW = 0;
            if (got || (next && i > 0)) {
                Component tg = os(got ? tr("tier_got").getString() : "x" + uptieCost());
                tagW = font.width(tg) * 0.8f + (got ? 8 : 18);
                float tgx = x + w - tagW - 2;
                poly(g, slant(tgx, cy + 2, tagW, 10, 2), alpha(got ? 0xFFE8B83A : 0xF0140E08, e), alpha(got ? 0xFFB07A18 : 0xF0140E08, e));
                if (!got) {
                    outline(g, slant(tgx, cy + 2, tagW, 10, 2), 0.5f, alpha(GOLD, e), 1);
                    g.pose().pushPose();
                    g.pose().translate(tgx + 3, cy + 2.5f, 0);
                    g.pose().scale(0.56f, 0.56f, 1);
                    g.renderItem(threadIcon(), 0, 0);
                    g.pose().popPose();
                }
                midText(g, font, tg, tgx + (got ? 4 : 14), cy + 7, 0.8f, alpha(got ? 0xFF1A1004 : (threads() >= uptieCost() ? GOLD_HI : NO), e), false, false);
            }
            // (smaller when it's long, or over a locked one's chain)
            float room = ch - 18 - (got || next ? 0 : 5), sc = 1;
            var lines = List.<FormattedCharSequence>of();
            if (ch >= 22) for (float k : new float[]{1, 0.9f, 0.8f, 0.72f, 0.64f}) {
                sc = k;
                lines = font.split(os(tw("tier" + (i + 1) + "_desc")), (int) ((x + w - 6 - tx) / k));
                if (lines.size() * 10 * k <= room + 0.5f) break;
            }
            int fitLines = Math.max(0, Math.min(lines.size(), (int) ((room + 0.5f) / (10 * sc))));
            float blockH = 12 + fitLines * 10 * sc, ty = cy + Math.max(2, (ch - blockH) / 2);
            Component nm = os(tw("tier" + (i + 1) + "_name").getString().toUpperCase());
            midText(g, font, nm, tx, ty + 5, fit(font, nm, x + w - tx - tagW - 6, 1), alpha(got ? GOLD_HI : next ? INK : FAINT, e), false, got);
            g.pose().pushPose();
            g.pose().translate(tx, ty + 12, 0);
            g.pose().scale(sc, sc, 1);
            for (int k = 0; k < fitLines; k++) line(g, lines.get(k), 0, k * 10, alpha(got ? INK : DIM, 0.8f * e));
            g.pose().popPose();
            if (!got && !(next && i > 0) && !(next && i == 0)) {
                chain(g, x + 4, cy + ch - 2.5f, x + w - 16, cy + ch - 2.5f, 0, 1, 4, 2.6f, 0.6f * e, 0, 0, ft);
                sprite(g, LOCK_SHACKLE, x + w - 9, cy + ch - 8, 8, 8, 0, 0, 1, alpha(0xFFFFFFFF, 0.9f * e), false);
                sprite(g, LOCK_BODY, x + w - 9, cy + ch - 4.5f, 10, 10, 0, 0, 1, alpha(0xFFFFFFFF, 0.9f * e), false);
            }
        }
    }

    /** A world the Mirror can't reach: its banner reads ???, chained; the panel's static. */
    void unknownWorld(GuiGraphics g, float t, float ft) {
        float e = enter(0);
        float by = nameY + 4, bh = 26, bx = rx + 22;
        float[][] band = slant(bx, by, cw - 22, bh, 8);
        poly(g, band, alpha(0xF0181410, e), alpha(0xF00E0B09, e));
        outline(g, band, 0.6f, alpha(0xFF3A342E, e), 1);
        blit(g, LOCK, rx + 6, by + bh / 2 - 10, 20, 20, alpha(0xFFFFFFFF, 0.7f * e), false);
        bigText(g, font, osBig("???"), bx + 18, by + bh / 2, 0.5f, alpha(FAINT, e), false, false);
        chain(g, bx + 4, by + bh + 3, bx + cw - 26, by + bh + 3, 0, 1, 5, 3.2f, 0.8f * e, 0, 0, ft);
        float pw = rx + cw - L, ph = height - 22 - panelY;
        panel(g, L, panelY, pw, ph, enter(3), ft);
        java.util.Random r = new java.util.Random((long) (ft * 15));
        for (int k = 0; k < 160; k++) {
            float px = L + 4 + r.nextFloat() * (pw - 8), y = panelY + 4 + r.nextFloat() * (ph - 8);
            g.fill((int) px, (int) y, (int) px + 1, (int) y + 1, alpha(r.nextBoolean() ? 0xFFFFFFFF : 0xFF806850, 0.08f * e));
        }
        Component hint = os(tr("unknown_hint"));
        midText(g, font, hint, L + pw / 2, panelY + ph / 2, fit(font, hint, pw - 16, 1), alpha(DIM, e), true, false);
    }

    /** Threads and PE, small, right-aligned under the panel. */
    void counters(GuiGraphics g, float t) {
        float e = enter(4);
        float y = height - 16;
        Component pe = os(st.pe + " PE"), th = os("x" + threads());
        float x = rx + cw - font.width(pe);
        text(g, font, pe, x, y + 1, 1, alpha(INK, e), false, true);
        x -= 13;
        g.pose().pushPose();
        g.pose().translate(x, y - 1, 0);
        g.pose().scale(0.625f, 0.625f, 1);
        g.renderItem(new ItemStack(com.slop.projectminecraft.ruins.Intoxication.BOTTLE.get()), 0, 0);
        g.pose().popPose();
        x -= font.width(th) + 10;
        text(g, font, th, x, y + 1, 1, alpha(INK, e), false, true);
        x -= 13;
        g.pose().pushPose();
        g.pose().translate(x, y - 1, 0);
        g.pose().scale(0.625f, 0.625f, 1);
        g.renderItem(threadIcon(), 0, 0);
        g.pose().popPose();
    }

    /** (Tours) where to point, in GUI coordinates: "tab0".."tab2", "skill0".."skill4", "icon0".."icon4" ("world*" is the swap icon),
     *  "uptie", "run", "extract". */
    public float[] tourPoint(String what) {
        if (what.startsWith("tab")) return new float[]{L + (what.charAt(3) - '0') * (tabW() + 4) + tabW() / 2, tabY + 7};
        if (what.startsWith("skill")) {
            int i = what.charAt(5) - '0';
            float x = L + 8, w = rx + cw - L - 16, ph = height - 22 - panelY - 12;
            float y = tab == 0 ? panelY + 7 + ph - Math.min(64, ph * 0.52f) + 20 : panelY + 7 + 13;
            return new float[]{x + w / 5 * i + w / 10, y};
        }
        if (what.startsWith("icon") || what.startsWith("world")) {
            MirrorButton b = icons[what.startsWith("world") ? 3 : what.charAt(4) - '0'];
            return new float[]{b.getX() + b.getWidth() / 2f, b.getY() + b.getHeight() / 2f};
        }
        MirrorButton b = what.equals("uptie") ? uptie : what.equals("run") ? run : extract;
        return new float[]{b.getX() + b.getWidth() / 2f, b.getY() + b.getHeight() / 2f};
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (scene != null) {
            scene.skip();
            return true;
        }
        if (runAt >= 0) return true;
        if (super.mouseClicked(mx, my, button)) return true;
        int tb = hitTab(mx, my);
        if (tb >= 0) {
            if (tb != tab) {
                tab = tb;
                tabAt = now();
                sound(ModSounds.MIRROR_TAB.get(), 1.0f + tb * 0.08f, 0.6f);
            }
            return true;
        }
        int sk = hitSkill(mx, my);
        if (sk >= 0) {
            boolean change = tab != 1 || skill != sk;
            skill = sk;
            if (tab != 1) {
                tab = 1;
                tabAt = now();
            }
            if (change) sound(ModSounds.MIRROR_TAB.get(), 1.1f + sk * 0.04f, 0.5f);
            return true;
        }
        if (info) {
            info = false;
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (scene != null) {
            // nothing reaches the buttons under a cutscene (a focused one would take Space or Enter)
            if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE || key == org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE || key == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER) scene.skip();
            return true;
        }
        if (runAt >= 0) return true;
        return super.keyPressed(key, scan, mods);
    }
}
