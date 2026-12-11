package app.librum.reader;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.text.InputFilter;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import java.util.function.Consumer;
import java.util.function.IntConsumer;

abstract class PaperActivity extends Activity {
    static final int PAPER = 0xfff7f8f3,
            INK = 0xff1c302b,
            PINE = 0xff16473f,
            MOSS = 0xff426751,
            MUTED = 0xff576960,
            LINE = 0xffced8cf,
            MIST = 0xffe6ede1,
            LIME = 0xffd7e9bb,
            WHITE = Color.WHITE;
    static final int MATCH = -1, WRAP = -2;
    static final Typeface SERIF = Typeface.create("serif", Typeface.NORMAL);
    static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    FrameLayout window;
    LinearLayout root;
    Library library;

    void setPage(int color, boolean dark, int maxWidth) {
        library = Library.get(this);
        window = new FrameLayout(this);
        window.setBackgroundColor(color);
        root = column();
        window.addView(root, new FrameLayout.LayoutParams(MATCH, MATCH, Gravity.CENTER_HORIZONTAL));
        window.addOnLayoutChangeListener(
                (v, l, t, r, b, ol, ot, or, ob) -> {
                    int w =
                            Math.min(
                                    r - l - window.getPaddingLeft() - window.getPaddingRight(),
                                    dp(maxWidth));
                    if (w > 0 && root.getLayoutParams().width != w) {
                        FrameLayout.LayoutParams lp =
                                (FrameLayout.LayoutParams) root.getLayoutParams();
                        lp.width = w;
                        root.setLayoutParams(lp);
                    }
                });
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= 29) getWindow().setNavigationBarContrastEnforced(false);
        bars(dark);
        window.setOnApplyWindowInsetsListener(
                (v, i) -> {
                    v.setPadding(
                            i.getSystemWindowInsetLeft(),
                            i.getSystemWindowInsetTop(),
                            i.getSystemWindowInsetRight(),
                            i.getSystemWindowInsetBottom());
                    return i;
                });
        setContentView(window);
    }

    void bars(boolean dark) {
        getWindow()
                .getDecorView()
                .setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                                | (dark
                                        ? 0
                                        : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                                                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
    }

    int dp(float n) {
        return (int) (getResources().getDisplayMetrics().density * n + .5f);
    }

    int dim(int n) {
        return n < 0 ? n : dp(n);
    }

    void pad(View v, int l, int t, int r, int b) {
        v.setPadding(dp(l), dp(t), dp(r), dp(b));
    }

    LinearLayout column() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        return v;
    }

    LinearLayout row() {
        LinearLayout v = new LinearLayout(this);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }

    void add(LinearLayout p, View v, int w, int h) {
        p.addView(v, new LinearLayout.LayoutParams(dim(w), dim(h)));
    }

    void grow(LinearLayout p, View v) {
        boolean row = p.getOrientation() == LinearLayout.HORIZONTAL;
        p.addView(v, new LinearLayout.LayoutParams(row ? 0 : MATCH, row ? WRAP : 0, 1));
    }

    void gap(LinearLayout p, int size) {
        boolean row = p.getOrientation() == LinearLayout.HORIZONTAL;
        add(p, new View(this), row ? size : 1, row ? 1 : size);
    }

    void rule(LinearLayout p, int color) {
        View v = new View(this);
        v.setBackgroundColor(color);
        p.addView(v, new LinearLayout.LayoutParams(MATCH, dp(1)));
    }

    TextView type(String s, int size, int color, Typeface face) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextColor(color);
        v.setTextSize(size);
        v.setTypeface(face);
        v.setIncludeFontPadding(false);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }

    void limit(TextView v, int lines) {
        v.setMaxLines(lines);
        v.setEllipsize(TextUtils.TruncateAt.END);
    }

    GradientDrawable shape(int fill, int radius, int border) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radius));
        if (border != 0) d.setStroke(dp(1), border);
        return d;
    }

    void action(View v, int fill, int radius, int border, Runnable run) {
        GradientDrawable base = shape(fill, radius, border);
        v.setBackground(
                new RippleDrawable(
                        ColorStateList.valueOf(0x30488671), base, shape(WHITE, radius, 0)));
        v.setOnClickListener(view -> run.run());
        v.setFocusable(true);
    }

    TextView button(String name, int color, int fill, Runnable run) {
        TextView v = type(name, 14, color, MEDIUM);
        v.setGravity(Gravity.CENTER);
        pad(v, 14, 9, 14, 9);
        v.setMinHeight(dp(48));
        action(v, fill, 12, 0, run);
        return v;
    }

    Icon icon(String kind, String description, int color, Consumer<View> run) {
        Icon v = new Icon(this, kind, color);
        v.setContentDescription(description);
        action(v, Color.TRANSPARENT, 24, 0, () -> run.accept(v));
        return v;
    }

    void menu(View anchor, String[] options, IntConsumer select) {
        PopupMenu p = new PopupMenu(this, anchor);
        for (int i = 0; i < options.length; i++) p.getMenu().add(0, i, i, options[i]);
        p.setOnMenuItemClickListener(
                item -> {
                    select.accept(item.getItemId());
                    return true;
                });
        p.show();
    }

    void input(
            String title,
            String hint,
            String initial,
            String save,
            int max,
            boolean multiline,
            Consumer<String> accept) {
        EditText field = new EditText(this);
        field.setSingleLine(!multiline);
        field.setMaxLines(multiline ? 6 : 1);
        field.setHint(hint);
        field.setFilters(new InputFilter[] {new InputFilter.LengthFilter(max)});
        field.setText(initial);
        field.setSelection(field.length());
        LinearLayout box = column();
        pad(box, 24, 8, 24, 0);
        add(box, field, MATCH, WRAP);
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(box)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(save, (d, w) -> accept.accept(field.getText().toString().trim()))
                .show();
    }

    void message(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }
}
