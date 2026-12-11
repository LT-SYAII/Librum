package app.librum.reader;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Looper;
import android.text.Selection;
import android.text.Spannable;
import android.text.style.BackgroundColorSpan;
import android.view.ActionMode;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.fakes.BaseCursor;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowContentResolver;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Predicate;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "w390dp-h844dp-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ReaderJourneyTest {
    @Test
    public void importsTheDocumentReturnedByThePicker() {
        try (ActivityController<LibraryActivity> home =
                Robolectric.buildActivity(LibraryActivity.class).setup()) {
            LibraryActivity screen = home.get();
            Uri uri = Uri.parse("content://documents.fixture/document/41");
            ShadowContentResolver resolver = shadowOf(screen.getContentResolver());
            resolver.setCursor(
                    uri,
                    new BaseCursor() {
                        @Override
                        public boolean moveToFirst() {
                            return true;
                        }

                        @Override
                        public boolean isNull(int column) {
                            return false;
                        }

                        @Override
                        public String getString(int column) {
                            return "Station draft.txt";
                        }

                        @Override
                        public void close() {}
                    });
            resolver.registerInputStreamSupplier(
                    uri,
                    () ->
                            new ByteArrayInputStream(
                                    "# Platform one\nA clock with no hands."
                                            .getBytes(StandardCharsets.UTF_8)));
            text(screen, "＋  Import").performClick();
            ShadowActivity.IntentForResult request =
                    shadowOf(screen).getNextStartedActivityForResult();
            assertEquals(Intent.ACTION_OPEN_DOCUMENT, request.intent.getAction());
            screen.onActivityResult(
                    request.requestCode, Activity.RESULT_OK, new Intent().setData(uri));
            text(screen, "4 books");
            text(screen, "Start reading").performClick();
            String id = shadowOf(screen).getNextStartedActivity().getStringExtra("book");
            assertEquals("Station draft", Library.get(screen).book(id).title);
            assertEquals("A clock with no hands.", Library.get(screen).chapter(id, 0).text);
        }
    }

    @Test
    public void opensReadsBookmarksAndResumesThroughTheLibrary() {
        try (ActivityController<LibraryActivity> home =
                Robolectric.buildActivity(LibraryActivity.class).setup()) {
            LibraryActivity library = home.get();
            text(library, "Start reading").performClick();
            Intent intent = shadowOf(library).getNextStartedActivity();
            assertEquals("tide", intent.getStringExtra("book"));
            home.pause().stop();

            try (ActivityController<ReaderActivity> reader =
                    Robolectric.buildActivity(ReaderActivity.class, intent).setup()) {
                ReaderActivity screen = reader.get();
                text(screen, "The extra tide");
                text(screen, "Next").performClick();
                text(screen, "What the harbour kept");
                description(screen, "Bookmark this place").performClick();
                description(screen, "Remove bookmark");
                assertEquals(1, Library.get(screen).marks("tide", 1).size());
            }

            try (ActivityController<ReaderActivity> reader =
                    Robolectric.buildActivity(ReaderActivity.class, intent).setup()) {
                text(reader.get(), "What the harbour kept");
                description(reader.get(), "Remove bookmark");
            }
            home.restart().start().resume().visible();
            description(library, "Notebook").performClick();
            text(library, "What the harbour kept");
            description(library, "Activity").performClick();
            text(library, "Last four weeks");
        }
    }

    @Test
    public void savesASelectedPassageAndShowsItsNoteAfterReopening() {
        Intent intent =
                new Intent(RuntimeEnvironment.getApplication(), ReaderActivity.class)
                        .putExtra("book", "tide");
        String quote = "white enamel mug";
        int start;
        try (ActivityController<ReaderActivity> reader =
                Robolectric.buildActivity(ReaderActivity.class, intent).setup()) {
            ReaderActivity screen = reader.get();
            TextView body =
                    (TextView)
                            await(
                                    screen,
                                    v ->
                                            v instanceof TextView
                                                    && ((TextView) v).isTextSelectable());
            start = body.getText().toString().indexOf(quote);
            assertTrue(start >= 0);
            ActionMode mode = body.startActionMode(body.getCustomSelectionActionModeCallback());
            assertNotNull(mode);
            Selection.setSelection((Spannable) body.getText(), start, start + quote.length());
            MenuItem addNote = null;
            for (int i = 0; i < mode.getMenu().size(); i++) {
                MenuItem item = mode.getMenu().getItem(i);
                if ("Add note".contentEquals(item.getTitle())) addNote = item;
            }
            assertNotNull(addNote);
            mode.getMenu().performIdentifierAction(addNote.getItemId(), 0);
            AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
            android.widget.EditText note =
                    (android.widget.EditText)
                            find(
                                    dialog.getWindow().getDecorView(),
                                    v -> v instanceof android.widget.EditText);
            note.setText("Her measuring instrument");
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            shadowOf(Looper.getMainLooper()).idle();
            Library.Mark mark = Library.get(screen).marks("tide", 0).get(0);
            assertEquals(quote, mark.quote);
            assertEquals("Her measuring instrument", mark.note);
        }
        try (ActivityController<ReaderActivity> reader =
                Robolectric.buildActivity(ReaderActivity.class, intent).setup()) {
            TextView body =
                    (TextView)
                            await(
                                    reader.get(),
                                    v ->
                                            v instanceof TextView
                                                    && ((TextView) v).isTextSelectable());
            Spannable text = (Spannable) body.getText();
            assertEquals(
                    1,
                    text.getSpans(start, start + quote.length(), BackgroundColorSpan.class).length);
        }
    }

    @Test
    public void pagedReaderTurnsWithinAChapterAndReturnsToSameLeaf() {
        RuntimeEnvironment.getApplication()
                .getSharedPreferences("reader", 0)
                .edit()
                .putInt("flow", 1)
                .putInt("size", 32)
                .commit();
        Intent intent =
                new Intent(RuntimeEnvironment.getApplication(), ReaderActivity.class)
                        .putExtra("book", "tide");
        String page;
        try (ActivityController<ReaderActivity> reader =
                Robolectric.buildActivity(ReaderActivity.class, intent).setup()) {
            ReaderActivity screen = reader.get();
            await(
                    screen,
                    v ->
                            v instanceof TextView
                                    && ((TextView) v)
                                            .getText()
                                            .toString()
                                            .startsWith("Page 1 of "));
            text(screen, "Next").performClick();
            TextView label =
                    (TextView)
                            await(
                                    screen,
                                    v ->
                                            v instanceof TextView
                                                    && ((TextView) v)
                                                            .getText()
                                                            .toString()
                                                            .startsWith("Page 2 of "));
            page = label.getText().toString();
            assertTrue(Library.get(screen).book("tide").anchor > 0);
            description(screen, "Reading settings").performClick();
            AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
            assertNotNull(dialog);
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        }
        try (ActivityController<ReaderActivity> reader =
                Robolectric.buildActivity(ReaderActivity.class, intent).setup()) {
            text(reader.get(), page);
        }
    }

    private static View text(Activity a, String s) {
        return await(a, v -> v instanceof TextView && s.contentEquals(((TextView) v).getText()));
    }

    private static View description(Activity a, String s) {
        return await(a, v -> s.equals(v.getContentDescription()));
    }

    // Drive real layout/pre-draw while the importer/reader posts work from its file thread.
    private static View await(Activity a, Predicate<View> check) {
        View root = a.getWindow().getDecorView();
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        do {
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(16));
            root.measure(
                    View.MeasureSpec.makeMeasureSpec(390, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(844, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, 390, 844);
            root.getViewTreeObserver().dispatchOnPreDraw();
            View found = find(root, check);
            if (found != null) return found;
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(5));
        } while (System.nanoTime() < until);
        StringBuilder labels = new StringBuilder();
        find(
                root,
                v -> {
                    if (v instanceof TextView) {
                        String s = ((TextView) v).getText().toString();
                        labels.append(s.substring(0, Math.min(50, s.length()))).append("; ");
                    }
                    return false;
                });
        throw new AssertionError(
                "Expected control not shown in " + a.getClass().getSimpleName() + ": " + labels);
    }

    private static View find(View view, Predicate<View> match) {
        if (view.getVisibility() != View.VISIBLE) return null;
        if (view.isEnabled() && match.test(view)) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View result = find(group.getChildAt(i), match);
                if (result != null) return result;
            }
        }
        return null;
    }
}
