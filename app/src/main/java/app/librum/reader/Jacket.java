package app.librum.reader;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.util.LruCache;
import android.view.View;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Original two-ink book jackets, with a locally extracted cover when one exists. */
final class Jacket extends View {
    private static final int[][] INKS = {
        {0xff244b57, 0xfff7e6ac, 0xff72abac},
        {0xff47395b, 0xfff4dab3, 0xffb39496},
        {0xff36523d, 0xfff8eab8, 0xffd69167}
    };
    private static final LruCache<String, Bitmap> CACHE =
            new LruCache<String, Bitmap>(6 * 1024 * 1024) {
                @Override
                protected int sizeOf(String k, Bitmap b) {
                    return b.getByteCount();
                }
            };
    private static final ExecutorService IMAGES = Executors.newSingleThreadExecutor();
    private final Book book;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final StaticLayout title;
    private Bitmap art;

    Jacket(Context context, Book book) {
        super(context);
        this.book = book;
        TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        text.setColor(inks()[1]);
        text.setTypeface(Typeface.create("serif", Typeface.NORMAL));
        text.setTextSize(book.title.length() > 28 ? 13 : 16);
        title =
                StaticLayout.Builder.obtain(book.title, 0, book.title.length(), text, 118)
                        .setAlignment(Layout.Alignment.ALIGN_CENTER)
                        .setMaxLines(3)
                        .setEllipsize(android.text.TextUtils.TruncateAt.END)
                        .setIncludePad(false)
                        .build();
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (!book.cover.isEmpty()) {
            art = CACHE.get(book.id);
            if (art == null) {
                File file = new File(Library.get(context).directory(book.id), book.cover);
                IMAGES.execute(
                        () -> {
                            Bitmap image = CACHE.get(book.id);
                            if (image == null) image = BookFiles.image(file, 480);
                            if (image != null) {
                                CACHE.put(book.id, image);
                                Bitmap ready = image;
                                post(
                                        () -> {
                                            art = ready;
                                            invalidate();
                                        });
                            }
                        });
            }
        }
    }

    private int[] inks() {
        return INKS[book.design];
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        setMeasuredDimension(resolveSize(width, w), resolveSize(Math.round(width * 1.43f), h));
    }

    @Override
    protected void onDraw(Canvas c) {
        int[] ink = inks();
        int w = getWidth(), h = getHeight();
        c.save();
        Path clip = new Path();
        float r = w * .035f;
        clip.addRoundRect(new RectF(0, 0, w, h), r, r, Path.Direction.CW);
        c.clipPath(clip);
        c.drawColor(ink[0]);
        if (art != null) {
            float scale = Math.min((float) w / art.getWidth(), (float) h / art.getHeight());
            float iw = art.getWidth() * scale, ih = art.getHeight() * scale;
            p.setColor(Color.WHITE);
            p.setStyle(Paint.Style.FILL);
            c.drawBitmap(
                    art,
                    (Rect) null,
                    new RectF((w - iw) / 2, (h - ih) / 2, (w + iw) / 2, (h + ih) / 2),
                    p);
        } else {
            c.scale(w / 144f, h / 206f);
            fill(ink[1]);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(Typeface.create("sans-serif-medium", 0));
            p.setTextSize(5.5f);
            c.drawText("L I B R U M", 73, 15, p);
            c.save();
            c.translate(14, 24);
            title.draw(c);
            c.restore();
            switch (book.design) {
                case 0:
                    tide(c, ink);
                    break;
                case 1:
                    city(c, ink);
                    break;
                default:
                    orchard(c, ink);
            }
            fill(ink[1]);
            p.setTextSize(6.5f);
            p.setTypeface(Typeface.create("sans-serif", 0));
            String by =
                    book.author.length() > 29 ? book.author.substring(0, 28) + "…" : book.author;
            c.drawText(by, 73, 195, p);
            stroke(ink[2], .6f);
            c.drawRect(7, 5, 139, 201, p);
            fill(0x2a000000);
            c.drawRect(0, 0, 5, 206, p);
        }
        c.restore();
    }

    private void tide(Canvas c, int[] ink) {
        fill(ink[1]);
        c.drawCircle(95, 90, 15, p);
        fill(ink[2]);
        poly(c, 11, 153, 41, 140, 55, 146, 85, 128, 134, 140, 134, 172, 11, 172);
        fill(ink[1]);
        poly(c, 40, 142, 46, 102, 53, 102, 58, 144);
        c.drawRect(44, 96, 55, 102, p);
        poly(c, 42, 96, 49.5f, 89, 57, 96);
        fill(ink[0]);
        c.drawRect(48, 97, 51, 101, p);
        c.drawRect(48, 116, 50, 121, p);
        for (int i = 0; i < 8; i++) {
            float y = 145 + i * 4;
            stroke(i % 3 == 0 ? ink[1] : ink[0], .9f);
            Path wave = new Path();
            wave.moveTo(10, y);
            for (int j = 0; j < 5; j++) wave.rQuadTo(11, -5 + i * .3f, 25, 0);
            c.drawPath(wave, p);
        }
        stroke(ink[2], 1);
        for (int i = 0; i < 3; i++) {
            float x = 68 + i * 8, y = 85 - i * 3;
            Path bird = new Path();
            bird.moveTo(x - 3, y);
            bird.quadTo(x, y - 2, x + 2, y + 1);
            bird.quadTo(x + 4, y - 2, x + 7, y - 1);
            c.drawPath(bird, p);
        }
    }

    private void city(Canvas c, int[] ink) {
        fill(ink[1]);
        c.drawCircle(100, 94, 14, p);
        fill(ink[0]);
        c.drawCircle(94, 90, 14, p);
        for (int i = 0; i < 6; i++) {
            int x = 12 + i * 20, top = 110 + (i * 17) % 33;
            fill(i % 2 == 0 ? ink[2] : ink[1]);
            poly(c, x, 176, x, top, x + 8, top - 9, x + 18, top, x + 18, 176);
            for (int row = 0; row < 3; row++)
                for (int col = 0; col < 2; col++) {
                    fill((i + col + row) % 4 == 0 ? ink[1] : ink[0]);
                    c.drawRect(
                            x + 3 + 8 * col,
                            top + 5 + row * 11,
                            x + 6 + 8 * col,
                            top + 11 + row * 11,
                            p);
                }
        }
        stroke(ink[2], .8f);
        for (int j = 0; j < 3; j++) c.drawLine(12, 179 + j * 2, 132, 179 + j * 2, p);
    }

    private void orchard(Canvas c, int[] ink) {
        for (int tree = 0; tree < 3; tree++) {
            float x = 36 + tree * 36, y = tree == 1 ? 84 : 98;
            stroke(ink[1], 2);
            c.drawLine(x, y + 7, x, 170, p);
            for (int i = 0; i < 4; i++) {
                float yy = y + 13 * i;
                stroke(ink[1], 1.1f);
                c.drawLine(x, yy + 17, x - 13, yy, p);
                c.drawLine(x, yy + 13, x + 11, yy - 2, p);
                fill(ink[2]);
                c.drawCircle(x - 13, yy + 2, 4, p);
                c.drawCircle(x + 11, yy, 3.4f, p);
            }
        }
        stroke(ink[1], 1);
        for (int i = 0; i < 4; i++)
            c.drawArc(12, 164 + i * 3, 132, 178 + i * 3, 184, 168, false, p);
    }

    private void fill(int color) {
        p.setColor(color);
        p.setStyle(Paint.Style.FILL);
    }

    private void stroke(int color, float width) {
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
    }

    private void poly(Canvas c, float... xy) {
        Path path = new Path();
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
        path.close();
        c.drawPath(path, p);
    }
}
