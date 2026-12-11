package app.librum.reader;

import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Layout;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.ImageSpan;
import android.view.ActionMode;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ReaderActivity extends PaperActivity {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private Book book;
    private ReaderStyle style;
    private int section, anchor, generation, leaf;
    private int lastSection = -1, lastAnchor = -1;
    private boolean ready, foreground;
    private long clock = -1;
    private ScrollView scroll;
    private FrameLayout viewport;
    private TextView body, chapterTitle, position, next;
    private Icon previous, bookmark;
    private ProgressBar bar, loading;
    private Edition.Chapter chapter;
    private SpannableString fullText;
    private List<Integer> breaks = Collections.singletonList(0);
    private List<Library.Mark> marks = Collections.emptyList();
    private final Runnable save = this::savePosition;
    private final Runnable heartbeat =
            new Runnable() {
                public void run() {
                    flushTime();
                    if (foreground) {
                        startClock();
                        main.postDelayed(this, 20000);
                    }
                }
            };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        style = new ReaderStyle(this);
        setPage(style.background(this), style.dark(this), 760);
        book = library.book(getIntent().getStringExtra("book"));
        if (book == null) {
            message("This book is no longer in your library.");
            finish();
            return;
        }
        section =
                state == null
                        ? getIntent().getIntExtra("section", book.section)
                        : state.getInt("section");
        anchor =
                state == null
                        ? getIntent().getIntExtra("anchor", book.anchor)
                        : state.getInt("anchor");
        section = Math.max(0, Math.min(book.count - 1, section));
        anchor = Math.max(0, anchor);
        library.opened(book.id);
        buildReader();
    }

    private void buildReader() {
        generation++;
        ready = false;
        root.removeAllViews();
        window.setBackgroundColor(style.background(this));
        bars(style.dark(this));
        int ink = style.ink(this), quiet = style.quiet(this), accent = style.accent(this);
        LinearLayout tools = row();
        pad(tools, 4, 3, 6, 3);
        add(tools, icon("back", "Back to library", accent, v -> finish()), 48, 48);
        TextView title = type(book.title, 18, ink, SERIF);
        limit(title, 1);
        grow(tools, title);
        bookmark = icon("mark", "Bookmark this place", accent, v -> toggleBookmark());
        add(tools, bookmark, 48, 48);
        TextView settings =
                button("Aa", accent, 0, () -> style.edit(this, book.pdf(), this::buildReader));
        settings.setTextSize(19);
        settings.setContentDescription("Reading settings");
        add(tools, settings, 52, 48);
        add(root, tools, MATCH, WRAP);
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
        add(root, bar, MATCH, 3);
        LinearLayout chapterBar = row();
        pad(chapterBar, 20, 2, 8, 2);
        action(chapterBar, 0, 0, 0, this::contents);
        chapterTitle = type("Opening book…", 18, ink, SERIF);
        limit(chapterTitle, 2);
        grow(chapterBar, chapterTitle);
        add(chapterBar, new Icon(this, "contents", quiet), 44, 46);
        chapterBar.setContentDescription("Table of contents");
        add(root, chapterBar, MATCH, WRAP);
        viewport = new FrameLayout(this);
        grow(root, viewport);
        scroll = new ScrollView(this);
        int margin = book.pdf() ? 4 : 22;
        pad(scroll, margin, 8, margin, 12);
        scroll.setVerticalScrollBarEnabled(false);
        viewport.addView(scroll, new FrameLayout.LayoutParams(MATCH, MATCH));
        loading = new ProgressBar(this);
        viewport.addView(loading, new FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER));
        rule(root, style.line(this));
        LinearLayout footer = row();
        pad(footer, 6, 2, 10, 2);
        previous = icon("left", "Previous", accent, v -> turn(-1));
        add(footer, previous, 48, 48);
        position = type("", 14, quiet, MEDIUM);
        position.setGravity(Gravity.CENTER);
        grow(footer, position);
        next = button("Next", accent, 0, () -> turn(1));
        add(footer, next, WRAP, 48);
        add(root, footer, MATCH, WRAP);
        scroll.setOnScrollChangeListener(
                (v, x, y, oldX, oldY) -> {
                    if (!ready || paged() || y == oldY) return;
                    anchor = visibleAnchor();
                    updateFooter();
                    main.removeCallbacks(save);
                    main.postDelayed(save, 350);
                });
        ScrollView measured = scroll;
        scroll.addOnLayoutChangeListener(
                (v, l, t, r, b, ol, ot, or, ob) -> {
                    if (measured == scroll
                            && r > l
                            && b > t
                            && (r - l != or - ol || b - t != ob - ot))
                        measured.post(
                                () -> {
                                    if (measured == scroll) load();
                                });
                });
    }

    private boolean paged() {
        return !book.pdf() && style.flow == 1;
    }

    private int width() {
        return Math.max(1, scroll.getWidth() - scroll.getPaddingLeft() - scroll.getPaddingRight());
    }

    private int height() {
        return Math.max(1, scroll.getHeight() - scroll.getPaddingTop() - scroll.getPaddingBottom());
    }

    private void load() {
        if (isFinishing() || isDestroyed() || scroll.getWidth() == 0) return;
        ready = false;
        flushTime();
        main.removeCallbacks(save);
        int request = ++generation, part = section, w = width(), h = height(), zoom = style.zoom;
        chapter = null;
        fullText = null;
        body = null;
        marks = Collections.emptyList();
        scroll.removeAllViews();
        loading.setVisibility(View.VISIBLE);
        previous.setEnabled(false);
        next.setEnabled(false);
        File directory = library.directory(book.id);
        io.execute(
                () -> {
                    try {
                        List<Library.Mark> saved = library.marks(book.id, part);
                        if (book.pdf()) {
                            Bitmap page =
                                    BookFiles.pdfPage(
                                            new File(directory, "source"), part, w * (zoom + 1));
                            main.post(
                                    () -> {
                                        if (request != generation) {
                                            page.recycle();
                                            return;
                                        }
                                        marks = saved;
                                        showPdf(page, w * (zoom + 1));
                                    });
                        } else {
                            Edition.Chapter content = library.chapter(book.id, part);
                            Map<String, Bitmap> pictures = new HashMap<>();
                            int imageCount = Math.max(1, content.pictures.size());
                            int pixelsPerImage = 2_400_000 / imageCount;
                            int maxEdge = Math.min(w, (int) Math.sqrt(pixelsPerImage));
                            for (String name : content.pictures.values())
                                if (!pictures.containsKey(name))
                                    pictures.put(
                                            name,
                                            BookFiles.image(new File(directory, name), maxEdge));
                            main.post(
                                    () -> {
                                        if (request != generation) return;
                                        marks = saved;
                                        showText(content, pictures, w, h);
                                    });
                        }
                    } catch (IOException | RuntimeException e) {
                        main.post(
                                () -> {
                                    if (request != generation || isFinishing()) return;
                                    loading.setVisibility(View.GONE);
                                    new AlertDialog.Builder(this)
                                            .setTitle("Cannot open this section")
                                            .setMessage(e.getMessage())
                                            .setNegativeButton("Library", (d, i) -> finish())
                                            .setPositiveButton("Retry", (d, i) -> load())
                                            .show();
                                });
                    }
                });
    }

    private void showPdf(Bitmap page, int targetWidth) {
        String chapterName = "Page " + (section + 1);
        chapterTitle.setText(chapterName);
        HorizontalScrollView pan = new HorizontalScrollView(this);
        pan.setHorizontalScrollBarEnabled(style.zoom > 0);
        ImageView image = new ImageView(this);
        image.setContentDescription(chapterName);
        image.setScaleType(ImageView.ScaleType.FIT_XY);
        image.setImageBitmap(page);
        int targetHeight =
                Math.max(1, (int) (targetWidth * (double) page.getHeight() / page.getWidth()));
        pan.addView(image, new FrameLayout.LayoutParams(targetWidth, targetHeight));
        scroll.addView(pan);
        anchor = Math.min(10000, anchor);
        restoreScroll();
    }

    private void showText(Edition.Chapter content, Map<String, Bitmap> images, int w, int h) {
        chapter = content;
        chapterTitle.setText(chapter.title);
        body = type("", style.size, style.ink(this), style.typeface());
        body.setGravity(Gravity.TOP | Gravity.START);
        body.setIncludeFontPadding(false);
        body.setLineSpacing(0, style.leading());
        body.setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE);
        body.setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
        body.setTextIsSelectable(true);
        body.setCustomSelectionActionModeCallback(selection());
        scroll.addView(body, new FrameLayout.LayoutParams(MATCH, WRAP));
        fullText = new SpannableString(content.text);
        for (Map.Entry<Integer, String> entry : content.pictures.entrySet()) {
            Bitmap image = images.get(entry.getValue());
            if (image == null) continue;
            double scale =
                    Math.min(
                            (double) w / image.getWidth(),
                            (double) Math.max(1, h - dp(8)) / image.getHeight());
            BitmapDrawable drawable = new BitmapDrawable(getResources(), image);
            drawable.setBounds(
                    0,
                    0,
                    Math.max(1, (int) (image.getWidth() * scale)),
                    Math.max(1, (int) (image.getHeight() * scale)));
            fullText.setSpan(
                    new ImageSpan(drawable),
                    entry.getKey(),
                    entry.getKey() + 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        for (Library.Mark m : marks)
            if (!m.bookmark() && m.start >= 0 && m.end <= fullText.length()) {
                fullText.setSpan(
                        new BackgroundColorSpan(0xffe8d88d),
                        m.start,
                        m.end,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                fullText.setSpan(
                        new ForegroundColorSpan(0xff352f1d),
                        m.start,
                        m.end,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        anchor = Math.min(anchor, Math.max(0, fullText.length() - 1));
        if (paged()) {
            StaticLayout layout =
                    StaticLayout.Builder.obtain(fullText, 0, fullText.length(), body.getPaint(), w)
                            .setIncludePad(false)
                            .setLineSpacing(0, style.leading())
                            .setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE)
                            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
                            .build();
            breaks = pageStarts(layout, h, fullText.length());
            int found = Collections.binarySearch(breaks, anchor);
            leaf = found >= 0 ? found : -found - 2;
            showLeaf();
        } else {
            body.setText(fullText);
            restoreScroll();
        }
    }

    static List<Integer> pageStarts(Layout layout, int height, int length) {
        List<Integer> starts = new ArrayList<>();
        starts.add(0);
        int top = 0;
        for (int i = 1; i < layout.getLineCount(); i++) {
            if (layout.getLineBottom(i) - top > height && layout.getLineStart(i) < length) {
                starts.add(layout.getLineStart(i));
                top = layout.getLineTop(i);
            }
        }
        return starts;
    }

    private void showLeaf() {
        int start = breaks.get(leaf),
                end = leaf + 1 < breaks.size() ? breaks.get(leaf + 1) : fullText.length();
        body.setText(fullText.subSequence(start, end));
        scroll.scrollTo(0, 0);
        shown();
    }

    private void restoreScroll() {
        int request = generation;
        ScrollView target = scroll;
        target.getViewTreeObserver()
                .addOnPreDrawListener(
                        new ViewTreeObserver.OnPreDrawListener() {
                            public boolean onPreDraw() {
                                if (target.getViewTreeObserver().isAlive())
                                    target.getViewTreeObserver().removeOnPreDrawListener(this);
                                if (request != generation) return true;
                                int y = 0;
                                if (book.pdf()) y = (int) (scrollRange() * (anchor / 10000.0));
                                else if (body.getLayout() != null)
                                    y =
                                            body.getLayout()
                                                    .getLineTop(
                                                            body.getLayout()
                                                                    .getLineForOffset(anchor));
                                target.scrollTo(0, y);
                                shown();
                                return true;
                            }
                        });
        target.requestLayout();
        target.invalidate();
    }

    private int scrollRange() {
        return scroll.getChildCount() == 0
                ? 0
                : Math.max(0, scroll.getChildAt(0).getHeight() - height());
    }

    private int visibleAnchor() {
        if (book.pdf())
            return scrollRange() == 0
                    ? 0
                    : Math.min(
                            10000,
                            (int)
                                    Math.round(
                                            10000.0
                                                    * Math.max(0, scroll.getScrollY())
                                                    / scrollRange()));
        if (paged()) return breaks.get(leaf);
        if (body == null || body.getLayout() == null) return anchor;
        Layout layout = body.getLayout();
        return layout.getLineStart(layout.getLineForVertical(Math.max(0, scroll.getScrollY())));
    }

    private void shown() {
        ready = true;
        loading.setVisibility(View.GONE);
        updateFooter();
        savePosition();
        startClock();
    }

    private int percent() {
        double fraction =
                book.pdf()
                        ? anchor / 10000.0
                        : (chapter == null
                                ? 0
                                : anchor / (double) Math.max(1, chapter.text.length()));
        return Math.min(99, (int) (100 * (section + fraction) / book.count));
    }

    private void updateFooter() {
        int pct = percent();
        bar.setProgress(pct);
        if (paged())
            position.setText(
                    "Page " + (leaf + 1) + " of " + breaks.size() + "\n" + pct + "% of book");
        else
            position.setText(
                    (book.pdf() ? "Page " : "Section ")
                            + (section + 1)
                            + " of "
                            + book.count
                            + "  ·  "
                            + pct
                            + "%");
        boolean last = section == book.count - 1 && (!paged() || leaf == breaks.size() - 1);
        next.setText(last ? "Finish" : "Next");
        next.setEnabled(true);
        boolean canBack = section > 0 || paged() && leaf > 0;
        previous.setEnabled(canBack);
        previous.setAlpha(canBack ? 1f : .3f);
        boolean saved = bookmarkHere() != null;
        bookmark.kind = saved ? "saved" : "mark";
        bookmark.setContentDescription(saved ? "Remove bookmark" : "Bookmark this place");
        bookmark.invalidate();
    }

    private void savePosition() {
        if (!ready || (section == lastSection && anchor == lastAnchor)) return;
        library.position(book.id, section, anchor, percent());
        lastSection = section;
        lastAnchor = anchor;
    }

    private void turn(int direction) {
        if (!ready) return;
        if (paged() && leaf + direction >= 0 && leaf + direction < breaks.size()) {
            leaf += direction;
            anchor = breaks.get(leaf);
            showLeaf();
            return;
        }
        int part = section + direction;
        if (part >= book.count) {
            new AlertDialog.Builder(this)
                    .setTitle("Finish “" + book.title + "”?")
                    .setMessage("Move this book to Finished in your library.")
                    .setNegativeButton("Keep reading", null)
                    .setPositiveButton(
                            "Finish book",
                            (d, i) -> {
                                library.status(book.id, Book.FINISHED);
                                finish();
                            })
                    .show();
        } else if (part >= 0) go(part, direction < 0 && paged() ? Integer.MAX_VALUE : 0);
    }

    private void go(int part, int offset) {
        section = part;
        anchor = offset;
        load();
    }

    private void contents() {
        if (book.pdf()) {
            LinearLayout box = column();
            pad(box, 24, 12, 24, 0);
            android.widget.EditText number = new android.widget.EditText(this);
            number.setSingleLine();
            number.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            number.setText(String.valueOf(section + 1));
            number.selectAll();
            add(box, number, MATCH, WRAP);
            new AlertDialog.Builder(this)
                    .setTitle("Go to page (1–" + book.count + ")")
                    .setView(box)
                    .setNegativeButton("Cancel", null)
                    .setNeutralButton("Saved places", (d, i) -> savedPlaces())
                    .setPositiveButton(
                            "Go",
                            (d, i) -> {
                                try {
                                    int page = Integer.parseInt(number.getText().toString());
                                    if (page >= 1 && page <= book.count) {
                                        go(page - 1, 0);
                                        return;
                                    }
                                } catch (NumberFormatException ignored) {
                                }
                                message("Enter a page from 1 to " + book.count + ".");
                            })
                    .show();
        } else {
            List<String> titles = library.contents(book.id);
            new AlertDialog.Builder(this)
                    .setTitle("Table of contents")
                    .setSingleChoiceItems(
                            titles.toArray(new String[0]),
                            section,
                            (d, i) -> {
                                d.dismiss();
                                go(i, 0);
                            })
                    .setNeutralButton("Saved places", (d, i) -> savedPlaces())
                    .setNegativeButton("Close", null)
                    .show();
        }
    }

    private void savedPlaces() {
        List<Library.Mark> places = library.marks(book.id, null);
        AlertDialog.Builder dialog =
                new AlertDialog.Builder(this)
                        .setTitle("Saved places")
                        .setNegativeButton("Close", null);
        if (places.isEmpty())
            dialog.setMessage("Bookmark a page or select a passage to save it here.");
        else {
            String[] labels = new String[places.size()];
            for (int i = 0; i < labels.length; i++) {
                Library.Mark m = places.get(i);
                String detail = m.note.isEmpty() ? m.quote : m.note;
                labels[i] =
                        m.location
                                + (detail.isEmpty()
                                        ? ""
                                        : "\n"
                                                + detail.substring(
                                                        0, Math.min(90, detail.length())));
            }
            dialog.setItems(
                    labels,
                    (d, i) -> {
                        Library.Mark m = places.get(i);
                        go(m.section, m.start);
                    });
        }
        dialog.show();
    }

    private Library.Mark bookmarkHere() {
        int from = visibleAnchor();
        int to = paged() && leaf + 1 < breaks.size() ? breaks.get(leaf + 1) : from + 1;
        if (paged() && leaf == breaks.size() - 1 && fullText != null) to = fullText.length() + 1;
        for (Library.Mark m : marks)
            if (m.bookmark() && (m.start == anchor || m.start >= from && m.start < to)) return m;
        return null;
    }

    private void toggleBookmark() {
        if (!ready) return;
        Library.Mark existing = bookmarkHere();
        if (existing != null) {
            library.removeMark(existing.id);
            message("Bookmark removed");
        } else {
            int at = visibleAnchor();
            String excerpt =
                    book.pdf()
                            ? ""
                            : chapter.text
                                    .substring(at, Math.min(at + 100, chapter.text.length()))
                                    .trim();
            library.mark(book.id, section, at, at, excerpt, null);
            message("Bookmark saved");
        }
        marks = library.marks(book.id, section);
        updateFooter();
    }

    private ActionMode.Callback selection() {
        return new ActionMode.Callback() {
            public boolean onCreateActionMode(ActionMode mode, Menu menu) {
                menu.add(0, 6101, 0, "Highlight").setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
                menu.add(0, 6102, 1, "Add note").setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
                return true;
            }

            public boolean onPrepareActionMode(ActionMode mode, Menu menu) {
                return false;
            }

            public void onDestroyActionMode(ActionMode mode) {}

            public boolean onActionItemClicked(ActionMode mode, MenuItem item) {
                if (item.getItemId() != 6101 && item.getItemId() != 6102) return false;
                int a = body.getSelectionStart(), b = body.getSelectionEnd();
                if (a < 0 || b < 0 || a == b) return false;
                int base = paged() ? breaks.get(leaf) : 0,
                        start = base + Math.min(a, b),
                        end = base + Math.max(a, b);
                String quote = chapter.text.substring(start, end);
                mode.finish();
                if (item.getItemId() == 6101) {
                    savePassage(start, end, quote, null);
                } else {
                    String initial = "";
                    for (Library.Mark m : marks)
                        if (m.start == start && m.end == end) initial = m.note;
                    input(
                            "Passage note",
                            "Your note",
                            initial,
                            "Save",
                            4000,
                            true,
                            n -> savePassage(start, end, quote, n));
                }
                return true;
            }
        };
    }

    private void savePassage(int start, int end, String quote, String note) {
        library.mark(book.id, section, start, end, quote, note);
        message(note == null ? "Highlight saved" : "Note saved");
        load();
    }

    private void startClock() {
        if (ready && foreground && clock < 0) clock = SystemClock.elapsedRealtime();
    }

    private void flushTime() {
        if (clock < 0 || book == null) return;
        long elapsed = SystemClock.elapsedRealtime() - clock;
        clock = -1;
        library.recordTime(book.id, elapsed, System.currentTimeMillis());
    }

    @Override
    protected void onResume() {
        super.onResume();
        foreground = true;
        startClock();
        main.postDelayed(heartbeat, 20000);
    }

    @Override
    protected void onPause() {
        foreground = false;
        main.removeCallbacks(heartbeat);
        main.removeCallbacks(save);
        savePosition();
        flushTime();
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("section", section);
        out.putInt("anchor", anchor);
    }

    @Override
    protected void onDestroy() {
        generation++;
        main.removeCallbacksAndMessages(null);
        io.shutdownNow();
        super.onDestroy();
    }
}
