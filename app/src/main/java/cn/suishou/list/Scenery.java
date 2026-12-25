package cn.suishou.list;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;

/** The launcher receives finished images, with no network or custom widget views. */
final class Scenery {
    private static final int PAPER = 0xfff9f9f3;
    private static final int MIST = 0xfffdfdf7;
    private static final int WIND = 0xffafcfd6;
    private static final int FEATHER = 0xff204958;
    private static final int FIR = 0xff286653;
    private static final int RUSSET = 0xffa44124;
    private static final float WIDTH = 368f;
    private final Bitmap bitmap;
    private final Canvas canvas;
    private final Path path = new Path();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);

    private Scenery(int w, int h) {
        bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        bitmap.setDensity(Bitmap.DENSITY_NONE);
        canvas = new Canvas(bitmap);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    static Bitmap sky(int w, int h, int count, boolean narrow) {
        Scenery art = new Scenery(w, h);
        art.paint.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xffcde6ec, 0xffe6f1f2, PAPER}, new float[]{0, .47f, .87f},
                Shader.TileMode.CLAMP));
        art.canvas.drawPaint(art.paint);
        art.paint.setShader(null);
        // Let tall boards have more open sky below the clouds, without elongating the birds.
        float sx = w / WIDTH;
        float sy = Math.min(sx, h / 296f);
        art.canvas.save();
        art.canvas.scale(sx, sy);
        art.clouds();
        art.canvas.restore();
        art.flock(sx, sy, count, narrow);
        return art.bitmap;
    }

    private void begin(float x, float y) {
        path.rewind();
        path.moveTo(x, y);
    }

    private void fill(int color, float opacity) {
        path.close();
        paint.setColor(color);
        paint.setAlpha(Math.round(255 * opacity));
        canvas.drawPath(path, paint);
    }

    private void clouds() {
        begin(-8, 6);
        path.cubicTo(18, 1, 22, 12, 37, 11);
        path.cubicTo(51, 11, 56, 6, 71, 14);
        path.cubicTo(87, 22, 110, 12, 130, 21);
        path.cubicTo(100, 21, 96, 26, 57, 21);
        path.cubicTo(18, 16, 16, 26, -8, 25);
        fill(MIST, .56f);
        begin(378, 52);
        path.cubicTo(346, 46, 347, 66, 321, 62);
        path.quadTo(301, 58, 289, 70);
        path.cubicTo(264, 72, 258, 63, 231, 78);
        path.cubicTo(266, 79, 275, 75, 307, 78);
        path.cubicTo(339, 81, 355, 74, 378, 75);
        fill(MIST, .46f);

        // Only the upper half of the sun rises above the nearer cloud.
        path.rewind();
        path.arcTo(304, 70.5f, 338, 104.5f, 178.32f, 180, true);
        path.quadTo(330, 89, 319, 88);
        path.quadTo(310, 87, 304, 91);
        fill(0xffefa36b, .88f);
        begin(372, 81);
        path.cubicTo(347, 78, 344, 90, 319, 88);
        path.cubicTo(300, 86, 293, 98, 272, 96);
        path.cubicTo(256, 95, 248, 102, 238, 102);
        path.cubicTo(279, 106, 308, 97, 338, 99);
        path.lineTo(372, 94);
        fill(MIST, .84f);
        begin(204, 111);
        path.quadTo(220, 107, 235, 109);
        path.quadTo(250, 111, 270, 107);
        path.quadTo(252, 113, 204, 111);
        fill(MIST, .8f);
        begin(374, 124);
        path.cubicTo(345, 129, 345, 151, 314, 149);
        path.cubicTo(302, 148, 279, 145, 250, 162);
        path.cubicTo(276, 158, 314, 166, 339, 161);
        path.lineTo(378, 159);
        fill(WIND, .25f);
        begin(-5, 151);
        path.quadTo(15, 146, 28, 156);
        path.cubicTo(42, 162, 59, 153, 83, 166);
        path.cubicTo(66, 169, 28, 163, -5, 174);
        fill(WIND, .25f);
        begin(-8, 176);
        path.cubicTo(26, 169, 34, 182, 58, 178);
        path.cubicTo(82, 174, 84, 189, 112, 186);
        path.quadTo(149, 182, 166, 195);
        path.cubicTo(131, 191, 104, 200, 68, 196);
        path.quadTo(33, 193, -8, 201);
        fill(MIST, .83f);
        begin(369, 130);
        path.quadTo(350, 127, 332, 141);
        path.quadTo(319, 138, 311, 147);
        path.cubicTo(294, 152, 283, 145, 263, 154);
        path.quadTo(288, 155, 315, 153);
        path.lineTo(369, 151);
        fill(MIST, .83f);
    }

    // Horizontal and vertical position, wingspan, bank and opacity in the design's coordinates.
    private static final float[][] FLOCK = {
        {282,66,30,-13,.84f}, {305,39,22,7,.66f}, {263,42,18,-8,.55f},
        {289,102,24,12,.73f}, {269,125,17,-9,.53f}, {333,122,29,-17,.8f},
        {280,18,15,9,.5f}, {305,146,19,5,.6f}, {341,170,16,-12,.58f}
    };
    // Keep the text column clear if a long task can wrap over the flock.
    private static final int[][] MARGIN={{334,111},{340,59},{321,140},{347,153},
        {340,182},{319,196},{350,92},{316,167},{332,216}};

    private void flock(float sx, float sy, int count, boolean narrow) {
        begin(18, 16);
        path.cubicTo(14, 10, 8, 6, 0, 5);
        path.quadTo(11, 4, 18, 11);
        path.quadTo(26, 2, 36, 2);
        path.cubicTo(27, 5, 22, 10, 19, 16);
        path.close();
        path.moveTo(15, 13);
        path.quadTo(16, 10, 19, 12);
        path.lineTo(21, 19);
        path.lineTo(26, 24);
        path.lineTo(19, 20);
        path.lineTo(15, 26);
        path.lineTo(16, 18);
        path.lineTo(15, 14);
        path.lineTo(12, 14);
        path.close();
        for (int i = 0; i < count; i++) {
            float x, y, width, bank, alpha;
            if (i < FLOCK.length) {
                float[] bird = FLOCK[i];
                x = bird[0]; y = bird[1]; width = bird[2]; bank = bird[3]; alpha = bird[4];
                if(narrow){ x=MARGIN[i][0]; y=MARGIN[i][1]; width*=.84f; }
            } else {
                // A scrolling task list has a fixed-size sky. Fit more distant birds into it.
                int index = i - FLOCK.length;
                int columns = Math.max(5, (int)Math.ceil(Math.sqrt(count - FLOCK.length)));
                int rows = Math.max(7, (count - FLOCK.length + columns - 1) / columns);
                int col = index % columns, row = index / columns;
                x = 238 + (col + .5f + (row % 2 == 0 ? -.16f : .16f)) * 116 / columns;
                y = 180 + (row + .5f + .22f * (col % 2)) * 100 / rows;
                width = Math.min(90f / columns, 100f / rows) * (.76f + .08f * (i % 4));
                bank = (i % 2 == 0 ? 6 : -10);
                alpha = .38f;
            }
            canvas.save();
            canvas.translate(x * sx, y * sy);
            canvas.rotate(bank);
            float scale = width * sy / 36;
            canvas.scale(scale, scale);
            canvas.translate(-18, -13.5f);
            paint.setColor(FEATHER);
            paint.setAlpha(Math.round(255 * alpha));
            canvas.drawPath(path, paint);
            canvas.restore();
        }
    }

    static Bitmap mountains(int w, int h, int[] masks) {
        Scenery art = new Scenery(w, h);
        art.canvas.scale(w / WIDTH, h / 86f);
        art.ridges();
        for (int i = 0; i < Math.min(2, masks.length); i++) art.trail(i, masks[i]);
        return art.bitmap;
    }

    private void endRidge(int color, float opacity) {
        path.lineTo(WIDTH, 86);
        path.lineTo(0, 86);
        fill(color, opacity);
    }

    private void ridges() {
        begin(0, 37);
        path.lineTo(30, 28); path.lineTo(45, 31); path.lineTo(95, 12);
        path.lineTo(115, 23); path.lineTo(139, 16); path.lineTo(182, 38);
        path.lineTo(203, 27); path.lineTo(213, 30); path.lineTo(267, 10);
        path.lineTo(281, 19); path.lineTo(292, 16); path.lineTo(308, 23);
        path.lineTo(349, 9); path.lineTo(WIDTH, 17);
        endRidge(0xffe4ebe0, 1);
        begin(0, 48);
        path.quadTo(27, 29, 70, 39);
        path.quadTo(113, 49, 148, 37);
        path.quadTo(183, 25, 229, 44);
        path.quadTo(264, 22, 300, 35);
        path.quadTo(336, 48, WIDTH, 20);
        endRidge(0xffc4d8c9, 1);
        begin(0, 57);
        path.cubicTo(70, 68, 95, 33, 150, 55);
        path.cubicTo(205, 77, 256, 59, 285, 46);
        path.cubicTo(314, 33, 328, 51, WIDTH, 36);
        endRidge(0xff9bbda8, 1);
        begin(0, 76);
        path.quadTo(93, 52, 154, 66);
        path.quadTo(215, 80, 283, 64);
        path.quadTo(351, 48, WIDTH, 58);
        endRidge(PAPER, .56f);
    }

    // Two joined quadratic curves per trail. Flag positions reference those same curves.
    private static final float[][] CURVES = {
        {28,86, 110,67, 85,54, 60,41, 95,37},
        {331,86, 271,67, 290,55, 309,43, 290,35}
    };
    private static final float[][] STOPS = {
        {.032f, .197f, .393f, .728f, 1.151f, 1.738f, 2},
        {.033f, .206f, .412f, .753f, 1.133f, 1.624f, 2}
    };
    private static final int[][] FACING = {{1,1,-1,1,-1,1,1}, {1,1,1,-1,-1,1,-1}};
    private static final float[] SIZES = {1.27f, 1.13f, 1, .89f, .78f, .69f, .61f};

    private void trail(int index, int mask) {
        float[] q = CURVES[index];
        begin(q[0], q[1]);
        path.quadTo(q[2], q[3], q[4], q[5]);
        path.quadTo(q[6], q[7], q[8], q[9]);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.8f);
        paint.setColor(FIR);
        paint.setPathEffect(new DashPathEffect(new float[]{2,4}, 0));
        canvas.drawPath(path, paint);
        paint.setPathEffect(null);

        paint.setStyle(Paint.Style.FILL_AND_STROKE);
        paint.setColor(index == 0 ? RUSSET : FIR);
        begin(0, 0);
        path.lineTo(0, -14);
        path.lineTo(9.5f, -10.6f);
        path.lineTo(0, -7);
        for (int k = 0; k < 7; k++) {
            if ((mask & (1 << k)) == 0) continue;
            float t = STOPS[index][k];
            int j = t > 1 ? 4 : 0;
            if (j == 4) t -= 1;
            float a = (1-t)*(1-t), b = 2*t*(1-t), c = t*t;
            float x = a*q[j] + b*q[j+2] + c*q[j+4];
            float y = a*q[j+1] + b*q[j+3] + c*q[j+5];
            float scale = SIZES[k];
            canvas.save();
            canvas.translate(x, y);
            canvas.scale(FACING[index][k]*scale, scale);
            paint.setStrokeWidth(1.46f / (float)Math.sqrt(scale));
            canvas.drawPath(path, paint);
            canvas.restore();
        }
    }

    static Bitmap watermark(int w, int h, boolean goal, Typeface face) {
        Scenery art = new Scenery(w, h);
        Paint ink = art.paint;
        ink.setTypeface(face);
        ink.setFakeBoldText(true);
        ink.setTextAlign(Paint.Align.CENTER);
        ink.setTextSize(Math.min(w / 2f, h / 2.24f));
        ink.setColor(goal ? RUSSET : FEATHER);
        ink.setAlpha(goal ? 31 : 34);
        float baseline = (ink.ascent() + ink.descent()) / -2f;
        art.canvas.drawText(goal ? "长期" : "近期", w*.5f, h*.25f + baseline, ink);
        art.canvas.drawText(goal ? "目标" : "待办", w*.5f, h*.75f + baseline, ink);
        return art.bitmap;
    }
}
