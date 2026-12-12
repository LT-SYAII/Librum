package app.librum.reader;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Library extends SQLiteOpenHelper {
    private final Context context;

    public static Library get(Context context) {
        return ((LibrumApp) context.getApplicationContext()).library();
    }

    Library(Context context) {
        super(context, "librum.db", null, 1);
        this.context = context;
        setWriteAheadLoggingEnabled(true);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE shelves(name TEXT PRIMARY KEY COLLATE NOCASE)");
        db.execSQL(
                "CREATE TABLE books(id TEXT PRIMARY KEY, title TEXT NOT NULL, author TEXT NOT NULL,"
                    + " format TEXT NOT NULL,cover TEXT NOT NULL, design INTEGER NOT NULL, sections"
                    + " INTEGER NOT NULL, shelf TEXT REFERENCES shelves(name),added INTEGER NOT"
                    + " NULL, opened INTEGER DEFAULT 0, status INTEGER DEFAULT 0, section INTEGER"
                    + " DEFAULT 0,anchor INTEGER DEFAULT 0, percent INTEGER DEFAULT 0)");
        db.execSQL(
                "CREATE TABLE chapters(book TEXT REFERENCES books(id) ON DELETE CASCADE, pos"
                        + " INTEGER, title TEXT,body TEXT, pictures TEXT, PRIMARY KEY(book,pos))");
        db.execSQL(
                "CREATE TABLE marks(id INTEGER PRIMARY KEY, book TEXT REFERENCES books(id) ON"
                        + " DELETE CASCADE,section INTEGER, start INTEGER, end INTEGER, quote TEXT,"
                        + " note TEXT DEFAULT '', updated INTEGER,UNIQUE(book,section,start,end))");
        db.execSQL(
                "CREATE TABLE activity(book TEXT REFERENCES books(id) ON DELETE CASCADE, day TEXT,"
                        + " millis INTEGER,PRIMARY KEY(book,day))");
        db.execSQL("INSERT INTO shelves VALUES ('Librum originals')");
        String[] titles = {"The Tide Ledger", "A Map of Unlit Windows", "The Orchard After Snow"};
        String[] ids = {"tide", "windows", "orchard"};
        for (int i = 0; i < titles.length; i++) {
            try (InputStream in = context.getAssets().open("originals/" + ids[i] + ".txt")) {
                Edition edition = TextEdition.read(BookFiles.bytes(in, 100000), titles[i]);
                edition.author = "Librum Press";
                insert(db, ids[i], edition, "TXT", i, "Librum originals", 3 - i);
            } catch (IOException e) {
                throw new IllegalStateException("Cannot open bundled story", e);
            }
        }
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        throw new IllegalStateException("Unknown library version: " + oldVersion);
    }

    public File directory(String id) {
        return new File(new File(context.getFilesDir(), "editions"), id);
    }

    void add(String id, Edition edition, String format) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            insert(
                    db,
                    id,
                    edition,
                    format,
                    Math.floorMod(id.hashCode(), 3),
                    null,
                    System.currentTimeMillis());
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private static void insert(
            SQLiteDatabase db,
            String id,
            Edition edition,
            String format,
            int design,
            String shelf,
            long time) {
        int count = edition.pdfPages > 0 ? edition.pdfPages : edition.chapters.size();
        db.execSQL(
                "INSERT INTO books(id,title,author,format,cover,design,sections,shelf,added)"
                        + " VALUES(?,?,?,?,?,?,?,?,?)",
                new Object[] {
                    id,
                    edition.title,
                    edition.author,
                    format,
                    edition.cover,
                    design,
                    count,
                    shelf,
                    time
                });
        int pos = 0;
        for (Edition.Chapter chapter : edition.chapters) {
            JSONObject pictures = new JSONObject();
            try {
                for (Map.Entry<Integer, String> p : chapter.pictures.entrySet())
                    pictures.put(String.valueOf(p.getKey()), p.getValue());
            } catch (JSONException e) {
                throw new IllegalStateException(e);
            }
            db.execSQL(
                    "INSERT INTO chapters VALUES(?,?,?,?,?)",
                    new Object[] {id, pos++, chapter.title, chapter.text, pictures.toString()});
        }
    }

    public List<Book> books() {
        List<Book> books = new ArrayList<>();
        try (Cursor c =
                getReadableDatabase()
                        .rawQuery("SELECT * FROM books ORDER BY added DESC,title", null)) {
            while (c.moveToNext()) books.add(new Book(c));
        }
        return books;
    }

    public Book book(String id) {
        if (id == null) return null;
        try (Cursor c =
                getReadableDatabase()
                        .rawQuery("SELECT * FROM books WHERE id=?", new String[] {id})) {
            return c.moveToFirst() ? new Book(c) : null;
        }
    }

    public Edition.Chapter chapter(String id, int pos) {
        try (Cursor c =
                getReadableDatabase()
                        .rawQuery(
                                "SELECT title,body,pictures FROM chapters WHERE book=? AND pos=?",
                                new String[] {id, String.valueOf(pos)})) {
            if (!c.moveToFirst()) throw new IllegalStateException("Chapter is missing");
            Map<Integer, String> pictures = new LinkedHashMap<>();
            try {
                JSONObject object = new JSONObject(c.getString(2));
                for (Iterator<String> it = object.keys(); it.hasNext(); ) {
                    String key = it.next();
                    pictures.put(Integer.parseInt(key), object.getString(key));
                }
            } catch (JSONException e) {
                throw new IllegalStateException(e);
            }
            return new Edition.Chapter(c.getString(0), c.getString(1), pictures);
        }
    }

    public List<String> contents(String id) {
        return strings("SELECT title FROM chapters WHERE book=? ORDER BY pos", new String[] {id});
    }

    public List<String> shelves() {
        return strings("SELECT name FROM shelves ORDER BY name COLLATE NOCASE", null);
    }

    private List<String> strings(String sql, String[] args) {
        List<String> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(sql, args)) {
            while (c.moveToNext()) result.add(c.getString(0));
        }
        return result;
    }

    public boolean createShelf(String name) {
        ContentValues values = new ContentValues();
        values.put("name", name);
        return getWritableDatabase()
                        .insertWithOnConflict(
                                "shelves", null, values, SQLiteDatabase.CONFLICT_IGNORE)
                != -1;
    }

    public void move(String id, String shelf) {
        getWritableDatabase()
                .execSQL("UPDATE books SET shelf=? WHERE id=?", new Object[] {shelf, id});
    }

    public void opened(String id) {
        getWritableDatabase()
                .execSQL(
                        "UPDATE books SET opened=?,status=CASE WHEN status=0 THEN 1 ELSE status END"
                                + " WHERE id=?",
                        new Object[] {System.currentTimeMillis(), id});
    }

    public void status(String id, int status) {
        String reset = status == Book.UNREAD ? ",section=0,anchor=0,percent=0,opened=0" : "";
        getWritableDatabase()
                .execSQL(
                        "UPDATE books SET status=?" + reset + " WHERE id=?",
                        new Object[] {status, id});
    }

    public void position(String id, int section, int anchor, int percent) {
        getWritableDatabase()
                .execSQL(
                        "UPDATE books SET section=?,anchor=?,percent=? WHERE id=?",
                        new Object[] {section, anchor, percent, id});
    }

    public void remove(String id) {
        synchronized (BookFiles.class) {
            getWritableDatabase().delete("books", "id=?", new String[] {id});
            BookFiles.discard(directory(id));
        }
    }

    public static final class Mark {
        public final long id;
        public final String book, title, quote, note, location;
        public final int section, start, end;

        Mark(Cursor c) {
            id = c.getLong(0);
            book = c.getString(1);
            title = c.getString(2);
            section = c.getInt(3);
            start = c.getInt(4);
            end = c.getInt(5);
            quote = c.getString(6);
            note = c.getString(7);
            location = c.getString(8);
        }

        public boolean bookmark() {
            return start == end;
        }
    }

    public List<Mark> marks(String book, Integer section) {
        String where =
                book == null ? "" : " WHERE m.book=?" + (section == null ? "" : " AND m.section=?");
        String[] args =
                book == null
                        ? null
                        : section == null
                                ? new String[] {book}
                                : new String[] {book, section.toString()};
        List<Mark> result = new ArrayList<>();
        try (Cursor c =
                getReadableDatabase()
                        .rawQuery(
                                "SELECT"
                                    + " m.id,m.book,b.title,m.section,m.start,m.end,m.quote,m.note,COALESCE(c.title,'Page"
                                    + " '||(m.section+1)) FROM marks m JOIN books b ON b.id=m.book"
                                    + " LEFT JOIN chapters c ON c.book=m.book AND c.pos=m.section"
                                        + where
                                        + " ORDER BY m.updated DESC,m.id DESC",
                                args)) {
            while (c.moveToNext()) result.add(new Mark(c));
        }
        return result;
    }

    public void mark(String book, int section, int start, int end, String quote, String note) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.execSQL(
                    "INSERT OR IGNORE INTO marks(book,section,start,end,quote,updated)"
                            + " VALUES(?,?,?,?,?,?)",
                    new Object[] {book, section, start, end, quote, System.currentTimeMillis()});
            if (note != null)
                db.execSQL(
                        "UPDATE marks SET note=?,updated=? WHERE book=? AND section=? AND start=?"
                                + " AND end=?",
                        new Object[] {note, System.currentTimeMillis(), book, section, start, end});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void editMark(long id, String note) {
        getWritableDatabase()
                .execSQL(
                        "UPDATE marks SET note=?,updated=? WHERE id=?",
                        new Object[] {note, System.currentTimeMillis(), id});
    }

    public void removeMark(long id) {
        getWritableDatabase().delete("marks", "id=?", new String[] {String.valueOf(id)});
    }

    public void recordTime(String id, long elapsed, long endWallTime) {
        if (elapsed <= 0) return;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ZoneId zone = ZoneId.systemDefault();
            long start = endWallTime - elapsed;
            while (start < endWallTime) {
                LocalDate date = Instant.ofEpochMilli(start).atZone(zone).toLocalDate();
                long end =
                        Math.min(
                                endWallTime,
                                date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli());
                db.execSQL(
                        "INSERT OR IGNORE INTO activity VALUES(?,?,0)",
                        new Object[] {id, date.toString()});
                db.execSQL(
                        "UPDATE activity SET millis=millis+? WHERE book=? AND day=?",
                        new Object[] {end - start, id, date.toString()});
                start = end;
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public Map<String, Long> dailyTotals() {
        return totals("SELECT day,SUM(millis) FROM activity GROUP BY day ORDER BY day");
    }

    public Map<String, Long> bookTotals() {
        return totals(
                "SELECT book,SUM(millis) AS total FROM activity GROUP BY book ORDER BY total DESC");
    }

    private Map<String, Long> totals(String sql) {
        Map<String, Long> totals = new LinkedHashMap<>();
        try (Cursor c = getReadableDatabase().rawQuery(sql, null)) {
            while (c.moveToNext()) totals.put(c.getString(0), c.getLong(1));
        }
        return totals;
    }
}
