import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;

/**
 * The work console's sheet (textures/gui/work_panel.png, 256x160), drawn for this mod in the manner of a containment panel:
 * the four work icons at (i*64, 0), 64x64 each: Instinct (red, a fanged maw), Insight (cream, an eye), Request (purple,
 * a gunsight; his Attachment work), Repression (teal, a shield with arrows pressing in); the three result faces at
 * (0/16/32, 64), 16x16 (good, normal, bad); the Black damage mark at (48, 64), the White one at (64, 64); Attachment (blue,
 * two hands cupped round a heart; the plain Attachment work, for abnormalities without a deal of their own) at (0, 96).
 *
 * Usage: java tools/GenWorkPanel.java [resources dir]
 */
public class GenWorkPanel {
    static final Color RED = new Color(0xC42A3A), CREAM = new Color(0xE8E2C4), PURPLE = new Color(0x9B4FAE), TEAL = new Color(0x34B8A6),
            BLUE = new Color(0x3C78E0);
    static final Color INK = new Color(0x050505);

    public static void main(String[] args) throws IOException {
        String res = args.length > 0 ? args[0] : "src/main/resources";
        BufferedImage img = new BufferedImage(256, 160, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        instinct(g, 0);
        insight(g, 64);
        request(g, 128);
        repression(g, 192);
        face(g, 0, 64, new Color(0x3FC23F), 1);
        face(g, 16, 64, new Color(0xE8D23A), 0);
        face(g, 32, 64, new Color(0xD8383A), -1);
        blackMark(g, 48, 64);
        whiteMark(g, 64, 64);
        attachment(g, 0, 96);
        g.dispose();
        File out = new File(res, "assets/projectminecraft/textures/gui/work_panel.png");
        out.getParentFile().mkdirs();
        ImageIO.write(img, "png", out);
        System.out.println("wrote " + out);
    }

    /** A plate behind each icon: a slanted tablet with a notch, the icon's colour, the design cut out of it in black. */
    static void plate(Graphics2D g, int ox, Color c) {
        GeneralPath p = new GeneralPath();
        p.moveTo(ox + 10, 6);
        p.lineTo(ox + 56, 4);
        p.lineTo(ox + 58, 46);
        p.lineTo(ox + 44, 47);
        p.lineTo(ox + 43, 60);
        p.lineTo(ox + 8, 60);
        p.lineTo(ox + 6, 30);
        p.closePath();
        g.setColor(c);
        g.fill(p);
        g.setColor(INK);
        g.setStroke(new BasicStroke(1.5f));
        g.draw(p);
    }

    /** Instinct: a beast's maw snapping shut, teeth meeting, claw marks above. */
    static void instinct(Graphics2D g, int ox) {
        plate(g, ox, RED);
        g.setColor(INK);
        GeneralPath jaw = new GeneralPath();
        jaw.moveTo(ox + 14, 30);
        jaw.lineTo(ox + 50, 24);
        jaw.lineTo(ox + 50, 48);
        jaw.lineTo(ox + 14, 44);
        jaw.closePath();
        g.fill(jaw);
        g.setColor(RED);
        for (int i = 0; i < 5; i++) {
            int x = ox + 17 + i * 7;
            g.fill(tri(x, 29 - i, x + 5, 28 - i, x + 2.5f, 36));
            g.fill(tri(x + 2, 45, x + 7, 45, x + 4.5f, 38));
        }
        g.setColor(INK);
        g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < 3; i++) g.drawLine(ox + 22 + i * 9, 10, ox + 28 + i * 9, 20);
    }

    /** Insight: an open eye, its iris ringed, lines of sight going out. */
    static void insight(Graphics2D g, int ox) {
        plate(g, ox, CREAM);
        g.setColor(INK);
        GeneralPath eye = new GeneralPath();
        eye.moveTo(ox + 12, 32);
        eye.quadTo(ox + 32, 14, ox + 52, 32);
        eye.quadTo(ox + 32, 50, ox + 12, 32);
        eye.closePath();
        g.fill(eye);
        g.setColor(CREAM);
        g.fill(new Ellipse2D.Float(ox + 24, 24, 16, 16));
        g.setColor(INK);
        g.fill(new Ellipse2D.Float(ox + 28.5f, 28.5f, 7, 7));
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(ox + 32, 8, ox + 32, 15);
        g.drawLine(ox + 18, 12, ox + 22, 18);
        g.drawLine(ox + 46, 12, ox + 42, 18);
        g.drawLine(ox + 32, 49, ox + 32, 56);
    }

    /** Request (his Attachment work): a gunsight, its ring broken at the cross, a dot at the heart. */
    static void request(Graphics2D g, int ox) {
        plate(g, ox, PURPLE);
        g.setColor(INK);
        g.setStroke(new BasicStroke(3.2f));
        g.draw(new Ellipse2D.Float(ox + 17, 17, 30, 30));
        g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
        g.drawLine(ox + 32, 9, ox + 32, 24);
        g.drawLine(ox + 32, 40, ox + 32, 55);
        g.drawLine(ox + 9, 32, ox + 24, 32);
        g.drawLine(ox + 40, 32, ox + 55, 32);
        g.fill(new Ellipse2D.Float(ox + 29.5f, 29.5f, 5, 5));
        g.setColor(PURPLE);
        g.setStroke(new BasicStroke(3.6f));
        for (int k = 0; k < 4; k++) {
            double a = Math.PI / 4 + k * Math.PI / 2;
            g.drawLine((int) (ox + 32 + Math.cos(a) * 13), (int) (32 + Math.sin(a) * 13), (int) (ox + 32 + Math.cos(a) * 17), (int) (32 + Math.sin(a) * 17));
        }
    }

    /** Repression: a shield, four arrows pressing in on it from every side. */
    static void repression(Graphics2D g, int ox) {
        plate(g, ox, TEAL);
        g.setColor(INK);
        GeneralPath shield = new GeneralPath();
        shield.moveTo(ox + 24, 22);
        shield.lineTo(ox + 40, 22);
        shield.lineTo(ox + 40, 34);
        shield.quadTo(ox + 40, 42, ox + 32, 46);
        shield.quadTo(ox + 24, 42, ox + 24, 34);
        shield.closePath();
        g.fill(shield);
        g.setColor(TEAL);
        g.fill(new Ellipse2D.Float(ox + 29, 28, 6, 6));
        g.setColor(INK);
        arrow(g, ox + 32, 8, 0, 1);
        arrow(g, ox + 32, 58, 0, -1);
        arrow(g, ox + 9, 34, 1, 0);
        arrow(g, ox + 55, 34, -1, 0);
    }

    static void arrow(Graphics2D g, float x, float y, float dx, float dy) {
        g.setStroke(new BasicStroke(2.6f));
        g.drawLine((int) x, (int) y, (int) (x + dx * 8), (int) (y + dy * 8));
        float hx = x + dx * 12, hy = y + dy * 12, px = -dy, py = dx;
        g.fill(tri(hx, hy, x + dx * 7 + px * 4, y + dy * 7 + py * 4, x + dx * 7 - px * 4, y + dy * 7 - py * 4));
    }

    static GeneralPath tri(float x0, float y0, float x1, float y1, float x2, float y2) {
        GeneralPath p = new GeneralPath();
        p.moveTo(x0, y0);
        p.lineTo(x1, y1);
        p.lineTo(x2, y2);
        p.closePath();
        return p;
    }

    /** A round face: smiling, flat or frowning. */
    static void face(Graphics2D g, int x, int y, Color c, int mood) {
        g.setColor(c);
        g.fill(new Ellipse2D.Float(x + 1, y + 1, 14, 14));
        g.setColor(c.darker().darker());
        g.setStroke(new BasicStroke(1f));
        g.draw(new Ellipse2D.Float(x + 1, y + 1, 14, 14));
        g.fill(new Ellipse2D.Float(x + 4.5f, y + 5, 2, 2.5f));
        g.fill(new Ellipse2D.Float(x + 9.5f, y + 5, 2, 2.5f));
        g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        GeneralPath m = new GeneralPath();
        m.moveTo(x + 4.5f, y + 10.5f - (mood < 0 ? 1 : 0));
        m.quadTo(x + 8, y + 10.5f + mood * 2.5f, x + 11.5f, y + 10.5f - (mood < 0 ? 1 : 0));
        g.draw(m);
    }

    /** Black damage: a dark violet shard with a pale edge. */
    static void blackMark(Graphics2D g, int x, int y) {
        GeneralPath p = new GeneralPath();
        p.moveTo(x + 8, y + 1);
        p.lineTo(x + 14, y + 8);
        p.lineTo(x + 8, y + 15);
        p.lineTo(x + 2, y + 8);
        p.closePath();
        g.setColor(new Color(0x3A1E52));
        g.fill(p);
        g.setColor(new Color(0xC9A6E8));
        g.setStroke(new BasicStroke(1.2f));
        g.draw(p);
        g.fill(new Ellipse2D.Float(x + 6.5f, y + 6.5f, 3, 3));
    }

    /** White damage: a pale shard (the mind, not the body) with a soft grey edge. */
    static void whiteMark(Graphics2D g, int x, int y) {
        GeneralPath p = new GeneralPath();
        p.moveTo(x + 8, y + 1);
        p.lineTo(x + 14, y + 8);
        p.lineTo(x + 8, y + 15);
        p.lineTo(x + 2, y + 8);
        p.closePath();
        g.setColor(new Color(0xF2EEE2));
        g.fill(p);
        g.setColor(new Color(0x8A8478));
        g.setStroke(new BasicStroke(1.2f));
        g.draw(p);
        g.fill(new Ellipse2D.Float(x + 6.5f, y + 6.5f, 3, 3));
    }

    /** Attachment: two open hands cupped from below round a heart. */
    static void attachment(Graphics2D g, int ox, int oy) {
        g.translate(0, oy);
        plate(g, ox, BLUE);
        g.setColor(INK);
        GeneralPath heart = new GeneralPath();
        heart.moveTo(ox + 32, 40);
        heart.curveTo(ox + 18, 30, ox + 20, 15, ox + 32, 22);
        heart.curveTo(ox + 44, 15, ox + 46, 30, ox + 32, 40);
        heart.closePath();
        g.fill(heart);
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        GeneralPath hands = new GeneralPath();
        hands.moveTo(ox + 13, 34);
        hands.quadTo(ox + 15, 50, ox + 32, 51);
        hands.quadTo(ox + 49, 50, ox + 51, 34);
        g.draw(hands);
        for (int k = 0; k < 3; k++) {
            g.drawLine(ox + 13 + k * 3, 34 - k, ox + 11 + k * 3, 28 - k);
            g.drawLine(ox + 51 - k * 3, 34 - k, ox + 53 - k * 3, 28 - k);
        }
        g.translate(0, -oy);
    }
}
