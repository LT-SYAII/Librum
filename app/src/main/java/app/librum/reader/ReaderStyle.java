package app.librum.reader;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

final class ReaderStyle {
    private static final String[] PALETTES = {"Follow device", "Paper", "Sepia", "Night"};
    private static final String[] FACES = {"Serif", "Sans serif", "Monospace"};
    private static final String[] SPACING = {"Compact", "Book", "Open"};
    private static final String[] FLOW = {"Scroll", "Turn pages"};
    private final SharedPreferences prefs;
    int palette, face, size, spacing, flow, zoom;

    ReaderStyle(Context c) {
        prefs = c.getSharedPreferences("reader", 0);
        palette = prefs.getInt("palette", 0);
        face = prefs.getInt("face", 0);
        size = prefs.getInt("size", 20);
        spacing = prefs.getInt("spacing", 1);
        flow = prefs.getInt("flow", 0);
        zoom = prefs.getInt("zoom", 0);
    }

    boolean dark(Context c) {
        return palette == 3
                || palette == 0
                        && (c.getResources().getConfiguration().uiMode
                                        & Configuration.UI_MODE_NIGHT_MASK)
                                == Configuration.UI_MODE_NIGHT_YES;
    }

    int background(Context c) {
        return dark(c) ? 0xff172320 : palette == 2 ? 0xfff2e4c6 : PaperActivity.PAPER;
    }

    int ink(Context c) {
        return dark(c) ? 0xffe2e8dd : palette == 2 ? 0xff453525 : PaperActivity.INK;
    }

    int quiet(Context c) {
        return dark(c) ? 0xffafc6b8 : palette == 2 ? 0xff685740 : PaperActivity.MUTED;
    }

    int line(Context c) {
        return dark(c) ? 0xff3a4b43 : palette == 2 ? 0xffd1bd98 : PaperActivity.LINE;
    }

    int accent(Context c) {
        return dark(c) ? PaperActivity.LIME : PaperActivity.PINE;
    }

    Typeface typeface() {
        return face == 0
                ? PaperActivity.SERIF
                : face == 1 ? Typeface.SANS_SERIF : Typeface.MONOSPACE;
    }

    float leading() {
        return spacing == 0 ? 1.05f : spacing == 1 ? 1.3f : 1.6f;
    }

    void edit(PaperActivity a, boolean pdf, Runnable apply) {
        ScrollView scroll = new ScrollView(a);
        LinearLayout form = a.column();
        a.pad(form, 24, 12, 24, 8);
        scroll.addView(form);
        Spinner paletteField = choice(a, form, "Page color", PALETTES, palette);
        Spinner flowField, faceField, spaceField, zoomField;
        SeekBar sizeField = new SeekBar(a);
        if (pdf) {
            flowField = faceField = spaceField = null;
            zoomField =
                    choice(a, form, "PDF zoom", new String[] {"Fit width", "Double width"}, zoom);
            a.add(
                    form,
                    a.type(
                            "PDF pages keep their printed type and colors.",
                            14,
                            PaperActivity.MUTED,
                            null),
                    -1,
                    -2);
        } else {
            zoomField = null;
            flowField = choice(a, form, "Reading flow", FLOW, flow);
            faceField = choice(a, form, "Typeface", FACES, face);
            spaceField = choice(a, form, "Line spacing", SPACING, spacing);
            TextView value =
                    a.type(
                            "Text size: " + size + " sp",
                            14,
                            PaperActivity.INK,
                            PaperActivity.MEDIUM);
            a.add(form, value, -1, -2);
            sizeField.setMax(22);
            sizeField.setProgress(size - 14);
            sizeField.setContentDescription("Text size");
            a.add(form, sizeField, -1, 48);
            sizeField.setOnSeekBarChangeListener(
                    new SeekBar.OnSeekBarChangeListener() {
                        public void onProgressChanged(SeekBar bar, int n, boolean user) {
                            value.setText("Text size: " + (n + 14) + " sp");
                        }

                        public void onStartTrackingTouch(SeekBar bar) {}

                        public void onStopTrackingTouch(SeekBar bar) {}
                    });
        }
        new AlertDialog.Builder(a)
                .setTitle("Reading settings")
                .setView(scroll)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(
                        "Apply",
                        (d, i) -> {
                            palette = paletteField.getSelectedItemPosition();
                            if (pdf) zoom = zoomField.getSelectedItemPosition();
                            else {
                                flow = flowField.getSelectedItemPosition();
                                face = faceField.getSelectedItemPosition();
                                spacing = spaceField.getSelectedItemPosition();
                                size = 14 + sizeField.getProgress();
                            }
                            prefs.edit()
                                    .putInt("palette", palette)
                                    .putInt("face", face)
                                    .putInt("flow", flow)
                                    .putInt("size", size)
                                    .putInt("spacing", spacing)
                                    .putInt("zoom", zoom)
                                    .apply();
                            apply.run();
                        })
                .show();
    }

    private Spinner choice(
            PaperActivity a, LinearLayout form, String label, String[] options, int current) {
        TextView title = a.type(label, 14, PaperActivity.INK, PaperActivity.MEDIUM);
        a.add(form, title, -1, -2);
        Spinner spinner = new Spinner(a);
        spinner.setId(View.generateViewId());
        title.setLabelFor(spinner.getId());
        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(a, android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setSelection(current);
        a.add(form, spinner, -1, 48);
        a.gap(form, 5);
        return spinner;
    }
}
