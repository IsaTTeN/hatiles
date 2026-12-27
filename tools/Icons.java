import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;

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
        fill("M30,66V47a18,18 0 0 1 11,-16.6a2.4,2.4 0 0 1 2,4.3a13.4,13.4 0 0 0 -8,12.3v19a2.5,2.5 0 0 1 -5,0z", "#80FFFFFF");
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
                fill("M48,24L69,43.5h-6V62a2,2 0 0 1 -2,2H35a2,2 0 0 1 -2,-2V43.5h-6z", white);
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

    // --- Outside and windows ---------------------------------------------

    /** Sky, hills and sun, as seen through a window. */
    static void view(double x, double y, double w, double h) {
        fill(rect(x, y, w, h, 1), down(y, y + h, "#64C3FF", "#D6F1FF"));
        fill(circle(x + w * .74, y + h * .28, h * .11), "#FFD54F");
        fill("M" + n(x) + "," + n(y + h * .72) + "Q" + n(x + w * .28) + "," + n(y + h * .5) + " " + n(x + w * .58) + "," + n(y + h * .74)
            + "T" + n(x + w) + "," + n(y + h * .68) + "V" + n(y + h) + "H" + n(x) + "z", down(y + h * .5, y + h, "#8BD17C", "#3E9B4F"));
    }
    /** Roller shutter whose slats reach down to the given height. */
    static void shutter(double bottom) {
        fill(rect(10, 6, 76, 82, 4), down(6, 88, "#FFFFFF", "#CBD5DC"));
        view(17, 20, 62, 61);
        fill(rect(46.5, 20, 3, 61, 0), "#ECEFF1");
        if (bottom > 20) fill(rect(17, 20, 62, bottom - 20, 0), down(20, bottom, "#A9BAC5", "#78909C"));
        for (double y = 26; y < bottom; y += 6.1) fill(rect(17, y, 62, 1.1, 0), "#546E7A");
        fill(rect(17, bottom - 2, 62, 3, 1), "#37474F");
        fill(rect(7, 5, 82, 15, 4), down(5, 20, "#607D8B", "#37474F"));
        fill(rect(6, 84, 84, 5, 2), "#90A4AE");
    }
    /** Awning over a terrace door, with its cloth reaching down to the given height. */
    static void awning(double bottom) {
        fill(rect(12, 10, 72, 78, 2), down(10, 88, "#FFF3E0", "#EAD2B0"));
        fill(rect(27, 34, 42, 54, 2), "#6D4C41");
        fill(rect(30, 37, 36, 51, 0), down(37, 88, "#B3E5FC", "#4FA8D8"));
        fill(rect(46.8, 37, 2.4, 51, 0), "#6D4C41");
        double out = (bottom - 18) * .22, left = 10 - out, w = 76 + 2 * out;
        for (int i = 0; i < 8; i++) {
            double a = 10 + 9.5 * i, b = left + w / 8 * i, c = b + w / 8;
            fill("M" + n(a) + ",16h9.5L" + n(c) + "," + n(bottom) + "a" + n(w / 16) + "," + n(w / 16) + " 0 0 1 " + n(-w / 8) + ",0z", i % 2 == 0 ? "#FF7043" : "#FFFFFF");
        }
        fill(rect(6, 8, 84, 10, 4), down(8, 18, "#607D8B", "#37474F"));
    }
    /** Window with its two sashes closed, or each `w` wide on screen when swung open. */
    static void window(double w) {
        fill(rect(12, 8, 72, 76, 4), down(8, 84, "#FFFFFF", "#CBD5DC"));
        view(18, 14, 60, 64);
        if (w == 0) {
            for (double x : new double[]{18, 48.5}) {
                line(rect(x + 2, 16, 25.5, 60, 1), "#F5F7FA", 4.5);
                line("M" + n(x + 7) + ",44l9,-20M" + n(x + 11) + ",50l5,-11", "#99FFFFFF", 2.4);
            }
            fill(rect(46.6, 14, 2.8, 64, 0), "#90A4AE");
            fill(rect(50.5, 41, 3, 11, 1.5), "#546E7A");
        } else for (int side = 0; side < 2; side++) {
            double hinge = side == 0 ? 18 : 78, edge = hinge + (side == 0 ? -1 : 1) * w;
            String sash = "M" + n(hinge) + ",14L" + n(edge) + ",8V86L" + n(hinge) + ",78z";
            fill(sash, "#CCB3E5FC");
            line(sash, "#ECEFF1", 3.6);
        }
        fill(rect(7, 83, 82, 6, 2.5), "#90A4AE");
    }
    /** Sliding garden gate, with `w` of it across the way. */
    static void gardenGate(double w) {
        fill(rect(3, 12, 90, 76, 6), down(12, 70, "#8ED6FF", "#E4F6FF"));
        fill(circle(76, 32, 13), "#66BB6A");
        fill(circle(67, 38, 9), "#4CAF50");
        fill(rect(74, 40, 4, 24, 0), "#795548");
        fill("M3,60h90v22a6,6 0 0 1 -6,6h-78a6,6 0 0 1 -6,-6z", down(60, 88, "#81C784", "#43A047"));
        fill("M41,60h14L74,88H22z", down(60, 88, "#ECE3D4", "#CDBFA8"));
        if (w > 0) {
            fill(rect(14, 36, w, 5, 1), "#37474F");
            fill(rect(14, 78, w, 6, 1), "#37474F");
            for (double x = 17; x < 14 + w - 2; x += 7.5) fill(rect(x, 34, 3, 48, 1), down(34, 82, "#607D8B", "#37474F"));
        }
        for (double x : new double[]{4, 80}) {
            fill(rect(x, 28, 12, 60, 2), down(28, 88, "#FFF8EC", "#D9C6A6"));
            fill(rect(x - 1.5, 24, 15, 6, 2), "#A1887F");
        }
    }

    // --- Watching --------------------------------------------------------

    static void camera(boolean on) {
        if (on) for (int k = 0; k < 3; k++)
            line("M" + n(24 - k * 6) + "," + n(62 + k * 6) + "a" + n(16 + k * 8) + "," + n(16 + k * 8) + " 0 0 0 " + n(12 + k * 4) + "," + n(10 + k * 6), "#4FC3F7", 3);
        fill(rect(78, 18, 10, 44, 4), down(18, 62, "#CFD8DC", "#90A4AE"));
        fill("M56,42h26v10h-20z", "#78909C");
        fill("M20,28L62,12a7,7 0 0 1 9,4l7,17a7,7 0 0 1 -4,9L34,58a7,7 0 0 1 -9,-4L16,37a7,7 0 0 1 4,-9z", down(12, 58, "#FFFFFF", "#B8C6D0"));
        fill(circle(27, 45, 13.5), down(31, 59, "#455A64", "#1C262C"));
        fill(circle(27, 45, 8), on ? down(37, 53, "#4FC3F7", "#01579B") : "#546E7A");
        fill(circle(24, 42, 2.4), on ? "#FFFFFF" : "#90A4AE");
        fill(circle(62, 24, 3), on ? "#FF5252" : "#90A4AE");
    }
    static void motion(boolean on) {
        fill(rect(6, 8, 30, 46, 8), down(8, 54, "#FFFFFF", "#C3CFD8"));
        fill(rect(11, 25, 20, 23, 9), on ? down(25, 48, "#FFCC80", "#FB8C00") : down(25, 48, "#B0BEC5", "#78909C"));
        fill(circle(21, 16.5, 2.8), on ? "#FF5252" : "#90A4AE");
        if (on) for (int k = 0; k < 2; k++) line("M" + n(41 + k * 7) + "," + n(20 - k * 5) + "a" + n(20 + k * 8) + "," + n(20 + k * 8) + " 0 0 1 0," + n(24 + k * 10), "#FFA726", 3.4);
        String body = on ? "#29B6F6" : "#90A4AE";
        fill(circle(70, 30, 8), body);
        line("M68,43L65,63", body, 11);
        line("M68,44l12,9l8,-3M65,46l-9,9l1,9", body, 5);
        line("M66,63l10,10l2,14M64,64l-4,12l-10,9", body, 6.4);
    }

    // --- Household appliances --------------------------------------------

    static final String WHITE = down(5, 90, "#FFFFFF", "#C9D4DC"), STEEL = down(5, 90, "#90A4AE", "#455A64");

    static void clothes(double cy) {
        fill("M33," + n(cy + 6) + "q6,-12 15,-6t16,1q1,9 -8,13t-17,0q-6,-3 -6,-8z", "#FF8A65");
        fill("M37," + n(cy + 9) + "q8,-7 13,0t9,5q-6,6 -13,5t-9,-10z", "#FFD54F");
    }
    static void drum(boolean dryer, boolean on) {
        fill(rect(20, 87, 8, 5, 1), "#546E7A");
        fill(rect(68, 87, 8, 5, 1), "#546E7A");
        fill(rect(14, 5, 68, 84, 6), dryer ? STEEL : WHITE);
        fill(rect(14, 23, 68, 1.4, 0), dryer ? "#37474F" : "#B0BEC5");
        fill(rect(21, 10, 24, 8, 2), on ? "#263238" : "#90A4AE");
        if (on) line("M25,14h9M38,14h3", dryer ? "#FFB74D" : "#4FC3F7", 2.4);
        fill(circle(70, 14, 5), down(9, 19, "#ECEFF1", "#90A4AE"));
        line("M70,11v3", "#37474F", 1.6);
        fill(circle(48, 56, 27), dryer ? down(29, 83, "#CFD8DC", "#78909C") : down(29, 83, "#90A4AE", "#546E7A"));
        fill(circle(48, 56, 21), on && dryer ? down(35, 77, "#BF360C", "#5D1A05") : down(35, 77, "#37474F", "#1C262C"));
        if (on && !dryer) {
            clothes(50);
            fill("M27.3,59q7,-5 13.5,0t14,0t13.9,0A21,21 0 0 1 27.3,59z", "#CC29B6F6");
            for (double[] b : new double[][]{{38, 67, 2.4}, {47, 71, 1.8}, {57, 66, 2.8}, {53, 46, 2}}) fill(circle(b[0], b[1], b[2]), "#CCFFFFFF");
        } else if (on) {
            clothes(56);
            for (int k = 0; k < 3; k++) line("M" + n(38 + k * 10) + ",52q-4,-4 0,-7t0,-7", "#FFCC80", 2.8);
        }
        fill("M33,50a16,16 0 0 1 9,-10a1.8,1.8 0 0 1 1.3,3.3a12,12 0 0 0 -6.8,7.5a1.8,1.8 0 0 1 -3.5,-.8z", "#59FFFFFF");
    }
    static void dishwasher(boolean on) {
        fill(rect(14, 5, 68, 84, 6), WHITE);
        fill(rect(14, 5, 68, 17, 6), down(5, 22, "#78909C", "#455A64"));
        fill(rect(20, 10, 20, 7, 2), on ? "#1C262C" : "#90A4AE");
        if (on) line("M24,13.5h12", "#4FC3F7", 2.2);
        for (int k = 0; k < 3; k++) fill(circle(58 + k * 8, 13.5, 2.2), on && k == 0 ? "#69F0AE" : "#CFD8DC");
        fill(rect(21, 28, 54, 54, 4), on ? down(28, 82, "#0D47A1", "#0277BD") : down(28, 82, "#607D8B", "#37474F"));
        for (int k = 0; k < 3; k++) {
            fill(circle(33 + k * 15, 57, 10.5), on ? "#FFFFFF" : "#B0BEC5");
            fill(circle(33 + k * 15, 57, 6), on ? "#CFE8F7" : "#90A4AE");
        }
        line("M24,71h48M29,71v-5M41,71v-5M55,71v-5M67,71v-5", on ? "#B0BEC5" : "#78909C", 2.4);
        if (on) {
            line("M31,33l-3,8M41,33l-1,8M55,33l1,8M65,33l3,8", "#81D4FA", 3);
            for (double x : new double[]{29, 40, 52, 64}) fill(circle(x, 76.5, 2), "#B3E5FC");
        } else line("M30,34h36", "#B0BEC5", 3);
    }
    static void snowflake(double x, double y, double r, String color, double width) {
        for (int k = 0; k < 3; k++) {
            double a = Math.toRadians(60 * k + 30), c = Math.cos(a) * r, s = Math.sin(a) * r;
            line("M" + n(x - c) + "," + n(y - s) + "L" + n(x + c) + "," + n(y + s), color, width);
        }
        fill(circle(x, y, r * .3), color);
    }
    static void fridge(boolean on) {
        fill(rect(28, 86, 8, 6, 1), "#455A64");
        fill(rect(60, 86, 8, 6, 1), "#455A64");
        fill(rect(20, 4, 56, 84, 7), on ? down(4, 88, "#F5F9FC", "#A9BCC8") : down(4, 88, "#B0BEC5", "#78909C"));
        fill(rect(20, 35, 56, 2.2, 0), "#607D8B");
        fill(rect(26, 16, 3.6, 13, 1.8), "#546E7A");
        fill(rect(26, 43, 3.6, 22, 1.8), "#546E7A");
        if (on) {
            fill(rect(42, 11, 26, 18, 4), down(11, 29, "#29B6F6", "#01579B"));
            snowflake(55, 20, 6.5, "#FFFFFF", 2);
            fill("M20,37.2h56v0L46,88H27a7,7 0 0 1 -7,-7z", "#26FFFFFF");
        } else fill(rect(42, 11, 26, 18, 4), "#546E7A");
    }
    static void oven(boolean on) {
        fill(rect(10, 7, 76, 82, 6), down(7, 89, "#78909C", "#37474F"));
        fill(rect(10, 7, 76, 20, 6), down(7, 27, "#ECEFF1", "#B0BEC5"));
        for (double x : new double[]{20, 32, 64, 76}) {
            fill(circle(x, 17, 4.2), "#455A64");
            line("M" + n(x) + ",14.8v2", "#ECEFF1", 1.4);
        }
        fill(rect(39, 12.5, 18, 9, 2), on ? "#1C262C" : "#78909C");
        if (on) line("M43,17h10", "#FFAB40", 2.4);
        fill(rect(17, 32, 62, 4.5, 2.2), "#CFD8DC");
        fill(rect(17, 41, 62, 41, 4), on ? down(41, 82, "#E65100", "#FFB300") : down(41, 82, "#263238", "#11181C"));
        if (on) {
            line("M23,46h50", "#FFF176", 2.4);
            fill("M31,67a17,13 0 0 1 34,0z", down(54, 67, "#A1887F", "#5D4037"));
            fill("M36,62a12,8 0 0 1 9,-5", "#33FFFFFF");
        } else fill("M24,41h14l-12,41h-5a4,4 0 0 1 -4,-4v-13z", "#1FFFFFFF");
        line("M21,69.5h54", on ? "#5D4037" : "#546E7A", 2.6);
        line("M21,76h54", on ? "#BF360C" : "#37474F", 1.8);
    }
    static void coffee(boolean on) {
        fill(rect(16, 80, 64, 9, 4), down(80, 89, "#546E7A", "#263238"));
        fill("M22,12h52a6,6 0 0 1 6,6v14a4,4 0 0 1 -4,4H40v45H20a4,4 0 0 1 -4,-4V18a6,6 0 0 1 6,-6z", on ? down(12, 81, "#EF5350", "#A31515") : down(12, 81, "#90A4AE", "#546E7A"));
        fill(rect(52, 34, 16, 8, 2), "#37474F");
        fill(circle(29, 24, 4.5), on ? "#69F0AE" : "#CFD8DC");
        fill(rect(40, 19, 32, 9, 3), "#40FFFFFF");
        if (on) line("M57,43v16M63,43v16", "#6D4C41", 2.6);
        line("M71,61h4a5,5 0 0 1 0,11h-5", "#ECEFF1", 3.4);
        fill("M48,56h24v14a9,9 0 0 1 -9,9h-6a9,9 0 0 1 -9,-9z", down(56, 79, "#FFFFFF", "#CFD8DC"));
        if (on) {
            fill(rect(50, 58, 20, 5, 1), "#6D4C41");
            line("M83,52q-4,-5 0,-9t0,-9", "#B0BEC5", 3);
        }
    }
    static void vacuum(boolean on) {
        if (on) {
            line("M8,28a45,45 0 0 1 20,-19M88,28a45,45 0 0 0 -20,-19", "#4FC3F7", 4);
            for (double[] d : new double[][]{{10, 82, 3}, {18, 90, 2}, {84, 84, 2.6}, {90, 74, 1.8}}) fill(circle(d[0], d[1], d[2]), "#B0A08A");
        }
        line("M20,24l-10,-8M20,24l-13,1M20,24l-3,-13", "#90A4AE", 2.4);
        fill(circle(48, 52, 37), "#33000000");
        fill(circle(48, 50, 37), down(13, 87, "#78909C", "#263238"));
        fill(circle(48, 50, 32), down(18, 82, "#FFFFFF", "#C3CFD8"));
        fill("M17,42a32,32 0 0 1 62,0z", "#455A64");
        fill(circle(48, 36, 10), down(26, 46, "#90A4AE", "#37474F"));
        fill(circle(48, 36, 5), "#1C262C");
        fill(circle(48, 63, 8), on ? "#5529B6F6" : "#33607D8B");
        line("M48,58.5v4M44,60.5a5.5,5.5 0 1 0 8,0", on ? "#0288D1" : "#78909C", 2.2);
    }

    // --- Climate and water -----------------------------------------------

    static void waterHeater(boolean on) {
        line("M36,74v16", "#4FC3F7", 5);
        line("M60,74v16", on ? "#FF5252" : "#90A4AE", 5);
        fill(rect(22, 4, 52, 74, 15), down(4, 78, "#FFFFFF", "#BCCAD4"));
        fill(rect(22, 18, 52, 1.6, 0), "#B0BEC5");
        fill(rect(22, 62, 52, 1.6, 0), "#90A4AE");
        fill("M48,23q15,16 15,25a15,15 0 0 1 -30,0q0,-9 15,-25z", on ? down(23, 63, "#FFB74D", "#E53935") : down(23, 63, "#CFD8DC", "#90A4AE"));
        fill("M50.5,34l-10,13h6l-2,10l11,-14h-6.5z", on ? "#FFF59D" : "#ECEFF1");
        fill(circle(48, 70, 3), on ? "#FF5252" : "#90A4AE");
    }
    static void airConditioner(boolean on) {
        fill(rect(5, 16, 86, 34, 8), down(16, 50, "#FFFFFF", "#C9D4DC"));
        fill(rect(12, 40, 72, 5, 2.5), on ? "#0277BD" : "#78909C");
        fill(rect(64, 23, 18, 9, 2.5), on ? "#1C262C" : "#B0BEC5");
        if (on) {
            line("M68,27.5h10", "#4FC3F7", 2.4);
            for (int k = 0; k < 3; k++) line("M" + n(24 + k * 20) + ",56q-7,7 0,13t0,13", k == 1 ? "#29B6F6" : "#81D4FA", 4.4);
            snowflake(82, 68, 7, "#4FC3F7", 2.2);
        }
        fill(rect(13, 23, 26, 2.6, 1.3), "#CFD8DC");
    }
    static void radiator(boolean on) {
        if (on) for (int k = 0; k < 3; k++) line("M" + n(28 + k * 20) + ",26q-5,-5 0,-10t0,-9", "#FF7043", 4);
        line("M6,80h12M80,80h8v-9", "#78909C", 4.5);
        fill(rect(12, 40, 72, 7, 2), on ? "#D84315" : "#90A4AE");
        fill(rect(12, 74, 72, 7, 2), on ? "#BF360C" : "#78909C");
        for (int k = 0; k < 6; k++) {
            double x = 13 + k * 12;
            fill(rect(x, 32, 10, 56, 5), on ? down(32, 88, "#FFB74D", "#E64A19") : down(32, 88, "#FFFFFF", "#B0BEC5"));
            fill(rect(x + 2.2, 37, 2, 44, 1), "#80FFFFFF");
        }
        fill(circle(88, 68, 5), on ? "#FF5252" : "#CFD8DC");
    }
    static void fan(boolean on) {
        fill(rect(45, 66, 6, 20, 0), "#78909C");
        fill(rect(28, 84, 40, 6, 3), down(84, 90, "#78909C", "#455A64"));
        fill(circle(48, 39, 34), on ? "#3329B6F6" : "#2690A4AE");
        for (int k = 0; k < 3; k++) {
            double a = Math.toRadians(120 * k + (on ? 20 : -90)), b = a + 1.05;
            fill("M48,39Q" + n(48 + 24 * Math.cos(a - .25)) + "," + n(39 + 24 * Math.sin(a - .25)) + " " + n(48 + 29 * Math.cos(a + .2)) + "," + n(39 + 29 * Math.sin(a + .2))
                + "Q" + n(48 + 30 * Math.cos(b)) + "," + n(39 + 30 * Math.sin(b)) + " 48,39z", on ? "#29B6F6" : "#90A4AE");
        }
        line(circle(48, 39, 33), "#607D8B", 4);
        line(circle(48, 39, 20), "#66607D8B", 1.6);
        fill(circle(48, 39, 6), "#ECEFF1");
        if (on) line("M4,28a46,46 0 0 1 9,-15M92,50a46,46 0 0 1 -9,15", "#4FC3F7", 4);
    }
    static void sprinkler(boolean on) {
        if (on) {
            line("M44,46Q30,20 8,40M46,44Q38,10 22,14M50,44Q58,10 74,14M52,46Q66,20 88,40", "#4FC3F7", 3.6);
            for (double[] d : new double[][]{{8, 50}, {17, 25}, {26, 37}, {70, 37}, {79, 25}, {88, 50}, {48, 14}})
                fill("M" + n(d[0]) + "," + n(d[1] - 4) + "q4,5 4,8a4,4 0 0 1 -8,0q0,-3 4,-8z", "#29B6F6");
        }
        fill(rect(43, 54, 10, 26, 2), down(54, 80, "#78909C", "#455A64"));
        fill("M38,44h20l-3,11H41z", down(44, 55, "#546E7A", "#263238"));
        fill("M4,90q0,-14 8,-18q0,8 5,10q0,-10 9,-15q-1,10 6,14q2,-9 9,-12q-1,8 4,11q4,-8 9,-11q0,8 6,12q3,-9 10,-14q0,9 6,14q3,-6 9,-9q2,9 7,18z",
            on ? down(66, 90, "#81C784", "#2E7D32") : down(66, 90, "#B8C47A", "#7F8A45"));
    }

    // --- Sound and games -------------------------------------------------

    static void notes(double x, double y, double k, String color) {
        line("M" + n(x) + "," + n(y) + "v" + n(-14 * k) + "l" + n(11 * k) + "," + n(-3 * k) + "v" + n(14 * k), color, 2.8 * k);
        fill(circle(x - 2.6 * k, y, 3.8 * k), color);
        fill(circle(x + 8.4 * k, y - 3 * k, 3.8 * k), color);
    }
    static void speakers(boolean on) {
        for (int side = 0; side < 2; side++) {
            double x = side == 0 ? 10 : 56, c = x + 15;
            fill(rect(x, 22, 30, 67, 5), down(22, 89, "#546E7A", "#1C262C"));
            fill(circle(c, 37, 7.5), "#90A4AE");
            fill(circle(c, 37, 4), on ? "#FFCA28" : "#37474F");
            fill(circle(c, 66, 13), "#90A4AE");
            fill(circle(c, 66, 9.5), on ? down(56, 76, "#FFB74D", "#F4511E") : down(56, 76, "#546E7A", "#37474F"));
            fill(circle(c, 66, 3.6), on ? "#FFF3C4" : "#78909C");
        }
        if (on) {
            notes(24, 15, .8, "#7E57C2");
            notes(68, 15, .8, "#29B6F6");
            line("M45,58q3,8 0,16M51,58q-3,8 0,16", "#FFB74D", 2.4);
        }
    }
    static void soundbar(boolean on) {
        fill(rect(4, 56, 88, 21, 9), down(56, 77, "#607D8B", "#1C262C"));
        fill(rect(10, 60, 62, 13, 5), "#263238");
        for (int i = 0; i < 14; i++) for (int j = 0; j < 2; j++) fill(circle(15 + i * 4, 64 + j * 5, 1.1), "#78909C");
        fill(circle(81, 66.5, 4), on ? "#69F0AE" : "#78909C");
        fill(rect(16, 77, 10, 5, 1), "#37474F");
        fill(rect(70, 77, 10, 5, 1), "#37474F");
        double[] bars = {12, 24, 34, 20, 38, 28, 16, 30, 14};
        for (int k = 0; k < bars.length; k++) {
            double h = on ? bars[k] : 4;
            fill(rect(10 + k * 8.8, 50 - h, 5.6, h, 2), on ? down(12, 50, "#7E57C2", "#29B6F6") : "#90A4AE");
        }
    }
    static void console(boolean on) {
        fill("M27,24h42a21,21 0 0 1 20,16l5,28a11,11 0 0 1 -20,8l-9,-13H31l-9,13a11,11 0 0 1 -20,-8l5,-28a21,21 0 0 1 20,-16z",
            on ? down(24, 82, "#5C6BC0", "#283593") : down(24, 82, "#B0BEC5", "#607D8B"));
        fill("M27,24h42a21,21 0 0 1 17,9q-18,-5 -38,-5t-38,5a21,21 0 0 1 17,-9z", "#33FFFFFF");
        fill(rect(22, 34, 7, 21, 2), "#FFFFFF");
        fill(rect(15, 41, 21, 7, 2), "#FFFFFF");
        String[] colors = {"#FFCA28", "#EF5350", "#66BB6A", "#29B6F6"};
        double[][] at = {{70, 35}, {79.5, 44.5}, {70, 54}, {60.5, 44.5}};
        for (int k = 0; k < 4; k++) fill(circle(at[k][0], at[k][1], 4.4), on ? colors[k] : "#ECEFF1");
        fill(rect(42, 41, 12, 5, 2.5), on ? "#69F0AE" : "#78909C");
    }
    static void projector(boolean on) {
        if (on) {
            fill("M34,54L2,20V88z", across(2, 34, "#1AFFF176", "#CCFFF176"));
            fill(circle(33, 54, 17), "#4DFFF176");
        }
        fill(rect(34, 74, 8, 9, 2), "#455A64");
        fill(rect(74, 74, 8, 9, 2), "#455A64");
        fill(rect(24, 32, 66, 44, 8), down(32, 76, "#FFFFFF", "#B8C6D0"));
        fill(circle(42, 54, 15), down(39, 69, "#607D8B", "#263238"));
        fill(circle(42, 54, 10), on ? down(44, 64, "#FFFDE7", "#FFCA28") : down(44, 64, "#455A64", "#1C262C"));
        fill(circle(38.5, 50, 2.6), "#99FFFFFF");
        for (int k = 0; k < 4; k++) fill(rect(66, 46 + k * 5.5, 17, 2.4, 1.2), "#90A4AE");
        fill(circle(81, 39, 2.6), on ? "#69F0AE" : "#90A4AE");
    }

    // --- Lamps and power -------------------------------------------------

    static void floorLamp(boolean on) {
        if (on) fill("M30,36L10,88H86L66,36z", down(36, 88, "#99FFE082", "#00FFE082"));
        fill(rect(46.2, 34, 3.6, 50, 0), down(34, 84, "#90A4AE", "#455A64"));
        fill(rect(31, 83, 34, 6, 3), down(83, 89, "#607D8B", "#37474F"));
        fill("M35,6h26L73,36H23z", on ? down(6, 36, "#FFF59D", "#FFB300") : down(6, 36, "#CFD8DC", "#90A4AE"));
        fill("M35,6h8L34,36H23z", "#40FFFFFF");
        line("M57,37v9", "#90A4AE", 1.6);
        fill(circle(57, 47.5, 2.2), on ? "#FFB300" : "#78909C");
    }
    static void ledStrip(boolean on) {
        String path = "M8,22H70a14,14 0 0 1 0,28H26a14,14 0 0 0 0,28H88";
        String[] colors = {"#FF5252", "#FF9800", "#FFEB3B", "#66BB6A", "#26C6DA", "#448AFF", "#7E57C2", "#EC407A"};
        if (on) line(path, "#40B388FF", 23);
        line(path, "#37474F", 14);
        double[][] at = {{14, 22}, {29, 22}, {44, 22}, {59, 22}, {74, 22.8}, {82, 36}, {72, 50}, {57, 50}, {42, 50}, {27, 50}, {14.5, 59}, {17, 73}, {31, 78}, {46, 78}, {61, 78}, {76, 78}};
        for (int k = 0; k < at.length; k++) {
            if (on) fill(circle(at[k][0], at[k][1], 6), "#66" + colors[k / 2].substring(1));
            fill(circle(at[k][0], at[k][1], 3.6), on ? colors[k / 2] : "#90A4AE");
        }
    }
    static void plug(boolean on) {
        fill(rect(9, 11, 78, 78, 13), "#33000000");
        fill(rect(9, 8, 78, 78, 13), down(8, 86, "#FFFFFF", "#CBD5DC"));
        fill(circle(48, 47, 31), on ? down(16, 78, "#69F0AE", "#00A65A") : down(16, 78, "#B0BEC5", "#78909C"));
        fill(circle(48, 47, 26), down(21, 73, "#CFD8DC", "#F5F7FA"));
        fill(circle(37, 47, 4.6), "#37474F");
        fill(circle(59, 47, 4.6), "#37474F");
        fill(rect(45, 21, 6, 6, 1), "#78909C");
        fill(rect(45, 67, 6, 6, 1), "#78909C");
        if (on) fill("M50,35l-9,14h6l-2,11l10,-15h-6z", "#FFB300");
    }
    static void carCharger(boolean on) {
        fill(rect(6, 87, 84, 4, 2), "#90A4AE");
        fill(rect(10, 8, 36, 80, 7), down(8, 88, "#FFFFFF", "#B8C6D0"));
        fill(rect(16, 15, 24, 25, 4), on ? down(15, 40, "#1B5E20", "#00A65A") : down(15, 40, "#607D8B", "#37474F"));
        fill("M30,18l-8,11h5l-2,8l9,-12h-5z", on ? "#FFEE58" : "#B0BEC5");
        fill(rect(16, 47, 24, 4, 2), on ? "#69F0AE" : "#B0BEC5");
        fill(rect(16, 54, 24, 4, 2), on ? "#69F0AE" : "#B0BEC5");
        fill(rect(16, 61, 24, 4, 2), "#CFD8DC");
        line("M46,72h10a8,8 0 0 0 8,-8V48", "#37474F", 5);
        fill("M53,24h22v14a11,11 0 0 1 -22,0z", down(24, 49, "#546E7A", "#263238"));
        fill(rect(56, 13, 4.5, 12, 1), "#90A4AE");
        fill(rect(67.5, 13, 4.5, 12, 1), "#90A4AE");
        if (on) line("M82,20q5,10 0,20M88,14q8,16 0,32", "#69F0AE", 3.4);
    }

    /** The off and on drawings of something that is switched. */
    static void pair(String name, Consumer<Boolean> drawing) {
        icon("ic_" + name + "_closed"); drawing.accept(false);
        icon("ic_" + name + "_open"); drawing.accept(true);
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
        double[] slats = {81, 52, 24}, cloth = {22, 34, 48}, sash = {0, 9, 15}, way = {68, 36, 8};
        String[] ways = {"closed", "moving", "open"};
        for (int k = 0; k < 3; k++) {
            icon("ic_shutter_" + ways[k]); shutter(slats[k]);
            icon("ic_awning_" + ways[k]); awning(cloth[k]);
            icon("ic_window_" + ways[k]); window(sash[k]);
            icon("ic_garden_gate_" + ways[k]); gardenGate(way[k]);
        }
        pair("camera", Icons::camera); pair("motion", Icons::motion);
        pair("washer", on -> drum(false, on)); pair("dryer", on -> drum(true, on)); pair("dishwasher", Icons::dishwasher);
        pair("fridge", Icons::fridge); pair("oven", Icons::oven); pair("coffee", Icons::coffee); pair("vacuum", Icons::vacuum);
        pair("water_heater", Icons::waterHeater); pair("air_conditioner", Icons::airConditioner); pair("radiator", Icons::radiator);
        pair("fan", Icons::fan); pair("sprinkler", Icons::sprinkler);
        pair("speakers", Icons::speakers); pair("soundbar", Icons::soundbar); pair("console", Icons::console); pair("projector", Icons::projector);
        pair("floor_lamp", Icons::floorLamp); pair("led_strip", Icons::ledStrip); pair("plug", Icons::plug); pair("car_charger", Icons::carCharger);
        icon("ic_light_closed"); bulb(false);
        icon("ic_light_open"); bulb(true);
        icon("ic_switch_closed"); toggle(false);
        icon("ic_switch_open"); toggle(true);
        icon("ic_computer_closed"); computer(false);
        icon("ic_computer_open"); computer(true);
        icon("ic_home_assistant_closed"); homeAssistant("#29B6F6", "#0288D1", "M36,55l8,8l16,-16");
        icon("ic_home_assistant_open"); homeAssistant("#FFA726", "#EF6C00", "M48,67V44M38,53l10,-10l10,10");
        icon("ic_home_assistant_moving"); homeAssistant("#90A4AE", "#607D8B", "");
        icon("ic_tv_closed"); television(false);
        icon("ic_tv_open"); television(true);
    }

    // --- Home Assistant ---------------------------------------------------

    /** Stands in for the logo of Home Assistant, which is a trademark, on phones without its app. */
    static void homeAssistant(String top, String bottom, String mark) {
        fill(rect(2, 2, 92, 92, 22), down(2, 94, top, bottom));
        fill("M44.5,18.5a5,5 0 0 1 7,0L76,42.5a6,6 0 0 1 2,4.5V71a6,6 0 0 1 -6,6H24a6,6 0 0 1 -6,-6V47a6,6 0 0 1 2,-4.5z", "#FFFFFF");
        if (!mark.isEmpty()) line(mark, bottom, 6);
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
                    + "\" x2=\"" + g[2] + "\" y2=\"" + g[3] + "\"><stop stop-color=\"" + css(g[4]) + "\"/><stop offset=\"1\" stop-color=\""
                    + css(g[5]) + "\"/></linearGradient><path d=\"" + s.path + "\" fill=\"url(#" + id + ")\"/>");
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
            {"garage", "Garage door"}, {"garage_modern", "Modern garage"}, {"gate", "Swing garage"}, {"gate_modern", "Modern swing"},
            {"gate_single", "Single leaf"}, {"garden_gate", "Garden gate"}, {"door", "Door"}, {"door_wood", "Wooden door"},
            {"window", "Window"}, {"shutter", "Shutter"}, {"awning", "Awning"}, {"smartlock", "Smart lock"},
            {"padlock", "Padlock"}, {"shield", "Alarm"}, {"alarm_panel", "Alarm keypad"}, {"siren", "Siren"}, {"camera", "Camera"}, {"motion", "Motion"},
            {"washer", "Washing machine"}, {"dryer", "Dryer"}, {"dishwasher", "Dishwasher"}, {"fridge", "Fridge"}, {"oven", "Oven"}, {"coffee", "Coffee maker"},
            {"vacuum", "Robot vacuum"}, {"water_heater", "Water heater"}, {"air_conditioner", "Air conditioner"}, {"radiator", "Radiator"}, {"fan", "Fan"}, {"sprinkler", "Irrigation"},
            {"tv", "Television"}, {"speakers", "Speakers"}, {"soundbar", "Sound bar"}, {"console", "Game console"}, {"projector", "Projector"}, {"computer", "Computer"}, {"home_assistant", "Home Assistant"},
            {"light", "Light"}, {"floor_lamp", "Floor lamp"}, {"led_strip", "LED strip"}, {"switch", "Switch"}, {"plug", "Plug"}, {"car_charger", "Car charger"}};

        StringBuilder b = new StringBuilder();
        for (int i = 0; i < names.length; i++) {
            double x = 10 + i % 6 * 211, y = 10 + i / 6 * 142;
            b.append("<rect x=\"" + n(x) + "\" y=\"" + n(y) + "\" width=\"201\" height=\"132\" rx=\"20\" fill=\"#E9F2F8\"/>");
            b.append(placed("ic_" + names[i][0] + "_closed", x + 14, y + 12, 82)).append(placed("ic_" + names[i][0] + "_open", x + 105, y + 12, 82));
            b.append("<text text-anchor=\"middle\" x=\"" + n(x + 100.5) + "\" y=\"" + n(y + 119) + "\" fill=\"#1B2530\" font-size=\"16\" font-weight=\"600\""
                + " font-family=\"Segoe UI, Roboto, sans-serif\">" + names[i][1] + "</text>");
        }
        return page(1276, 1146, b.toString());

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
