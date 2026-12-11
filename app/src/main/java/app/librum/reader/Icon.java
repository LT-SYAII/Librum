package app.librum.reader;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Small hand-drawn line symbols on the same 24-unit grid. */
final class Icon extends View {
    String kind;
    int color;
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);

    Icon(Context context, String kind, int color) {
        super(context);
        this.kind = kind;
        this.color = color;
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        float size =
                Math.min(
                        Math.min(getWidth(), getHeight()),
                        24 * getResources().getDisplayMetrics().density);
        c.save();
        c.translate((getWidth() - size) / 2, (getHeight() - size) / 2);
        c.scale(size / 24, size / 24);
        pen.setColor(color);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.65f);
        pen.setStrokeCap(Paint.Cap.ROUND);
        pen.setStrokeJoin(Paint.Join.ROUND);
        switch (kind) {
            case "library":
                c.drawRoundRect(3, 5, 7, 20, 1, 1, pen);
                c.drawRoundRect(9, 4, 13, 20, 1, 1, pen);
                path(c, 15, 6, 18.4f, 5, 22, 19, 18.5f, 20, 15, 6);
                break;
            case "notebook":
                c.drawRoundRect(5, 3, 20, 21, 2, 2, pen);
                path(c, 9, 3, 9, 21);
                path(c, 12, 9, 17, 9);
                path(c, 12, 13, 16, 13);
                break;
            case "activity":
                path(c, 3, 20, 21, 20);
                path(c, 5, 16, 5, 12);
                path(c, 10, 16, 10, 6);
                path(c, 15, 16, 15, 9);
                path(c, 20, 16, 20, 3);
                break;
            case "find":
                c.drawCircle(10, 10, 6, pen);
                path(c, 14.5f, 14.5f, 20, 20);
                break;
            case "tools":
                path(c, 3, 7, 9, 7);
                c.drawCircle(12, 7, 2.3f, pen);
                path(c, 15, 7, 21, 7);
                path(c, 3, 17, 13, 17);
                c.drawCircle(16, 17, 2.3f, pen);
                path(c, 19, 17, 21, 17);
                break;
            case "more":
                pen.setStyle(Paint.Style.FILL);
                for (int i = 0; i < 3; i++) c.drawCircle(12, 5.5f + 6.5f * i, 1.7f, pen);
                break;
            case "saved":
                pen.setStyle(Paint.Style.FILL); // same outline as an empty bookmark
            case "mark":
                path(c, 6, 3.5f, 18, 3.5f, 18, 21, 12, 17, 6, 21, 6, 3.5f);
                break;
            case "back":
                path(c, 19, 12, 5, 12, 11, 6);
                path(c, 5, 12, 11, 18);
                break;
            case "left":
                path(c, 15, 5, 8, 12, 15, 19);
                break;
            case "right":
                path(c, 9, 5, 16, 12, 9, 19);
                break;
            case "contents":
                for (int i = 0; i < 3; i++) {
                    path(c, 8, 6 + i * 6, 21, 6 + i * 6);
                    c.drawCircle(3.5f, 6 + i * 6, .7f, pen);
                }
                break;
            case "pen":
                path(c, 4, 20, 6, 14, 16, 4, 20, 8, 10, 18, 4, 20);
                path(c, 14, 6, 18, 10);
                break;
        }
        c.restore();
    }

    private void path(Canvas c, float... xy) {
        Path p = new Path();
        p.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) p.lineTo(xy[i], xy[i + 1]);
        c.drawPath(p, pen);
    }
}
