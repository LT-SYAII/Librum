package app.librum.reader;

import android.app.Application;

public final class LibrumApp extends Application {
    private Library library;

    synchronized Library library() {
        if (library == null) library = new Library(this);
        return library;
    }
}
