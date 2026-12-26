import java.nio.file.*;
import java.util.*;

/**
 * Source of the logo and the widget icons. Writes them as Android vector drawables and,
 * optionally, HTML pages: a contact sheet and the pictures in docs/ (see the README).
 *
 *   java tools/Icons.java app/src/main/res/drawable [pages-dir]
 */
public class Icons {
    /** One path. The fill is "#RRGGBB" or "x1,y1,x2,y2,#from,#to" for a linear gradient. */
    record Shape(String path, String fill, String stroke, double width, double zoom) {}

    static final Map<String, List<Shape>> ICONS = new LinkedHashMap<>();
    static List<Shape> current;
    /** Enlargement applied to what is drawn next, around the middle of the ground line. */
    static double zoom = 1;

    static void icon(String name) { ICONS.put(name, current = new ArrayList<>()); }
    static void fill(String path, String fill) { current.add(new Shape(path, fill, null, 0, zoom)); }
    static void line(String path, String color, double width) { current.add(new Shape(path, null, color, width, zoom)); }

    static String n(double v) {
        String s = String.format(Locale.ROOT, "%.2f", v);
        return s.replaceAll("0+$", "").replaceAll("\\.$", "");
    }
    static String rect(double x, double y, double w, double h, double r) {
        if (r == 0) return "M" + n(x) + "," + n(y) + "h" + n(w) + "v" + n(h) + "h" + n(-w) + "z";
        String a = "a" + n(r) + "," + n(r) + " 0 0 1 ";
        return "M" + n(x + r) + "," + n(y) + "h" + n(w - 2 * r) + a + n(r) + "," + n(r) + "v" + n(h - 2 * r)
            + a + n(-r) + "," + n(r) + "h" + n(-(w - 2 * r)) + a + n(-r) + "," + n(-r) + "v" + n(-(h - 2 * r))
            + a + n(r) + "," + n(-r) + "z";
    }
    static String circle(double cx, double cy, double r) {
        return "M" + n(cx - r) + "," + n(cy) + "a" + n(r) + "," + n(r) + " 0 1 1 " + n(2 * r) + ",0a"
            + n(r) + "," + n(r) + " 0 1 1 " + n(-2 * r) + ",0z";
    }
    static String down(double y1, double y2, String a, String b) { return "0," + n(y1) + ",0," + n(y2) + "," + a + "," + b; }
    static String across(double x1, double x2, String a, String b) { return n(x1) + ",0," + n(x2) + ",0," + a + "," + b; }

    // --- Garages ---------------------------------------------------------

    static void house() {
        fill(rect(12, 34, 72, 54, 3), down(34, 88, "#FFF3E0", "#E8CFAE"));
        fill("M48,8L92,33a3,3 0 0 1 -1.5,5.6H5.5A3,3 0 0 1 4,33z", down(8, 38, "#FF8A65", "#D84315"));
        fill("M48,8L92,33a3,3 0 0 1 0.9,4.4L48,14L3.1,37.4A3,3 0 0 1 4,33z", "#FFAB91");
        fill(rect(18, 42, 60, 46, 2), "#8D6E63");
    }
    static void interior() {
        fill(rect(21, 45, 54, 43, 0), down(45, 88, "#1B2A41", "#3A506B"));
        fill(rect(44, 45, 8, 2.5, 0), "#FFE082");
        fill("M44,47.5h8L66,88H30z", "#33FFE082");
    }
    static void car() {
        fill("M35,68l3.5,-9a4,4 0 0 1 3.7,-2.5h11.6a4,4 0 0 1 3.7,2.5l3.5,9z", "#0277BD");
        fill("M38,67l2.6,-6.6a2,2 0 0 1 1.9,-1.2h11a2,2 0 0 1 1.9,1.2L58,67z", "#B3E5FC");
        fill(rect(32, 81, 7, 7, 2), "#101820");
        fill(rect(57, 81, 7, 7, 2), "#101820");
        fill(rect(30, 66, 36, 18, 5), down(66, 84, "#4FC3F7", "#0288D1"));
        fill(circle(36.5, 73, 3), "#FFF9C4");
        fill(circle(59.5, 73, 3), "#FFF9C4");
        fill(rect(42, 75, 12, 4, 1.5), "#01579B");
    }
    /** Sectional door whose visible panels end at the given height. */
    static void sections(double bottom) {
        double panel = 10.75;
        int i = 0;
        for (double y = bottom - panel; y > 45 - panel + 0.01; y -= panel, i++) {
            double top = Math.max(y, 45);
            double h = y + panel - top;
            fill(rect(21, top, 54, h - 0.9, 0), down(top, top + h, "#FAFCFF", "#B8C7D6"));
            fill(rect(21, y + panel - 0.9, 54, 0.9, 0), "#78909C");
            boolean windows = i == 3 || (bottom < 80 && i == 1);
            for (int k = 0; k < 4 && h > 8; k++) {
                double x = 24.5 + k * 12.2;
                fill(rect(x, top + 2.4, 10, h - 5.6, 1), windows ? down(top, top + h, "#4FC3F7", "#0277BD") : "#DCE5EE");
            }
        }
        fill(rect(21, bottom - 1.6, 54, 1.6, 0), "#455A64");
    }
    static void leaf(double x, boolean handleRight) {
        fill(rect(x, 45, 26.5, 43, 0), down(45, 88, "#B9774A", "#8A4F2A"));
        for (int k = 1; k < 4; k++) fill(rect(x + k * 6.6, 45, 0.9, 43, 0), "#6D3B1C");
        fill(rect(x, 51, 26.5, 3.4, 0), "#5D3317");
        fill(rect(x, 78, 26.5, 3.4, 0), "#5D3317");
        fill(rect(handleRight ? x + 21.5 : x + 2.5, 62, 2.5, 9, 1.2), "#FFD54F");
    }
    /** Pair of leaves swung towards the viewer, each `w` wide on screen. */
    static void swungLeaves(double w, double drop) {
        for (int side = 0; side < 2; side++) {
            double hinge = side == 0 ? 21 : 75, dir = side == 0 ? -1 : 1;
            double edge = hinge + dir * w;
            String p = "M" + n(hinge) + ",45L" + n(edge) + "," + n(45 - drop) + "V" + n(88 + drop) + "L" + n(hinge) + ",88z";
            fill(p, across(hinge, edge, "#8A4F2A", "#D08B5B"));
            for (double f : new double[]{0.33, 0.66}) {
                double x = hinge + dir * w * f;
                line("M" + n(x) + "," + n(45 - drop * f) + "V" + n(88 + drop * f), "#6D3B1C", 0.9);
            }
            for (double[] y : new double[][]{{52, 0.7}, {80, 0.7}})
                line("M" + n(hinge) + "," + n(y[0]) + "L" + n(edge) + "," + n(y[0] + (y[0] < 66 ? -drop : drop) * y[1]), "#5D3317", 2.6);
            line("M" + n(edge - dir * 2.4) + ",62v9", "#FFD54F", 2);
        }
    }

    // --- Garages without a roof ------------------------------------------

    static void facade() {
        fill(rect(8, 20, 80, 68, 2), down(20, 88, "#FFFFFF", "#CBD5DC"));
        fill(rect(3, 14, 90, 9, 3), down(14, 23, "#546E7A", "#2B3A42"));
        fill(rect(36, 27, 24, 3, 1.5), "#FFD54F");
        fill("M36,30h24l5,6H31z", "#40FFD54F");
        zoom = 1.18;
        fill(rect(18.5, 42.5, 59, 45.5, 1.5), "#37474F");
    }
    /** Smooth grey sectional door whose visible part ends at the given height. */
    static void slats(double bottom) {
        fill(rect(21, 45, 54, bottom - 45, 0), down(45, bottom, "#90A4AE", "#5B717D"));
        for (double y = bottom - 7.2; y > 46; y -= 7.2) fill(rect(21, y, 54, 1, 0), "#455A64");
        if (bottom > 60) for (int k = 0; k < 4; k++) fill(rect(25 + k * 12, bottom > 80 ? 53.6 : bottom - 13, 10, 4, 0.8), down(45, 66, "#B3E5FC", "#4FC3F7"));
        fill(rect(21, bottom - 1.6, 54, 1.6, 0), "#263238");
    }
    /** One leaf hinged on the left, `w` wide on screen and swung `drop` towards the viewer. */
    static void singleLeaf(double w, double drop) {
        double e = 21 + w, dir = Math.signum(w);
        fill("M21,45L" + n(e) + "," + n(45 - drop) + "V" + n(88 + drop) + "L21,88z", across(21, e, "#37596B", "#6F98AC"));
        for (int k = 1; k < 5; k++) {
            double f = k / 5.0, x = 21 + w * f;
            line("M" + n(x) + "," + n(45 - drop * f) + "V" + n(88 + drop * f), "#2C4756", 0.9);
        }
        line("M" + n(e - dir * Math.max(2.6, Math.abs(w) * 0.09)) + ",57v19", "#ECEFF1", 2.2);
    }

    // --- Door ------------------------------------------------------------

    static void doorFrame(boolean wood) {
        fill(rect(10, 86, 76, 4, 2), "#8FA0AE");
        fill(rect(22, 8.5, 52, 78, 3), wood ? down(8.5, 86.5, "#3A444D", "#1C2329") : down(8.5, 86.5, "#FFFFFF", "#CDD6DE"));
    }
    /** Lit hall behind the door, with its lamp. */
    static void doorway() {
        fill(rect(26, 13, 44, 73, 0), down(13, 86, "#FFF6DC", "#FFCB63"));
        fill("M63,13h7v73l-7,-7z", "#FFE9B8");
        fill("M26,86L44.5,79H63L70,86z", "#F2A93B");
        line("M55,13v11", "#5C4A2A", 1.4);
        fill("M50,29a5,5 0 0 1 10,0z", "#37424C");
        fill(circle(55, 30, 2.2), "#FFFFFF");
    }
    /** Anthracite leaf with a strip of glass and a long steel handle, `w` wide on screen, swung inwards by `drop`. */
    static void doorLeaf(double w, double drop) {
        boolean closed = drop == 0;
        fill(onLeaf(w, drop, 0, 0, 1, 1), closed ? down(13, 86, "#566573", "#2C363F") : across(26, 26 + w, "#566573", "#27313A"));
        fill(onLeaf(w, drop, 0.16, 0.1, 0.27, 0.9), closed ? down(20, 79, "#C9ECFC", "#7DBEDF") : "#FFE7A8");
        fill(onLeaf(w, drop, 0.78, 0.25, 0.86, 0.75), down(31, 68, "#FFFFFF", "#AEBBC6"));
    }
    /** The same leaf in oak, with horizontal grooves and a black handle. */
    static void woodenLeaf(double w, double drop) {
        fill(onLeaf(w, drop, 0, 0, 1, 1), drop == 0 ? down(13, 86, "#D9A066", "#B4763C") : across(26, 26 + w, "#D39A60", "#8F5B2C"));
        for (int i = 1; i < 6; i++) fill(onLeaf(w, drop, 0, i / 6.0 - 0.006, 1, i / 6.0 + 0.006), "#7F4E22");
        fill(onLeaf(w, drop, 0.8, 0.22, 0.88, 0.78), "#20272D");
    }
    /** Rectangle drawn on the leaf, in fractions of its width and height, in perspective. */
    static String onLeaf(double w, double drop, double u0, double v0, double u1, double v1) {
        StringBuilder path = new StringBuilder();
        for (double[] p : new double[][]{{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}}) {
            double top = 13 + drop * p[0], bottom = 86 - drop * p[0];
            path.append(path.length() == 0 ? "M" : "L").append(n(26 + w * p[0])).append(",").append(n(top + (bottom - top) * p[1]));
        }
        return path + "z";
    }

    // --- Locks -----------------------------------------------------------

    static void smartLock(boolean locked) {
        fill(circle(48, 50, 41), "#33000000");
        fill(circle(48, 48, 41), down(7, 89, "#5C6B7A", "#1C252E"));
        fill(circle(48, 48, 36), down(12, 84, "#2B3640", "#10161C"));
        line(circle(48, 48, 32), locked ? "#00E676" : "#40B4FF", 4.5);
        fill(circle(48, 48, 25), down(23, 73, "#F5F7FA", "#A9B7C4"));
        String knob = locked ? rect(42.5, 26, 11, 44, 5.5) : rect(26, 42.5, 44, 11, 5.5);
        fill(knob, down(26, 70, "#78909C", "#37474F"));
        fill(circle(locked ? 48 : 31.5, locked ? 31.5 : 48, 2.4), locked ? "#00E676" : "#40B4FF");
    }
    static void padlock(boolean locked) {
        String shackle = locked ? "M30,46V30a18,18 0 0 1 36,0V46" : "M30,46V24a18,18 0 0 1 35.2,-5.4";
        line(shackle, "#607D8B", 9);
        line(shackle, "#CFD8DC", 5);
        String top = locked ? "#FFD54F" : "#FFB74D", bottom = locked ? "#FF8F00" : "#E65100";
        fill(rect(18, 42, 60, 46, 9), down(42, 88, top, bottom));
        fill(rect(22, 46, 52, 4, 2), "#66FFFFFF");
        fill(circle(48, 61, 6), "#4E342E");
        fill("M45.5,63h5l2.5,14h-10z", "#4E342E");
    }

    // --- Light and switch ------------------------------------------------

    static void bulb(boolean on) {
        if (on) {
            fill(circle(48, 42, 40), "#33FFEB3B");
            for (int a = -180; a <= 0; a += 36) {
                double r = Math.toRadians(a), c = Math.cos(r), s = Math.sin(r);
                line("M" + n(48 + 32 * c) + "," + n(40 + 32 * s) + "L" + n(48 + 38 * c) + "," + n(40 + 38 * s), "#FFC107", 4);
            }
        }
        fill("M48,14a25,25 0 0 0 -14.5,45.4c3.2,2.4 4.5,5.4 4.5,8.6h20c0,-3.2 1.3,-6.2 4.5,-8.6A25,25 0 0 0 48,14z",
            on ? down(14, 68, "#FFF59D", "#FFB300") : down(14, 68, "#ECEFF1", "#90A4AE"));
        line("M42,67V50l-4,-6M54,67V50l4,-6M42,50h12", on ? "#FF6F00" : "#607D8B", 2.4);
        fill("M33,34a16,16 0 0 1 10,-11a2,2 0 0 1 1.4,3.6a13,13 0 0 0 -7.4,8.4a2,2 0 0 1 -4,-1z", "#CCFFFFFF");
        fill(rect(37, 69, 22, 5, 2.5), "#78909C");
        fill(rect(37, 75.5, 22, 5, 2.5), "#607D8B");
        fill("M41,82h14l-3,5a3,3 0 0 1 -2.6,1.5h-2.8A3,3 0 0 1 44,87z", "#455A64");
    }
    static void toggle(boolean on) {
        fill(rect(6, 26, 84, 48, 24), "#33000000");
        fill(rect(6, 23, 84, 48, 24), on ? down(23, 71, "#69F0AE", "#00A65A") : down(23, 71, "#90A4AE", "#546E7A"));
        double x = on ? 66 : 30;
        fill(circle(x, 49, 20), "#33000000");
        fill(circle(x, 47, 20), down(27, 67, "#FFFFFF", "#D5DEE6"));
        line("M" + n(x) + ",38v8", on ? "#00A65A" : "#78909C", 3.6);
        line("M" + n(x - 5.6) + ",41.5a8,8 0 1 0 11.2,0", on ? "#00A65A" : "#78909C", 3.6);
    }

    // --- Screens ---------------------------------------------------------

    /** Glass of a screen: a dawn landscape when on, dark with a reflection when off. */
    static void glass(double x, double y, double w, double h, boolean on) {
        fill(rect(x, y, w, h, 2.5), on ? down(y, y + h, "#4527A0", "#FF8A65") : down(y, y + h, "#37474F", "#151C21"));
        if (!on) {
            fill("M" + n(x + w * .12) + "," + n(y) + "h" + n(w * .22) + "L" + n(x + w * .16) + "," + n(y + h) + "h" + n(-w * .16) + "V" + n(y + h * .6) + "z", "#1FFFFFFF");
            return;
        }
        fill(circle(x + w * .68, y + h * .42, h * .17), "#FFE082");
        double base = y + h;
        fill("M" + n(x) + "," + n(base - h * .22) + "L" + n(x + w * .3) + "," + n(y + h * .42) + "L" + n(x + w * .62) + "," + n(base) + "H" + n(x + 2.5)
            + "a2.5,2.5 0 0 1 -2.5,-2.5z", "#5E35B1");
        fill("M" + n(x + w * .34) + "," + n(base) + "L" + n(x + w * .7) + "," + n(y + h * .6) + "L" + n(x + w) + "," + n(base - h * .16) + "V" + n(base - 2.5)
            + "a2.5,2.5 0 0 1 -2.5,2.5z", "#311B92");
    }
    static void computer(boolean on) {
        // Monitor
        fill("M27,64h14l2,12H25z", down(64, 76, "#90A4AE", "#607D8B"));
        fill(rect(19, 75, 30, 4.5, 2.2), "#78909C");
        fill(rect(3, 16, 62, 50, 5), down(16, 66, "#546E7A", "#263238"));
        glass(7, 20, 54, 39, on);
        fill(circle(34, 62.5, 1.5), on ? "#69F0AE" : "#78909C");
        // Tower
        fill(rect(69, 16, 24, 64, 4), down(16, 80, "#ECEFF1", "#9FB0BA"));
        fill(rect(73, 22, 16, 3.4, 1.7), "#78909C");
        fill(rect(73, 28.5, 16, 3.4, 1.7), "#78909C");
        if (on) fill(circle(81, 45, 8.5), "#5500E676");
        fill(circle(81, 45, 5.6), "#37474F");
        line("M81,42v2.6", on ? "#69F0AE" : "#90A4AE", 1.5);
        line("M78.9,43.4a3,3 0 1 0 4.2,0", on ? "#69F0AE" : "#90A4AE", 1.5);
        for (int k = 0; k < 4; k++) fill(rect(74, 60 + k * 4, 14, 1.8, 0.9), "#90A4AE");
        // Keyboard
        fill(rect(8, 83, 52, 6, 2.5), down(83, 89, "#CFD8DC", "#90A4AE"));
        fill(rect(72, 83, 10, 6, 3), down(83, 89, "#CFD8DC", "#90A4AE"));
    }
    static void television(boolean on) {
        if (on) fill(rect(0, 12, 96, 66, 12), "#337E57C2");
        line("M28,76l-6,9M68,76l6,9", "#607D8B", 4.5);
        fill(rect(4, 16, 88, 60, 5), down(16, 76, "#455A64", "#1B2429"));
        glass(8, 20, 80, 48, on);
        fill(circle(48, 72, 1.6), on ? "#69F0AE" : "#FF5252");
        if (on) {
            fill(circle(48, 44, 11), "#CCFFFFFF");
            fill("M44.5,38.2v11.6a1,1 0 0 0 1.5,.9l9.4,-5.8a1,1 0 0 0 0,-1.8l-9.4,-5.8a1,1 0 0 0 -1.5,.9z", "#4527A0");
        }
    }

    // --- Alarms ----------------------------------------------------------

    /** What an alarm is doing: the four drawings of each alarm icon. */
    enum Alarm {
        ARMED("#4BE39A", "#00804A"), DISARMED("#B4C2CC", "#5F7480"), CHANGING("#FFD65C", "#F08A00"), TRIGGERED("#FF8A7A", "#C21F1F");
        final String light, dark;
        Alarm(String light, String dark) { this.light = light; this.dark = dark; }
    }
    static void shieldBody(String light, String dark) {
        fill("M48,5L84,17.5V44c0,23 -14.5,38 -36,47.5C26.5,82 12,67 12,44V17.5z", down(5, 91, "#FFFFFF", "#C3CFD8"));
        fill("M48,11.5L78,22V44c0,19.5 -12,32.5 -30,41C30,76.5 18,63.5 18,44V22z", down(11, 85, light, dark));
        fill("M48,11.5V85C30,76.5 18,63.5 18,44V22z", "#26FFFFFF");
    }
    /** White sign of a state, around (x, y) and `k` times its size in the shield. */
    static void sign(Alarm state, double x, double y, double k) {
        String white = "#FFFFFF";
        switch (state) {
            case ARMED, DISARMED -> {
                String side = "M" + n(x - 8 * k) + "," + n(y - 2 * k) + "v" + n(-6 * k) + "a" + n(8 * k) + "," + n(8 * k) + " 0 0 1 ";
                line(side + (state == Alarm.ARMED ? n(16 * k) + ",0v" + n(6 * k) : n(15 * k) + "," + n(-3.6 * k)), white, 4 * k);
                fill(rect(x - 13 * k, y - 2 * k, 26 * k, 20 * k, 4 * k), white);
                fill(circle(x, y + 8 * k, 3.2 * k), state.dark);
            }
            case CHANGING -> {
                line(circle(x, y, 14 * k), white, 4 * k);
                line("M" + n(x) + "," + n(y - 8 * k) + "v" + n(8 * k) + "l" + n(5.5 * k) + "," + n(4 * k), white, 4 * k);
            }
            case TRIGGERED -> {
                line("M" + n(x) + "," + n(y - 16 * k) + "v" + n(19 * k), white, 7 * k);
                fill(circle(x, y + 14 * k, 4.4 * k), white);
            }
        }
    }
    static void shield(Alarm state) { shieldBody(state.light, state.dark); sign(state, 48, 45, 1); }

    /** Keypad on the wall, with its screen in the colour of the state. */
    static void panel(Alarm state) {
        fill(rect(13, 8, 70, 83, 9), "#33000000");
        fill(rect(13, 5, 70, 83, 9), down(5, 88, "#FFFFFF", "#C9D4DC"));
        fill(rect(19, 11, 58, 32, 5), down(11, 43, state.light, state.dark));
        fill("M24,11h20l-14,32h-6a5,5 0 0 1 -5,-5v-22a5,5 0 0 1 5,-5z", "#26FFFFFF");
        sign(state, 48, state == Alarm.ARMED || state == Alarm.DISARMED ? 25 : 27, state == Alarm.CHANGING ? 0.75 : 0.7);
        for (int k = 0; k < 9; k++) fill(rect(21 + k % 3 * 19, 48 + k / 3 * 12.5, 16, 9.5, 3), down(48, 82, "#6B7F8C", "#455A64"));
    }

    /** Beacon: dark while there is nothing to tell, and lit with rays when it goes off. */
    static void siren(Alarm state) {
        boolean on = state == Alarm.TRIGGERED;
        if (on) {
            fill(circle(48, 48, 46), "#40FF5252");
            for (int a = -165; a < 0; a += 30) {
                double r = Math.toRadians(a), c = Math.cos(r), s = Math.sin(r);
                line("M" + n(48 + 34 * c) + "," + n(48 + 34 * s) + "L" + n(48 + 43 * c) + "," + n(48 + 43 * s), "#FFE082", 4.5);
            }
        }
        fill("M23,72V47a25,25 0 0 1 50,0V72z", down(22, 72, state.light, state.dark));
        fill("M30,66V47a18,18 0 0 1 11,-16.600a2.4,2.4 0 0 1 2,4.3a13.4,13.4 0 0 0 -8,12.300v19a2.5,2.5 0 0 1 -5,0z", "#80FFFFFF");
        fill("M42,72V54a6,6 0 0 1 12,0v18z", on ? "#FFF3C4" : "#55FFFFFF");
        fill(rect(13, 70, 70, 18, 5), down(70, 88, "#546E7A", "#263238"));
        fill(circle(48, 79, 3.4), state.light);
    }

    /** One of the ways to arm, for the window that asks for it. */
    static void mode(String name) {
        icon("ic_arm_" + name);
        shieldBody("#6CCBFF", "#0B6CB0");
        String white = "#FFFFFF", blue = "#0B6CB0";
        switch (name) {
            case "home" -> {
                fill("M48,24L69,43.500h-6V62a2,2 0 0 1 -2,2H35a2,2 0 0 1 -2,-2V43.500h-6z", white);
                fill(rect(43, 49, 10, 15, 1), blue);
            }
            case "away" -> {
                line("M46,29H33V63H46", white, 5);
                line("M43,46H66M57,37l9,9l-9,9", white, 5);
            }
            case "night" -> {
                fill("M52,25a21,21 0 1 0 15,31a17,17 0 0 1 -15,-31z", white);
                fill(circle(62, 33, 2.6), white);
            }
            case "vacation" -> {
                line("M41,34v-5a3,3 0 0 1 3,-3h8a3,3 0 0 1 3,3v5", white, 4);
                fill(rect(28, 34, 40, 29, 5), white);
                fill(rect(35, 34, 3, 29, 0), blue);
                fill(rect(58, 34, 3, 29, 0), blue);
            }
            case "custom" -> {
                for (int k = 0; k < 3; k++) {
                    double y = 33 + k * 12, x = new double[]{56, 40, 52}[k];
                    line("M31,"  + n(y) + "H65", white, 4);
                    fill(circle(x, y, 5.5), white);
                    fill(circle(x, y, 2.4), blue);
                }
            }
            default -> throw new IllegalArgumentException(name);
        }
    }

    static void draw() {
        icon("ic_logo"); logo();
        icon("ic_logo_mono"); silhouette();
        icon("ic_garage_closed"); house(); interior(); sections(88);
        icon("ic_garage_moving"); house(); interior(); car(); sections(67);
        icon("ic_garage_open"); house(); interior(); car(); sections(50);
        icon("ic_gate_closed"); house(); leaf(21, true); leaf(48.5, false); fill(rect(47.5, 45, 1, 43, 0), "#3E2110");
        icon("ic_gate_moving"); house(); interior(); car(); swungLeaves(-14, 3);
        icon("ic_gate_open"); house(); interior(); car(); swungLeaves(16, 5);
        icon("ic_garage_modern_closed"); facade(); slats(88); zoom = 1;
        icon("ic_garage_modern_moving"); facade(); interior(); car(); slats(66); zoom = 1;
        icon("ic_garage_modern_open"); facade(); interior(); car(); slats(49); zoom = 1;
        icon("ic_gate_modern_closed"); facade(); leaf(21, true); leaf(48.5, false); fill(rect(47.5, 45, 1, 43, 0), "#3E2110"); zoom = 1;
        icon("ic_gate_modern_moving"); facade(); interior(); car(); swungLeaves(-14, 3); zoom = 1;
        icon("ic_gate_modern_open"); facade(); interior(); car(); swungLeaves(12, 4); zoom = 1;
        icon("ic_gate_single_closed"); facade(); singleLeaf(54, 0); zoom = 1;
        icon("ic_gate_single_moving"); facade(); interior(); car(); singleLeaf(28, 3.5); zoom = 1;
        icon("ic_gate_single_open"); facade(); interior(); car(); singleLeaf(-13, 4); zoom = 1;
        icon("ic_door_closed"); doorFrame(false); doorLeaf(44, 0);
        icon("ic_door_moving"); doorFrame(false); doorway(); doorLeaf(32, 3);
        icon("ic_door_open"); doorFrame(false); doorway(); doorLeaf(18.5, 7);
        icon("ic_door_wood_closed"); doorFrame(true); woodenLeaf(44, 0);
        icon("ic_door_wood_moving"); doorFrame(true); doorway(); woodenLeaf(32, 3);
        icon("ic_door_wood_open"); doorFrame(true); doorway(); woodenLeaf(18.5, 7);
        icon("ic_smartlock_closed"); smartLock(true);
        icon("ic_smartlock_open"); smartLock(false);
        icon("ic_padlock_closed"); padlock(true);
        icon("ic_padlock_open"); padlock(false);
        String[] ends = {"closed", "open", "moving", "triggered"};
        for (Alarm state : Alarm.values()) {
            String end = ends[state.ordinal()];
            icon("ic_shield_" + end); shield(state);
            icon("ic_alarm_panel_" + end); panel(state);
            icon("ic_siren_" + end); siren(state);
        }
        for (String name : new String[]{"home", "away", "night", "vacation", "custom"}) mode(name);
        icon("ic_light_closed"); bulb(false);
        icon("ic_light_open"); bulb(true);
        icon("ic_switch_closed"); toggle(false);
        icon("ic_switch_open"); toggle(true);
        icon("ic_computer_closed"); computer(false);
        icon("ic_computer_open"); computer(true);
        icon("ic_tv_closed"); television(false);
        icon("ic_tv_open"); television(true);
    }

    // --- Logo --------------------------------------------------------------

    static final String HOUSE = "M43.8,10.9a6,6 0 0 1 8.4,0L85.2,43.2a9,9 0 0 1 2.8,6.5V78a8,8 0 0 1 -8,8H16a8,8 0 0 1 -8,-8V49.7a9,9 0 0 1 2.8,-6.5z";
    static final double[][] TILES = {{29, 36}, {50, 36}, {29, 57}, {50, 57}};

    static void logo() {
        fill(HOUSE, down(9, 86, "#FFFFFF", "#D9F1FC"));
        String[][] colors = {{"#4FCBF7", "#18A7DE"}, {"#FFD54F", "#FF9F1C"}, {"#1E88C9", "#0B5E94"}, {"#4FCBF7", "#18A7DE"}};
        for (int i = 0; i < 4; i++) {
            double x = TILES[i][0], y = TILES[i][1];
            fill(rect(x, y, 17, 17, 4.5), down(y, y + 17, colors[i][0], colors[i][1]));
        }
    }
    /** One colour, with the tiles cut out: themed launcher icon and status bar. */
    static void silhouette() {
        StringBuilder path = new StringBuilder(HOUSE);
        for (double[] t : TILES) path.append(rect(t[0], t[1], 17, 17, 4.5));
        fill(path.toString(), "#FFFFFF");
    }

    static String android(List<Shape> shapes) {
        StringBuilder b = new StringBuilder("<!-- Generated by tools/Icons.java, do not edit. -->\n"
            + "<vector xmlns:android=\"http://schemas.android.com/apk/res/android\"\n    xmlns:aapt=\"http://schemas.android.com/aapt\"\n"
            + "    android:width=\"96dp\" android:height=\"96dp\" android:viewportWidth=\"96\" android:viewportHeight=\"96\">\n");
        for (Shape s : shapes) {
            if (s.zoom != 1) b.append("    <group android:pivotX=\"48\" android:pivotY=\"88\" android:scaleX=\"" + n(s.zoom) + "\" android:scaleY=\"" + n(s.zoom) + "\">\n");
            b.append("    <path android:pathData=\"").append(s.path).append('"');
            if (s.stroke != null) {
                b.append(" android:strokeColor=\"").append(s.stroke).append("\" android:strokeWidth=\"").append(n(s.width))
                    .append("\" android:strokeLineCap=\"round\" android:strokeLineJoin=\"round\"/>\n");
            } else if (s.fill.startsWith("#")) {
                b.append(" android:fillType=\"evenOdd\" android:fillColor=\"").append(s.fill).append("\"/>\n");
            } else {
                String[] g = s.fill.split(",");
                b.append(">\n        <aapt:attr name=\"android:fillColor\">\n            <gradient android:type=\"linear\" android:startX=\"")
                    .append(g[0]).append("\" android:startY=\"").append(g[1]).append("\" android:endX=\"").append(g[2])
                    .append("\" android:endY=\"").append(g[3]).append("\" android:startColor=\"").append(g[4])
                    .append("\" android:endColor=\"").append(g[5]).append("\"/>\n        </aapt:attr>\n    </path>\n");
            }
            if (s.zoom != 1) b.append("    </group>\n");
        }
        return b.append("</vector>\n").toString();
    }

    static String css(String argb) {
        return argb.length() == 9 ? "#" + argb.substring(3) + argb.substring(1, 3) : argb;
    }
    static int gradients = 0;
    static String svg(List<Shape> shapes) {
        StringBuilder b = new StringBuilder("<svg width=\"150\" height=\"150\" viewBox=\"0 0 96 96\">");
        for (Shape s : shapes) {
            b.append("<g transform=\"translate(48 88) scale(" + s.zoom + ") translate(-48 -88)\">");
            if (s.stroke != null) {
                b.append("<path d=\"" + s.path + "\" fill=\"none\" stroke=\"" + css(s.stroke) + "\" stroke-width=\"" + s.width
                    + "\" stroke-linecap=\"round\" stroke-linejoin=\"round\"/>");
            } else if (s.fill.startsWith("#")) {
                b.append("<path d=\"" + s.path + "\" fill-rule=\"evenodd\" fill=\"" + css(s.fill) + "\"/>");
            } else {
                String[] g = s.fill.split(",");
                String id = "g" + gradients++;
                b.append("<linearGradient id=\"" + id + "\" gradientUnits=\"userSpaceOnUse\" x1=\"" + g[0] + "\" y1=\"" + g[1]
                    + "\" x2=\"" + g[2] + "\" y2=\"" + g[3] + "\"><stop stop-color=\"" + g[4] + "\"/><stop offset=\"1\" stop-color=\""
                    + g[5] + "\"/></linearGradient><path d=\"" + s.path + "\" fill=\"url(#" + id + ")\"/>");
            }
            b.append("</g>");
        }
        return b.append("</svg>").toString();
    }

    static String placed(String name, double x, double y, double size) {
        return svg(ICONS.get(name)).replace("width=\"150\" height=\"150\"",
            "x=\"" + n(x) + "\" y=\"" + n(y) + "\" width=\"" + n(size) + "\" height=\"" + n(size) + "\"");
    }
    static final String BACKGROUND = "<linearGradient id=\"bg\" x1=\"0\" y1=\"0\" x2=\"1\" y2=\"1\">"
        + "<stop stop-color=\"#18BCF2\"/><stop offset=\"1\" stop-color=\"#075E93\"/></linearGradient>";

    static String page(int w, int h, String body) {
        return "<body style=\"margin:0;background:transparent\"><svg xmlns=\"http://www.w3.org/2000/svg\" style=\"display:block\" width=\"" + w
            + "\" height=\"" + h + "\" viewBox=\"0 0 " + w + " " + h + "\">" + BACKGROUND + body + "</svg>";
    }
    static String appIcon() {
        return page(512, 512, "<rect width=\"512\" height=\"512\" rx=\"116\" fill=\"url(#bg)\"/>" + placed("ic_logo", 92, 84, 328));
    }
    static String banner() {
        String font = " font-family=\"Segoe UI, Roboto, sans-serif\" ";
        StringBuilder b = new StringBuilder("<linearGradient id=\"night\" x1=\"0\" y1=\"0\" x2=\"1\" y2=\"1\"><stop stop-color=\"#0B2A40\"/>"
            + "<stop offset=\"1\" stop-color=\"#0A6A9E\"/></linearGradient><rect width=\"1280\" height=\"640\" fill=\"url(#night)\"/>");
        // Faint tiles behind the text.
        for (int i = 0; i < 6; i++) for (int k = 0; k < 5; k++)
            b.append("<rect x=\"" + (-40 + i * 136) + "\" y=\"" + (-20 + k * 136) + "\" width=\"120\" height=\"120\" rx=\"26\" fill=\"#fff\" opacity=\""
                + ((i * 7 + k * 5) % 4 == 0 ? ".05" : ".02") + "\"/>");
        b.append("<rect x=\"88\" y=\"112\" width=\"148\" height=\"148\" rx=\"34\" fill=\"url(#bg)\"/>").append(placed("ic_logo", 114, 136, 96));
        b.append("<text x=\"84\" y=\"372\" fill=\"#fff\" font-size=\"104\" font-weight=\"700\" letter-spacing=\"-2\"" + font + "><tspan fill=\"#35C5F7\">HA</tspan>tiles</text>");
        b.append("<text x=\"90\" y=\"436\" fill=\"#CDEBFA\" font-size=\"33\"" + font + ">Home screen widgets for your</text>");
        b.append("<text x=\"90\" y=\"480\" fill=\"#CDEBFA\" font-size=\"33\"" + font + ">garage, doors, locks and lights</text>");
        b.append("<text x=\"90\" y=\"540\" fill=\"#7CC4E6\" font-size=\"23\"" + font + ">Android · Android Auto · Works with Home Assistant</text>");
        String[][] tiles = {
            {"ic_garage_closed", "#2B6B4D", "Garage", "Closed"}, {"ic_gate_open", "#A0522A", "Barn", "Open"}, {"ic_door_open", "#A0522A", "Entrance", "Open"},
            {"ic_smartlock_closed", "#2B6B4D", "Front lock", "Locked"}, {"ic_padlock_open", "#A0522A", "Storage", "Unlocked"}, {"ic_light_open", "#80691F", "Living room", "On"},
            {"ic_switch_open", "#80691F", "Pump", "On"}, {"ic_garage_moving", "#2A6296", "Workshop", "Opening…"}, {"ic_light_closed", "#4A5A69", "Porch", "Off"}};
        b.append("<rect x=\"728\" y=\"40\" width=\"480\" height=\"560\" rx=\"44\" fill=\"#F7FAFC\"/>");
        for (int i = 0; i < 9; i++) {
            double x = 754 + (i % 3) * 148, y = 62 + (i / 3) * 178;
            b.append("<rect x=\"" + n(x + 5) + "\" y=\"" + n(y) + "\" width=\"122\" height=\"122\" rx=\"28\" fill=\"" + tiles[i][1] + "\"/>")
                .append(placed(tiles[i][0], x + 17, y + 12, 98));
            String t = "<text text-anchor=\"middle\" x=\"" + n(x + 66) + "\"" + font;
            b.append(t + "y=\"" + n(y + 143) + "\" fill=\"#1B2530\" font-size=\"18\" font-weight=\"600\">" + tiles[i][2] + "</text>");
            b.append(t + "y=\"" + n(y + 162) + "\" fill=\"#52616F\" font-size=\"15\">" + tiles[i][3] + "</text>");
        }
        return page(1280, 640, b.toString());
    }

    /** Every icon in its off and on states, for the README. */
    static String gallery() {
        String[][] names = {
            {"garage", "Garage door"}, {"garage_modern", "Modern garage"}, {"gate", "Swing garage"}, {"gate_modern", "Modern swing garage"},
            {"gate_single", "Single-leaf garage"}, {"door", "Door"}, {"door_wood", "Wooden door"}, {"smartlock", "Smart lock"}, {"padlock", "Padlock"},
            {"shield", "Alarm"}, {"alarm_panel", "Alarm keypad"}, {"siren", "Siren"},
            {"light", "Light"}, {"switch", "Switch"}, {"computer", "Computer"}, {"tv", "Television"}};
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < names.length; i++) {
            // The last row is centred when it is not full.
            int inRow = Math.min(4, names.length - i / 4 * 4);
            double x = 10 + (i % 4 + (4 - inRow) / 2.0) * 316, y = 10 + (i / 4) * 196;
            b.append("<rect x=\"" + n(x) + "\" y=\"" + n(y) + "\" width=\"304\" height=\"184\" rx=\"26\" fill=\"#E9F2F8\"/>");
            b.append(placed("ic_" + names[i][0] + "_closed", x + 24, y + 16, 118)).append(placed("ic_" + names[i][0] + "_open", x + 162, y + 16, 118));
            b.append("<text text-anchor=\"middle\" x=\"" + n(x + 152) + "\" y=\"" + n(y + 166) + "\" fill=\"#1B2530\" font-size=\"20\" font-weight=\"600\""
                + " font-family=\"Segoe UI, Roboto, sans-serif\">" + names[i][1] + "</text>");
        }
        return page(1272, 796, b.toString());
    }

    public static void main(String[] args) throws Exception {
        draw();
        Path out = Path.of(args[0]);
        Files.createDirectories(out);
        for (var e : ICONS.entrySet()) Files.writeString(out.resolve(e.getKey() + ".xml"), android(e.getValue()));
        if (args.length > 1) {
            StringBuilder b = new StringBuilder("<body style='margin:16px;background:#1d2733;color:#fff;font:14px sans-serif;"
                + "display:grid;grid-template-columns:repeat(6,1fr);gap:14px;text-align:center'>");
            for (var e : ICONS.entrySet()) b.append("<div>" + svg(e.getValue()) + "<br>" + e.getKey().substring(3) + "</div>");
            Path dir = Path.of(args[1]);
            Files.createDirectories(dir);
            Files.writeString(dir.resolve("preview.html"), b);
            Files.writeString(dir.resolve("icon.html"), appIcon());
            Files.writeString(dir.resolve("banner.html"), banner());
            Files.writeString(dir.resolve("icons.html"), gallery());
        }
    }
}
