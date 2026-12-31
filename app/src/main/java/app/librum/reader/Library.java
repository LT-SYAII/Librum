package app.librum.reader;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public final class Library extends SQLiteOpenHelper {
    private final Context context;

    public static Library get(Context context) {
        return ((LibrumApp) context.getApplicationContext()).library();
    }

    Library(Context context) {
        super(context, "librum.db", null, 3);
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
                        + " note TEXT DEFAULT '', updated INTEGER, color INTEGER NOT NULL DEFAULT 0,"
                        + " UNIQUE(book,section,start,end))");
        db.execSQL(
                "CREATE TABLE activity(book TEXT REFERENCES books(id) ON DELETE CASCADE, day TEXT,"
                        + " millis INTEGER,PRIMARY KEY(book,day))");
        addReadingData(db);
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
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE marks ADD COLUMN color INTEGER NOT NULL DEFAULT 0");
        }
        if (oldVersion < 3) addReadingData(db);
    }

    private static void addReadingData(SQLiteDatabase db) {
        db.execSQL("ALTER TABLE books ADD COLUMN metadata TEXT NOT NULL DEFAULT '{}'");
        db.execSQL("ALTER TABLE books ADD COLUMN hidden INTEGER NOT NULL DEFAULT 0");
        db.execSQL("ALTER TABLE books ADD COLUMN removed INTEGER NOT NULL DEFAULT 0");
        db.execSQL("ALTER TABLE books ADD COLUMN changed INTEGER NOT NULL DEFAULT 0");
        db.execSQL("UPDATE books SET changed=opened");
        db.execSQL("CREATE TABLE sessions(book TEXT REFERENCES books(id) ON DELETE CASCADE, started INTEGER, duration INTEGER, section INTEGER, words INTEGER, PRIMARY KEY(book,started))");
        db.execSQL("CREATE TABLE completions(book TEXT REFERENCES books(id) ON DELETE CASCADE, stamp INTEGER)");
        db.execSQL("CREATE TRIGGER completed AFTER UPDATE OF status ON books WHEN NEW.status=2 AND OLD.status!=2 BEGIN INSERT INTO completions VALUES(NEW.id,CAST(strftime('%s','now') AS INTEGER)*1000); END");
        db.execSQL("CREATE TABLE journal(id INTEGER PRIMARY KEY, book TEXT REFERENCES books(id) ON DELETE CASCADE, section INTEGER, kind TEXT, term TEXT, detail TEXT, stamp INTEGER)");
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
                        "UPDATE books SET status=?,changed=?" + reset + " WHERE id=?",
                        new Object[] {status, System.currentTimeMillis(), id});
    }

    public void position(String id, int section, int anchor, int percent) {
        getWritableDatabase()
                .execSQL(
                        "UPDATE books SET section=?,anchor=?,percent=?,changed=? WHERE id=?",
                        new Object[] {section, anchor, percent, System.currentTimeMillis(), id});
    }

    public void remove(String id) {
        synchronized (BookFiles.class) {
            getWritableDatabase().delete("books", "id=?", new String[] {id});
            BookFiles.discard(directory(id));
        }
    }

    public void details(String id, String title, String author) {
        getWritableDatabase()
                .execSQL(
                        "UPDATE books SET title=?,author=? WHERE id=?",
                        new Object[] {title, author, id});
    }

    public void cover(String id, String cover) {
        getWritableDatabase()
                .execSQL("UPDATE books SET cover=? WHERE id=?", new Object[] {cover, id});
    }

    /** Writes the database and every stored edition into one zip. The library is closed first. */
    public void backup(OutputStream out) throws IOException {
        close();
        File db = context.getDatabasePath("librum.db");
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            add(zip, "librum.db", db);
            add(zip, "librum.db-wal", new File(db.getPath() + "-wal"));
            add(zip, "librum.db-shm", new File(db.getPath() + "-shm"));
            addTree(zip, "editions", new File(context.getFilesDir(), "editions"));
        }
    }

    private static void add(ZipOutputStream zip, String name, File file) throws IOException {
        if (!file.isFile()) return;
        zip.putNextEntry(new ZipEntry(name));
        try (InputStream in = new FileInputStream(file)) {
            copy(in, zip);
        }
        zip.closeEntry();
    }

    private static void addTree(ZipOutputStream zip, String prefix, File dir) throws IOException {
        File[] children = dir.listFiles();
        if (children == null) return;
        for (File child : children) {
            if (child.isDirectory()) addTree(zip, prefix + "/" + child.getName(), child);
            else add(zip, prefix + "/" + child.getName(), child);
        }
    }

    /** Replaces the database and stored editions with the contents of a [backup] zip. */
    public void restore(InputStream in) throws IOException {
        close();
        File db = context.getDatabasePath("librum.db");
        for (String suffix : new String[] {"", "-wal", "-shm", "-journal"}) {
            File file = new File(db.getPath() + suffix);
            if (file.exists() && !file.delete())
                throw new IOException("Cannot replace " + file.getName());
        }
        deleteTree(new File(context.getFilesDir(), "editions"));
        try (ZipInputStream zip = new ZipInputStream(in)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();
                if (entry.isDirectory()) continue;
                File target;
                if (name.equals("librum.db") || name.equals("librum.db-wal") || name.equals("librum.db-shm")) {
                    target = new File(db.getPath() + name.substring("librum.db".length()));
                } else if (name.startsWith("editions/") && !name.contains("..")) {
                    target = new File(context.getFilesDir(), name);
                } else {
                    continue;
                }
                File parent = target.getParentFile();
                if (parent != null && !parent.exists() && !parent.mkdirs())
                    throw new IOException("Cannot create " + parent);
                try (OutputStream out = new FileOutputStream(target)) {
                    copy(zip, out);
                }
            }
        }
    }

    private static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buffer = new byte[8192];
        int read;
        while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
    }

    private static void deleteTree(File file) {
        if (file == null || !file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) for (File child : children) deleteTree(child);
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }

    public static final class Mark {
        public final long id;
        public final String book, title, quote, note, location;
        public final int section, start, end, color;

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
            color = c.getInt(9);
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
                                    + " '||(m.section+1)),m.color FROM marks m JOIN books b ON b.id=m.book"
                                    + " LEFT JOIN chapters c ON c.book=m.book AND c.pos=m.section"
                                        + where
                                        + " ORDER BY m.updated DESC,m.id DESC",
                                args)) {
            while (c.moveToNext()) result.add(new Mark(c));
        }
        return result;
    }

    public void mark(String book, int section, int start, int end, String quote, String note) {
        mark(book, section, start, end, quote, note, 0);
    }

    public void mark(
            String book, int section, int start, int end, String quote, String note, int color) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.execSQL(
                    "INSERT OR IGNORE INTO marks(book,section,start,end,quote,updated,color)"
                            + " VALUES(?,?,?,?,?,?,?)",
                    new Object[] {
                        book, section, start, end, quote, System.currentTimeMillis(), color
                    });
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
