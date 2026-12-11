package app.librum.reader;

import android.database.Cursor;

final class Book {
    static final int UNREAD = 0, READING = 1, FINISHED = 2;
    static final String[] STATUSES = {"Unread", "Reading", "Finished"};
    final String id, title, author, format, cover, shelf;
    final int count, section, anchor, percent, status, design;
    final long opened, added;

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
    }

    boolean pdf() {
        return "PDF".equals(format);
    }

    String statusLabel() {
        return status == READING ? percent + "% read" : STATUSES[status];
    }
}
