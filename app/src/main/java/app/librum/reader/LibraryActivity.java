package app.librum.reader;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntFunction;

public final class LibraryActivity extends PaperActivity {
    private static final int PICK = 70;
    private static final String[] TABS = {"Library", "Notebook", "Activity"};
    private static final String[] SYMBOLS = {"library", "notebook", "activity"};
    private static final String[] SORTS = {
        "Newest first", "Title A–Z", "Author A–Z", "Most progress"
    };
    private int tab, status = -1, sort;
    private boolean listView;
    private String shelf, query = "";
    private FrameLayout page;
    private LinearLayout navigation;
    private TextView importButton;
    private ListView libraryList;
    private int firstRow, firstTop;
    private List<Book> books;
    private final Runnable importObserver = this::importChanged;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setPage(PAPER, false, 900);
        sort = getPreferences(0).getInt("sort", 0);
        listView = getPreferences(0).getBoolean("list", false);
        if (saved != null) {
            tab = saved.getInt("tab");
            status = saved.getInt("status", -1);
            shelf = saved.getString("shelf");
            query = saved.getString("query", "");
            firstRow = saved.getInt("row");
            firstTop = saved.getInt("top");
        }
        LinearLayout mast = row();
        pad(mast, 20, 6, 16, 6);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.bookplate);
        add(mast, logo, 34, 34);
        gap(mast, 9);
        grow(mast, type("Librum", 26, PINE, SERIF));
        importButton = button("＋  Import", WHITE, PINE, this::pick);
        add(mast, importButton, WRAP, WRAP);
        add(root, mast, MATCH, WRAP);
        rule(root, LINE);
        page = new FrameLayout(this);
        grow(root, page);
        rule(root, LINE);
        navigation = row();
        pad(navigation, 0, 2, 0, 2);
        add(root, navigation, MATCH, WRAP);
    }

    @Override
    protected void onStart() {
        super.onStart();
        ImportJob.listener = importObserver;
        importChanged();
    }

    @Override
    protected void onStop() {
        if (ImportJob.listener == importObserver) ImportJob.listener = null;
        super.onStop();
    }

    @Override
    protected void onPause() {
        rememberScroll();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        rememberScroll();
        out.putInt("tab", tab);
        out.putInt("status", status);
        out.putString("query", query);
        out.putString("shelf", shelf);
        out.putInt("row", firstRow);
        out.putInt("top", firstTop);
    }

    private void rememberScroll() {
        if (tab == 0 && libraryList != null && libraryList.getChildCount() > 0) {
            firstRow = libraryList.getFirstVisiblePosition();
            firstTop = libraryList.getChildAt(0).getTop();
        }
    }

    private void refresh() {
        firstRow = firstTop = 0;
        render();
    }

    private void importChanged() {
        importButton.setEnabled(!ImportJob.busy);
        importButton.setText(ImportJob.busy ? "Importing…" : "＋  Import");
        if (ImportJob.result != null) {
            String result = ImportJob.result;
            ImportJob.result = null;
            tab = 0;
            query = "";
            shelf = null;
            status = -1;
            refresh();
            if (result.contains("\n") || result.startsWith("Could not"))
                new AlertDialog.Builder(this)
                        .setTitle("Book import")
                        .setMessage(result)
                        .setPositiveButton("Done", null)
                        .show();
            else message(result);
        }
    }

    private void pick() {
        if (ImportJob.busy) {
            message("An import is already in progress.");
            return;
        }
        Intent request =
                new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("*/*")
                        .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                        .putExtra(
                                Intent.EXTRA_MIME_TYPES,
                                new String[] {
                                    "application/epub+zip",
                                    "application/pdf",
                                    "text/plain",
                                    "application/zip",
                                    "application/octet-stream"
                                });
        try {
            startActivityForResult(request, PICK);
        } catch (android.content.ActivityNotFoundException e) {
            message("No document picker is available on this device.");
        }
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code != PICK || result != RESULT_OK || data == null) return;
        List<Uri> files = new ArrayList<>();
        ClipData clip = data.getClipData();
        if (clip != null)
            for (int i = 0; i < clip.getItemCount(); i++) {
                Uri uri = clip.getItemAt(i).getUri();
                if (uri != null && !files.contains(uri)) files.add(uri);
            }
        if (files.isEmpty() && data.getData() != null) files.add(data.getData());
        ImportJob.start(this, files);
    }

    private void render() {
        page.removeAllViews();
        navigation.removeAllViews();
        libraryList = null;
        books = library.books();
        for (int i = 0; i < TABS.length; i++) {
            final int index = i;
            LinearLayout item = column();
            item.setGravity(Gravity.CENTER);
            pad(item, 0, 3, 0, 3);
            boolean selected = tab == i;
            Icon symbol = new Icon(this, SYMBOLS[i], selected ? PINE : MUTED);
            if (selected) symbol.setBackground(shape(LIME, 18, 0));
            add(item, symbol, 52, 28);
            gap(item, 2);
            add(item, type(TABS[i], 12, selected ? PINE : MUTED, MEDIUM), WRAP, WRAP);
            item.setContentDescription(TABS[i]);
            item.setSelected(selected);
            item.setMinimumHeight(dp(52));
            action(
                    item,
                    0,
                    14,
                    0,
                    () -> {
                        rememberScroll();
                        tab = index;
                        render();
                    });
            grow(navigation, item);
        }
        if (tab == 0) libraryPage();
        else if (tab == 1) notebook();
        else activityPage();
    }

    private LinearLayout heading(String name) {
        LinearLayout header = column();
        pad(header, 20, 21, 20, 8);
        add(header, type(name, 36, INK, SERIF), MATCH, WRAP);
        return header;
    }

    private void libraryPage() {
        List<Book> filtered = new ArrayList<>();
        for (Book b : books)
            if ((shelf == null || shelf.equals(b.shelf))
                    && (status < 0 || status == b.status)
                    && (b.title + "\n" + b.author)
                            .toLowerCase(Locale.ROOT)
                            .contains(query.toLowerCase(Locale.ROOT))) filtered.add(b);
        if (sort == 1)
            filtered.sort(Comparator.comparing(b -> b.title, String.CASE_INSENSITIVE_ORDER));
        if (sort == 2)
            filtered.sort(
                    Comparator.comparing((Book b) -> b.author, String.CASE_INSENSITIVE_ORDER)
                            .thenComparing(b -> b.title));
        if (sort == 3)
            filtered.sort(
                    Comparator.comparingInt((Book b) -> b.status == Book.FINISHED ? 100 : b.percent)
                            .reversed());

        LinearLayout header = heading("Your library");
        if (!books.isEmpty() && shelf == null && status < 0 && query.isEmpty()) {
            Book featured = null;
            for (Book b : books)
                if (b.status == Book.READING && (featured == null || b.opened > featured.opened))
                    featured = b;
            if (featured == null)
                for (Book b : books)
                    if (b.status == Book.UNREAD) {
                        featured = b;
                        break;
                    }
            if (featured != null) {
                gap(header, 15);
                add(header, desk(featured), MATCH, WRAP);
                gap(header, 12);
            }
        }
        LinearLayout controls = row();
        TextView shelves = type((shelf == null ? "All books" : shelf) + "  ▾", 23, INK, SERIF);
        limit(shelves, 1);
        shelves.setMinHeight(dp(48));
        action(
                shelves,
                0,
                10,
                0,
                () ->
                        chooseShelf(
                                false,
                                name -> {
                                    shelf = name;
                                    refresh();
                                }));
        grow(controls, shelves);
        add(controls, icon("find", "Search books", PINE, v -> search()), 48, 48);
        add(controls, icon("tools", "Sort and view", PINE, this::options), 48, 48);
        add(header, controls, MATCH, WRAP);
        if (!query.isEmpty())
            add(
                    header,
                    button(
                            "Clear search: “" + query + "”  ×",
                            PINE,
                            MIST,
                            () -> {
                                query = "";
                                refresh();
                            }),
                    WRAP,
                    WRAP);

        HorizontalScrollView strip = new HorizontalScrollView(this);
        strip.setHorizontalScrollBarEnabled(false);
        LinearLayout filters = row();
        String[] names = {"All", "Unread", "Reading", "Finished"};
        for (int i = 0; i < names.length; i++) {
            final int which = i - 1;
            boolean active = status == which;
            TextView chip =
                    button(
                            names[i],
                            active ? WHITE : MUTED,
                            active ? PINE : MIST,
                            () -> {
                                status = which;
                                refresh();
                            });
            chip.setSelected(active);
            if (i > 0) gap(filters, 6);
            add(filters, chip, WRAP, WRAP);
        }
        strip.addView(filters);
        add(header, strip, MATCH, WRAP);
        gap(header, 12);
        add(
                header,
                type(
                        filtered.size() + (filtered.size() == 1 ? " book" : " books"),
                        13,
                        MUTED,
                        MEDIUM),
                MATCH,
                WRAP);
        if (filtered.isEmpty()) {
            gap(header, 22);
            add(
                    header,
                    type(
                            books.isEmpty() ? "Your first shelf is ready." : "No matching books",
                            23,
                            INK,
                            SERIF),
                    MATCH,
                    WRAP);
            gap(header, 8);
            add(
                    header,
                    type(
                            books.isEmpty()
                                    ? "Import an EPUB, PDF, or text file to start reading."
                                    : "Try another shelf, status, or search.",
                            15,
                            MUTED,
                            null),
                    MATCH,
                    WRAP);
            gap(header, 10);
            add(
                    header,
                    button(
                            books.isEmpty() ? "Import books" : "Show all books",
                            PINE,
                            MIST,
                            () -> {
                                if (books.isEmpty()) pick();
                                else {
                                    shelf = null;
                                    status = -1;
                                    query = "";
                                    refresh();
                                }
                            }),
                    WRAP,
                    WRAP);
        }
        int columns =
                listView
                        ? 1
                        : Math.min(
                                5,
                                Math.max(2, getResources().getConfiguration().screenWidthDp / 176));
        int rows = (filtered.size() + columns - 1) / columns;
        libraryList =
                rows(
                        header,
                        rows,
                        index -> {
                            LinearLayout line = row();
                            line.setGravity(Gravity.TOP);
                            pad(line, 20, 6, 20, 12);
                            for (int j = 0; j < columns; j++) {
                                int n = index * columns + j;
                                if (j > 0) gap(line, 14);
                                if (n < filtered.size())
                                    grow(
                                            line,
                                            listView
                                                    ? bookLine(filtered.get(n))
                                                    : bookTile(filtered.get(n)));
                                else grow(line, new View(this));
                            }
                            return line;
                        });
        libraryList.setSelectionFromTop(firstRow, firstTop);
    }

    private LinearLayout desk(Book book) {
        boolean resume = book.status == Book.READING;
        LinearLayout card = row();
        pad(card, 17, 18, 16, 18);
        card.setBackground(shape(PINE, 18, 0));
        add(card, new Jacket(this, book), 84, 122);
        gap(card, 16);
        LinearLayout words = column();
        add(
                words,
                type(resume ? "Continue reading" : "On the reading desk", 13, LIME, MEDIUM),
                MATCH,
                WRAP);
        gap(words, 6);
        TextView title = type(book.title, 24, WHITE, SERIF);
        limit(title, 3);
        add(words, title, MATCH, WRAP);
        gap(words, 5);
        TextView detail = type(resume ? book.statusLabel() : book.author, 13, 0xffd1dfd3, null);
        limit(detail, 1);
        add(words, detail, MATCH, WRAP);
        gap(words, 10);
        add(
                words,
                button(resume ? "Resume" : "Start reading", PINE, LIME, () -> open(book.id)),
                WRAP,
                WRAP);
        grow(card, words);
        return card;
    }

    private View bookTile(Book b) {
        LinearLayout tile = column();
        action(tile, 0, 8, 0, () -> open(b.id));
        tile.setContentDescription("Read " + b.title + ", " + b.author + ", " + b.statusLabel());
        add(tile, new Jacket(this, b), MATCH, WRAP);
        TextView title = type(b.title, 18, INK, SERIF);
        pad(title, 0, 7, 0, 0);
        limit(title, 2);
        title.setMinLines(2);
        add(tile, title, MATCH, WRAP);
        LinearLayout line = row();
        LinearLayout details = column();
        TextView author = type(b.author, 13, MUTED, null);
        limit(author, 1);
        add(details, author, MATCH, WRAP);
        gap(details, 4);
        add(details, type(b.statusLabel(), 12, MOSS, MEDIUM), MATCH, WRAP);
        grow(line, details);
        add(line, bookMenu(b), 48, 48);
        add(tile, line, MATCH, WRAP);
        tile.setOnLongClickListener(
                v -> {
                    bookOptions(v, b);
                    return true;
                });
        return tile;
    }

    private View bookLine(Book b) {
        LinearLayout line = row();
        add(line, new Jacket(this, b), 58, 84);
        gap(line, 14);
        LinearLayout text = column();
        TextView title = type(b.title, 20, INK, SERIF);
        limit(title, 2);
        add(text, title, MATCH, WRAP);
        gap(text, 4);
        add(text, type(b.author, 14, MUTED, null), MATCH, WRAP);
        gap(text, 7);
        add(text, type(b.statusLabel(), 13, MOSS, MEDIUM), MATCH, WRAP);
        grow(line, text);
        add(line, bookMenu(b), 48, 48);
        action(line, 0, 8, 0, () -> open(b.id));
        return line;
    }

    private Icon bookMenu(Book b) {
        return icon("more", "Manage " + b.title, MUTED, v -> bookOptions(v, b));
    }

    private void bookOptions(View v, Book b) {
        menu(
                v,
                new String[] {
                    "Read book", "Move to shelf…", "Reading status…", "Remove from library…"
                },
                which -> {
                    if (which == 0) open(b.id);
                    if (which == 1)
                        chooseShelf(
                                true,
                                name -> {
                                    library.move(b.id, name);
                                    refresh();
                                });
                    if (which == 2)
                        new AlertDialog.Builder(this)
                                .setTitle("Reading status")
                                .setSingleChoiceItems(
                                        Book.STATUSES,
                                        b.status,
                                        (d, i) -> {
                                            d.dismiss();
                                            library.status(b.id, i);
                                            refresh();
                                        })
                                .setNegativeButton("Cancel", null)
                                .show();
                    if (which == 3)
                        new AlertDialog.Builder(this)
                                .setTitle("Remove “" + b.title + "”?")
                                .setMessage(
                                        "This removes this library copy, its notes, and its reading"
                                                + " history. Your original file stays where it is.")
                                .setNegativeButton("Keep", null)
                                .setPositiveButton(
                                        "Remove",
                                        (d, i) -> {
                                            library.remove(b.id);
                                            refresh();
                                        })
                                .show();
                });
    }

    private void search() {
        input(
                "Search library",
                "Title or author",
                query,
                "Search",
                180,
                false,
                s -> {
                    query = s;
                    refresh();
                });
    }

    private void options(View anchor) {
        List<String> options = new ArrayList<>();
        options.add(listView ? "Use cover grid" : "Use list view");
        for (int i = 0; i < SORTS.length; i++) options.add((sort == i ? "✓  " : "") + SORTS[i]);
        menu(
                anchor,
                options.toArray(new String[0]),
                i -> {
                    if (i == 0) listView = !listView;
                    else sort = i - 1;
                    getPreferences(0)
                            .edit()
                            .putInt("sort", sort)
                            .putBoolean("list", listView)
                            .apply();
                    refresh();
                });
    }

    private void chooseShelf(boolean move, Consumer<String> select) {
        List<String> options = library.shelves();
        options.add(0, move ? "No shelf" : "All books");
        options.add("New shelf…");
        new AlertDialog.Builder(this)
                .setTitle(move ? "Move to shelf" : "Choose a shelf")
                .setItems(
                        options.toArray(new String[0]),
                        (d, i) -> {
                            if (i == options.size() - 1)
                                input(
                                        "New shelf",
                                        "Shelf name",
                                        "",
                                        "Create",
                                        60,
                                        false,
                                        name -> {
                                            if (name.isEmpty()) {
                                                message("Enter a shelf name.");
                                                return;
                                            }
                                            if (!library.createShelf(name)) {
                                                message("A shelf with that name already exists.");
                                                return;
                                            }
                                            select.accept(name);
                                        });
                            else select.accept(i == 0 ? null : options.get(i));
                        })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void open(String id) {
        startActivity(new Intent(this, ReaderActivity.class).putExtra("book", id));
    }

    private void open(Library.Mark m) {
        startActivity(
                new Intent(this, ReaderActivity.class)
                        .putExtra("book", m.book)
                        .putExtra("section", m.section)
                        .putExtra("anchor", m.start));
    }

    private ListView rows(View header, int count, IntFunction<View> make) {
        ListView list = new ListView(this);
        list.setDivider(null);
        list.setVerticalScrollBarEnabled(false);
        list.setItemsCanFocus(true);
        list.setSelector(android.R.color.transparent);
        list.addHeaderView(header, null, false);
        list.setAdapter(
                new BaseAdapter() {
                    public int getCount() {
                        return count;
                    }

                    public Object getItem(int n) {
                        return n;
                    }

                    public long getItemId(int n) {
                        return n;
                    }

                    public View getView(int n, View old, ViewGroup parent) {
                        return make.apply(n);
                    }
                });
        page.addView(list);
        return list;
    }

    private void notebook() {
        List<Library.Mark> marks = library.marks(null, null);
        LinearLayout header = heading("Notebook");
        gap(header, 8);
        add(
                header,
                type(
                        marks.isEmpty()
                                ? "Bookmark a page or select a passage in the reader. Your saved"
                                        + " places and notes will appear here."
                                : marks.size()
                                        + (marks.size() == 1 ? " saved place" : " saved places"),
                        16,
                        MUTED,
                        null),
                MATCH,
                WRAP);
        gap(header, 12);
        rows(
                header,
                marks.size(),
                index -> {
                    Library.Mark m = marks.get(index);
                    LinearLayout outer = column();
                    pad(outer, 20, 5, 20, 6);
                    LinearLayout card = column();
                    pad(card, 15, 9, 8, 14);
                    action(card, WHITE, 12, LINE, () -> open(m));
                    LinearLayout meta = row();
                    add(meta, new Icon(this, m.bookmark() ? "mark" : "pen", MOSS), 22, 24);
                    gap(meta, 7);
                    TextView location = type(m.location, 13, MOSS, MEDIUM);
                    limit(location, 2);
                    grow(meta, location);
                    add(
                            meta,
                            icon("more", "Manage saved place", MUTED, v -> markMenu(v, m)),
                            48,
                            48);
                    add(card, meta, MATCH, WRAP);
                    if (!m.quote.isEmpty()) {
                        TextView quote = type(m.quote, 19, INK, SERIF);
                        limit(quote, 4);
                        add(card, quote, MATCH, WRAP);
                        gap(card, 8);
                    }
                    if (!m.note.isEmpty()) {
                        TextView note = type(m.note, 15, INK, null);
                        limit(note, 5);
                        add(card, note, MATCH, WRAP);
                        gap(card, 8);
                    }
                    add(card, type(m.title, 13, MUTED, MEDIUM), MATCH, WRAP);
                    add(outer, card, MATCH, WRAP);
                    return outer;
                });
    }

    private void markMenu(View anchor, Library.Mark mark) {
        menu(
                anchor,
                new String[] {
                    "Open in reader",
                    mark.note.isEmpty() ? "Add note…" : "Edit note…",
                    "Remove saved place…"
                },
                which -> {
                    if (which == 0) open(mark);
                    if (which == 1)
                        input(
                                "Passage note",
                                "Your note",
                                mark.note,
                                "Save",
                                4000,
                                true,
                                n -> {
                                    library.editMark(mark.id, n);
                                    render();
                                });
                    if (which == 2)
                        new AlertDialog.Builder(this)
                                .setMessage("Remove this saved place and its note?")
                                .setNegativeButton("Keep", null)
                                .setPositiveButton(
                                        "Remove",
                                        (d, i) -> {
                                            library.removeMark(mark.id);
                                            render();
                                        })
                                .show();
                });
    }

    static String duration(long millis) {
        long minutes = millis / 60000;
        if (millis > 0 && minutes == 0) return "<1 min";
        if (minutes < 60) return minutes + " min";
        return minutes / 60 + " h " + minutes % 60 + " min";
    }

    private void activityPage() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = heading("Reading activity");
        pad(body, 20, 21, 20, 24);
        scroll.addView(body);
        page.addView(scroll);
        Map<String, Long> daily = library.dailyTotals(), perBook = library.bookTotals();
        LocalDate today = LocalDate.now();
        LocalDate since = daily.containsKey(today.toString()) ? today : today.minusDays(1);
        int streak = 0;
        while (daily.containsKey(since.toString())) {
            streak++;
            since = since.minusDays(1);
        }
        long all = 0;
        for (long value : daily.values()) all += value;
        gap(body, 18);
        LinearLayout band = row();
        band.setBackground(shape(PINE, 16, 0));
        pad(band, 16, 18, 14, 18);
        metric(band, duration(daily.getOrDefault(today.toString(), 0L)), "Today");
        metric(band, String.valueOf(streak), "Day streak");
        metric(band, duration(all), "All time");
        add(body, band, MATCH, WRAP);
        gap(body, 24);
        add(body, type("Last four weeks", 23, INK, SERIF), MATCH, WRAP);
        gap(body, 5);
        LocalDate first = today.minusDays(27);
        DateTimeFormatter shortDate = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault());
        add(
                body,
                type(shortDate.format(first) + " – " + shortDate.format(today), 14, MUTED, null),
                MATCH,
                WRAP);
        gap(body, 10);
        LinearLayout chart = column();
        for (int week = 0; week < 4; week++) {
            LinearLayout days = row();
            for (int day = 0; day < 7; day++) {
                LocalDate date = first.plusDays(7L * week + day);
                long value = daily.getOrDefault(date.toString(), 0L);
                TextView cell =
                        type(
                                String.valueOf(date.getDayOfMonth()),
                                13,
                                value >= 600000 ? WHITE : INK,
                                MEDIUM);
                String desc = date + ": " + duration(value);
                cell.setContentDescription(desc);
                cell.setGravity(Gravity.CENTER);
                cell.setMinimumHeight(dp(38));
                int color = value == 0 ? MIST : value < 600000 ? LIME : PINE;
                action(cell, color, 7, date.equals(today) ? MOSS : 0, () -> message(desc));
                if (day > 0) gap(days, 5);
                grow(days, cell);
            }
            add(chart, days, MATCH, WRAP);
            gap(chart, 5);
        }
        add(body, chart, MATCH, WRAP);
        gap(body, 18);
        add(body, type("Time by book", 23, INK, SERIF), MATCH, WRAP);
        gap(body, 8);
        if (perBook.isEmpty())
            add(
                    body,
                    type("Time is recorded while the reader is open.", 15, MUTED, null),
                    MATCH,
                    WRAP);
        for (Map.Entry<String, Long> entry : perBook.entrySet()) {
            Book b = library.book(entry.getKey());
            if (b == null) continue;
            LinearLayout line = row();
            pad(line, 0, 10, 0, 10);
            add(line, new Jacket(this, b), 34, 49);
            gap(line, 12);
            grow(line, type(b.title, 17, INK, SERIF));
            gap(line, 6);
            add(line, type(duration(entry.getValue()), 14, MOSS, MEDIUM), WRAP, WRAP);
            action(line, 0, 6, 0, () -> open(b.id));
            add(body, line, MATCH, WRAP);
            rule(body, LINE);
        }
    }

    private void metric(LinearLayout parent, String value, String label) {
        LinearLayout cell = column();
        add(cell, type(value, 21, WHITE, SERIF), MATCH, WRAP);
        gap(cell, 5);
        add(cell, type(label, 13, LIME, MEDIUM), MATCH, WRAP);
        grow(parent, cell);
    }
}
