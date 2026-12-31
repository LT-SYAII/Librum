package app.librum.reader;

import android.app.Application;

import app.librum.reader.data.LibraryStore;

public final class LibrumApp extends Application {
    private Library library;
    private LibraryStore store;

    public synchronized LibraryStore store() {
        if (store == null) store = new LibraryStore(this);
        return store;
    }

    public synchronized Library library() {
        if (library == null) library = new Library(this);
        return library;
    }
}
