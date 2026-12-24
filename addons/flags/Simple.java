import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

/** Flat 8x8 flags: only the main colours, no emblems or shading. Args: source out sheet */
public class Simple {
    static int dist(int a, int b) {
        int r = (a >> 16 & 255) - (b >> 16 & 255), g = (a >> 8 & 255) - (b >> 8 & 255), c = (a & 255) - (b & 255);
        return r * r + g * g + c * c;
    }

    static BufferedImage flat(BufferedImage in) {
        Map<Integer, Integer> count = new HashMap<>();
        int total = 0;
        for (int y = 1; y < in.getHeight() - 1; y++)
            for (int x = 1; x < in.getWidth() - 1; x++) {
                int p = in.getRGB(x, y);
                if ((p >>> 24) < 128) continue;
                count.merge(p & 0xffffff, 1, Integer::sum);
                total++;
            }
        List<Integer> order = new ArrayList<>(count.keySet());
        order.sort((a, b) -> count.get(b) - count.get(a));
        List<int[]> groups = new ArrayList<>(); // colour, pixels
        for (int c : order) {
            int[] near = null;
            for (int[] g : groups) if (dist(g[0], c) < 70 * 70) { near = g; break; }
            if (near == null) groups.add(new int[] {c, count.get(c)});
            else near[1] += count.get(c);
        }
        int all = total;
        List<Integer> keep = new ArrayList<>();
        groups.sort((a, b) -> b[1] - a[1]);
        for (int[] g : groups) if (g[1] >= all * 0.07 && keep.size() < 4) keep.add(g[0]);
        BufferedImage out = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
        for (int cy = 0; cy < 8; cy++)
            for (int cx = 0; cx < 8; cx++) {
                int[] votes = new int[keep.size()];
                for (int y = cy * in.getHeight() / 8; y < Math.max((cy + 1) * in.getHeight() / 8, cy * in.getHeight() / 8 + 1); y++)
                    for (int x = cx * in.getWidth() / 8; x < Math.max((cx + 1) * in.getWidth() / 8, cx * in.getWidth() / 8 + 1); x++) {
                        int p = in.getRGB(x, y) & 0xffffff, best = 0;
                        for (int i = 1; i < keep.size(); i++) if (dist(keep.get(i), p) < dist(keep.get(best), p)) best = i;
                        votes[best]++;
                    }
                int win = 0;
                for (int i = 1; i < votes.length; i++) if (votes[i] > votes[win]) win = i;
                out.setRGB(cx, cy, 0xff000000 | keep.get(win));
            }
        return out;
    }

    static BufferedImage art(String rows, int... colours) {
        BufferedImage out = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
        String[] r = rows.split(" ");
        for (int y = 0; y < 8; y++)
            for (int x = 0; x < 8; x++) out.setRGB(x, y, 0xff000000 | colours[r[y].charAt(x) - '0']);
        return out;
    }

    /** Three stripes of 3, 2 and 3 pixels. */
    static BufferedImage three(boolean down, int a, int b, int c) {
        BufferedImage out = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 8; y++)
            for (int x = 0; x < 8; x++) {
                int i = down ? x : y;
                out.setRGB(x, y, 0xff000000 | (i < 3 ? a : i < 5 ? b : c));
            }
        return out;
    }

    static BufferedImage cross(int field, int outer, int inner) {
        return art("00122100 00122100 11122111 22222222 22222222 11122111 00122100 00122100", field, outer, inner);
    }

    public static void main(String[] args) throws Exception {
        Map<String, BufferedImage> hand = new HashMap<>();
        // Greece: blue and white stripes with the cross in the corner
        hand.put("gr", art("00100000 11100111 00100000 11111111 00000000 11111111 00000000 11111111", 0x0D5EAF, 0xFFFFFF));
        hand.put("us", art("11110000 11112222 11110000 11112222 00000000 22222222 00000000 22222222", 0xB22234, 0x3C3B6E, 0xFFFFFF));
        hand.put("cy", art("00000000 00000000 00111110 01111100 00110000 00000000 00222200 00000000", 0xFFFFFF, 0xD57800, 0x4E5B31));
        hand.put("tr", art("00000000 00111000 01100000 01100010 01100000 00111000 00000000 00000000", 0xE30A17, 0xFFFFFF));
        hand.put("de", three(false, 0x000000,0xdd0000,0xffce00));
        hand.put("nl", three(false, 0xae1c28,0xffffff,0x21468b));
        hand.put("ru", three(false, 0xffffff,0x0039a6,0xd52b1e));
        hand.put("bg", three(false, 0xffffff,0x00966e,0xd62612));
        hand.put("hu", three(false, 0xcd2a3e,0xffffff,0x436f4d));
        hand.put("at", three(false, 0xed2939,0xffffff,0xed2939));
        hand.put("lu", three(false, 0xed2939,0xffffff,0x00a1de));
        hand.put("ee", three(false, 0x0072ce,0x000000,0xffffff));
        hand.put("lt", three(false, 0xfdb913,0x006a44,0xc1272d));
        hand.put("es", three(false, 0xaa151b,0xf1bf00,0xaa151b));
        hand.put("in", three(false, 0xff9933,0xffffff,0x138808));
        hand.put("rs", three(false, 0xc6363c,0x0c4076,0xffffff));
        hand.put("lv", three(false, 0x9e3039,0xffffff,0x9e3039));
        hand.put("fr", three(true, 0x0055a4,0xffffff,0xef4135));
        hand.put("it", three(true, 0x009246,0xffffff,0xce2b37));
        hand.put("be", three(true, 0x000000,0xfdda24,0xef3340));
        hand.put("ro", three(true, 0x002b7f,0xfcd116,0xce1126));
        hand.put("ie", three(true, 0x169b62,0xffffff,0xff883e));
        hand.put("ca", three(true, 0xd80621,0xffffff,0xd80621));
        hand.put("se", art("00011000 00011000 00011000 11111111 11111111 00011000 00011000 00011000", 0x006aa7, 0xfecc00));
        hand.put("no", cross(0xba0c2f,0xffffff,0x00205b));
        hand.put("dk", art("00011000 00011000 00011000 11111111 11111111 00011000 00011000 00011000", 0xc8102e, 0xffffff));
        hand.put("fi", art("00011000 00011000 00011000 11111111 11111111 00011000 00011000 00011000", 0xffffff, 0x003580));
        hand.put("is", cross(0x02529c,0xffffff,0xdc1e35));
        hand.put("gb", cross(0x012169,0xffffff,0xc8102e));
        hand.put("pl", art("00000000 00000000 00000000 00000000 11111111 11111111 11111111 11111111", 0xffffff,0xdc143c));
        hand.put("ua", art("00000000 00000000 00000000 00000000 11111111 11111111 11111111 11111111", 0x0057b7,0xffd700));
        hand.put("ch", art("00000000 00011000 00011000 01111110 01111110 00011000 00011000 00000000", 0xda291c,0xffffff));
        hand.put("jp", art("00000000 00000000 00111100 00111100 00111100 00111100 00000000 00000000", 0xffffff,0xbc002d));
        hand.put("al", art("00000000 00100100 00111100 01111110 00111100 00011000 00100100 00000000", 0xe41e20,0x000000));
        hand.put("cz", art("20000000 22000000 22200000 22220000 22221111 22211111 22111111 21111111", 0xffffff,0xd7141a,0x11457e));
        hand.put("pt", art("00011111 00011111 00211111 00222111 00222111 00211111 00011111 00011111", 0x006600,0xff0000,0xffcc00));
        hand.put("br", art("00000000 00011000 00111100 01122110 01122110 00111100 00011000 00000000", 0x009c3b,0xffdf00,0x002776));
        hand.put("au", art("12100000 22200030 12100000 00000300 00000000 00300030 00000000 00000300", 0x012169, 0xC8102E, 0xFFFFFF, 0xFFFFFF));
        int n = 0;
        for (File file : new File(args[0]).listFiles((d, name) -> name.endsWith(".png"))) {
            String code = file.getName().replace(".png", "");
            BufferedImage out = hand.containsKey(code) ? hand.get(code) : flat(ImageIO.read(file));
            ImageIO.write(out, "png", new File(args[1], file.getName()));
            n++;
        }
        String[] show = {"gr", "de", "us", "gb", "fr", "it", "es", "tr", "cy", "nl", "pl", "ro", "se", "no", "br", "ca",
                "al", "rs", "bg", "at", "ch", "be", "dk", "fi", "pt", "ru", "ua", "au", "in", "jp", "cz", "hu"};
        BufferedImage sheet = new BufferedImage(8 * 90, 4 * 100, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        g.setColor(new Color(0x555555));
        g.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        g.setColor(Color.WHITE);
        g.setFont(new Font(Font.DIALOG, Font.PLAIN, 14));
        for (int i = 0; i < show.length; i++) {
            g.drawImage(ImageIO.read(new File(args[1], show[i] + ".png")), i % 8 * 90 + 13, i / 8 * 100 + 6, 64, 64, null);
            g.drawString(show[i], i % 8 * 90 + 36, i / 8 * 100 + 88);
        }
        ImageIO.write(sheet, "png", new File(args[2]));
        System.out.println("flat flags " + n);
    }
}
