package app.librum.reader;

import android.database.Cursor;

public final class Book {
    public static final int UNREAD = 0, READING = 1, FINISHED = 2;
    public static final String[] STATUSES = {"Unread", "Reading", "Finished"};
    public final String id, title, author, format, cover, shelf;
    public final int count, section, anchor, percent, status, design;
    public final long opened, added;
    public final long removed, changed;
    public final boolean hidden;
    public final String metadata;

    Book(Cursor c) {
        id = c.getString(c.getColumnIndexOrThrow("id"));
        title = c.getString(c.getColumnIndexOrThrow("title"));
        author = c.getString(c.getColumnIndexOrThrow("author"));
        format = c.getString(c.getColumnIndexOrThrow("format"));
        cover = c.getString(c.getColumnIndexOrThrow("cover"));
        shelf = c.getString(c.getColumnIndexOrThrow("shelf"));
        count = c.getInt(c.getColumnIndexOrThrow("sections"));
        section = c.getInt(c.getColumnIndexOrThrow("section"));
        anchor = c.getInt(c.getColumnIndexOrThrow("anchor"));
        percent = c.getInt(c.getColumnIndexOrThrow("percent"));
        status = c.getInt(c.getColumnIndexOrThrow("status"));
        design = c.getInt(c.getColumnIndexOrThrow("design"));
        opened = c.getLong(c.getColumnIndexOrThrow("opened"));
        added = c.getLong(c.getColumnIndexOrThrow("added"));
        removed = c.getLong(c.getColumnIndexOrThrow("removed"));
        changed = c.getLong(c.getColumnIndexOrThrow("changed"));
        hidden = c.getInt(c.getColumnIndexOrThrow("hidden")) != 0;
        metadata = c.getString(c.getColumnIndexOrThrow("metadata"));
    }

    public boolean pdf() {
        return "PDF".equals(format);
    }

    public String statusLabel() {
        return status == READING ? percent + "% read" : STATUSES[status];
    }
}
