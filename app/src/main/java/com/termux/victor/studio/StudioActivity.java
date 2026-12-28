package com.termux.victor.studio;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.Editable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Private editor. No terminal execution or automatic speech submission. */
public final class StudioActivity extends Activity {
    private static final int OPEN = 1, SAVE = 2, DICTATE = 3;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private LinearLayout root;
    private EditText editor;
    private TextView position;
    private TextToSpeech speech;
    private boolean ready, dirty, busy;
    private File home, active;
    private StudioProject workspace;
    private String original;
    private volatile Process running;
    private volatile boolean closed;
    private String query = "";

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xff0b0f1a);
        int pad = (int) (10 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);
        position = new TextView(this);
        position.setTextColor(0xff00e5ff);
        position.setTextSize(17);
        root.addView(position);
        home = new File(getFilesDir(), "home");
        try { home = home.getCanonicalFile(); }
        catch (IOException e) { message("Workspace unavailable"); finish(); return; }
        workspace = new StudioProject(home);
        LinearLayout projects = row();
        action(projects, "Project", v -> browse(active == null ? home : active.getParentFile()));
        action(projects, "Save", v -> {
            if (active == null) message("Use Save copy for external documents");
            else source(active, true);
        });
        action(projects, "Gradle", v -> gradle());
        action(projects, "Complete", v -> suggest());
        LinearLayout files = row();
        action(files, "Open", v -> confirm(() -> launch(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), OPEN)));
        action(files, "Save copy", v -> launch(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain")
                .putExtra(Intent.EXTRA_TITLE, "notes.txt"), SAVE));
        action(files, "Find", v -> search(false));
        action(files, "Next", v -> { if (query.isEmpty()) search(false); else locate(); });
        action(files, "Go to line", v -> search(true));
        action(files, "Indent", v -> insert("    "));

        editor = new EditText(this) {
            @Override protected void onSelectionChanged(int start, int end) {
                super.onSelectionChanged(start, end);
                if (editor != null) status();
            }
        };
        editor.setTypeface(Typeface.MONOSPACE);
        editor.setTextSize(15);
        editor.setTextColor(0xffedf5ff);
        editor.setHintTextColor(0xff98afc9);
        editor.setHint("Open UTF-8 code or type a script here");
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        editor.setHorizontallyScrolling(true);
        editor.setFilters(new InputFilter[]{new InputFilter.LengthFilter(StudioText.LIMIT)});
        root.addView(editor, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout audio = row();
        action(audio, "Dictate", v -> new AlertDialog.Builder(this)
                .setMessage("Your speech provider may send audio online even when offline recognition is requested. Continue?")
                .setPositiveButton("Dictate", (d, i) -> launch(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true), DICTATE))
                .setNegativeButton("Cancel", null).show());
        action(audio, "Read", v -> readSelection());
        action(audio, "Stop", v -> speech.stop());
        action(audio, "Voice", v -> voices());
        action(audio, "Speed", v -> new AlertDialog.Builder(this).setTitle("Reading speed")
                .setItems(new String[]{"0.75×", "1×", "1.25×", "1.5×"},
                        (d, i) -> speech.setSpeechRate(0.75f + i * 0.25f)).show());
        setContentView(root);
        speech = new TextToSpeech(this, result -> ready = result == TextToSpeech.SUCCESS);
        if (saved != null) {
            editor.setText(saved.getString("text", ""));
            editor.setSelection(Math.max(0, saved.getInt("start")), Math.max(0, saved.getInt("end")));
            String path = saved.getString("path");
            if (path != null) {
                active = new File(path);
                original = saved.getString("original");
            }
            dirty = saved.getBoolean("dirty");
            query = saved.getString("query", "");
        }
        editor.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) { dirty = true; status(); recolor(); }
        });
        status();
        recolor();
    }

    private void status() {
        String text = editor.getText().toString();
        int cursor = Math.max(0, Math.min(text.length(), editor.getSelectionStart()));
        int line = 1;
        for (int i = 0; i < cursor; i++) if (text.charAt(i) == '\n') line++;
        position.setText((active == null ? "Code & Voice" : active.getName()) + "   •   Ln " + line + "   Col " +
                (cursor - text.lastIndexOf('\n', cursor - 1)) + (dirty ? "   *" : ""));
    }

    private LinearLayout row() {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        LinearLayout layout = new LinearLayout(this);
        scroll.addView(layout);
        root.addView(scroll);
        return layout;
    }

    private void action(LinearLayout row, String name, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(name);
        button.setTextColor(name.equals("Stop") ? 0xffff2bd6 : 0xff00e5ff);
        button.setBackgroundColor(0xff152236);
        button.setOnClickListener(v -> { if (!busy) listener.onClick(v); });
        row.addView(button);
    }

    private void launch(Intent intent, int request) {
        if (speech != null) speech.stop();
        try { startActivityForResult(intent, request); }
        catch (ActivityNotFoundException | SecurityException e) { message("No available provider"); }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null) return;
        if (request == DICTATE) {
            ArrayList<String> words = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (words != null && !words.isEmpty() && words.get(0) != null) insert(words.get(0));
            return;
        }
        Uri uri = data.getData();
        if (uri == null || !"content".equals(uri.getScheme()) || (request != OPEN && request != SAVE)) return;
        String snapshot = editor.getText().toString();
        busy = true;
        editor.setEnabled(false);
        worker.execute(() -> {
            try {
                if (request == OPEN) {
                    try (InputStream input = getContentResolver().openInputStream(uri)) {
                        String text = StudioText.read(input);
                        runOnUiThread(() -> { active = null; original = null; complete(text, true, "Opened"); });
                    }
                } else {
                    try (OutputStream output = getContentResolver().openOutputStream(uri, "wt")) {
                        if (output == null) throw new IOException();
                        output.write(snapshot.getBytes(StandardCharsets.UTF_8));
                    }
                    runOnUiThread(() -> complete(null, active == null, "Copy saved"));
                }
            } catch (IOException | RuntimeException e) {
                runOnUiThread(() -> complete(null, false, request == OPEN ?
                        "Cannot open. Choose UTF-8 text up to 64 KiB." : "Save failed. Keep this draft open."));
            }
        });
    }

    private void complete(String text, boolean success, String notice) {
        if (isDestroyed() || isFinishing()) return;
        busy = false;
        editor.setEnabled(true);
        if (text != null) editor.setText(text);
        if (success) dirty = false;
        status();
        message(notice);
    }

    private void insert(String text) {
        int a = editor.getSelectionStart(), b = editor.getSelectionEnd();
        if (editor.length() - Math.abs(b - a) + text.length() > StudioText.LIMIT) {
            message("Editor limit reached");
            return;
        }
        editor.getText().replace(Math.min(a,b), Math.max(a,b), text);
    }

    private final Runnable highlight = () -> {
        Editable buffer = editor.getText();
        for (Tint old : buffer.getSpans(0, buffer.length(), Tint.class)) buffer.removeSpan(old);
        if (active == null || !active.getName().matches(".*\\.(kt|kts|java|gradle)")) return;
        StudioCode.scan(buffer.toString(), (a,b,color) -> buffer.setSpan(new Tint(color), a, b,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE), null);
    };

    private static final class Tint extends android.text.style.ForegroundColorSpan {
        Tint(int color) { super(color); }
    }

    private void recolor() {
        editor.removeCallbacks(highlight);
        editor.postDelayed(highlight, 220);
    }

    private void suggest() {
        String text = editor.getText().toString();
        int cursor = editor.getSelectionEnd();
        if (cursor < 0 || cursor != editor.getSelectionStart()) { message("Place the cursor after a prefix"); return; }
        String[] words = StudioCode.suggest(text, cursor);
        if (words.length == 0) { message("No matching keywords or names"); return; }
        int from = StudioCode.start(text, cursor);
        int end = cursor;
        while (end < text.length() && Character.isJavaIdentifierPart(text.charAt(end))) end++;
        final int to = end;
        new AlertDialog.Builder(this).setTitle("Complete identifier").setItems(words, (d,i) -> {
            if (text.length() - (to - from) + words[i].length() > StudioText.LIMIT) {
                message("Editor limit reached");
                return;
            }
            editor.getText().replace(from, to, words[i]);
            editor.setSelection(from + words[i].length());
        }).show();
    }

    private void newFile(File folder) {
        EditText name = new EditText(this);
        name.setSingleLine();
        name.setHint("Example.kt");
        new AlertDialog.Builder(this).setTitle("New file in " + folder.getName()).setView(name)
                .setNegativeButton("Cancel", null).setPositiveButton("Create", (d,i) -> {
                    String filename = name.getText().toString();
                    confirm(() -> {
                        busy = true;
                        editor.setEnabled(false);
                        worker.execute(() -> {
                            try {
                                File created = workspace.create(folder, filename);
                                runOnUiThread(() -> {
                                    active = created;
                                    original = "";
                                    complete("", true, created.getName());
                                });
                            } catch (IOException e) {
                                runOnUiThread(() -> complete(null, false, e.getMessage()));
                            }
                        });
                    });
                }).show();
    }

    private void browse(File folder) {
        busy = true;
        worker.execute(() -> {
            try {
                File[] files = workspace.children(folder);
                boolean up = !folder.equals(home);
                String[] names = new String[files.length + (up ? 1 : 0)];
                if (up) names[0] = "../";
                for (int i = 0; i < files.length; i++)
                    names[i + (up ? 1 : 0)] = files[i].getName() + (files[i].isDirectory() ? "/" : "");
                runOnUiThread(() -> {
                    busy = false;
                    if (isDestroyed() || isFinishing()) return;
                    new AlertDialog.Builder(this).setTitle("~" + folder.getPath().substring(home.getPath().length()))
                            .setItems(names, (d, index) -> {
                                if (up && index == 0) { browse(folder.getParentFile()); return; }
                                File file = files[index - (up ? 1 : 0)];
                                if (file.isDirectory()) browse(file);
                                else confirm(() -> source(file, false));
                            }).setNeutralButton("New file", (d,i) -> newFile(folder))
                            .setNegativeButton("Close", null).show();
                });
            } catch (IOException e) { runOnUiThread(() -> complete(null, false, e.getMessage())); }
        });
    }

    private void source(File file, boolean save) {
        busy = true;
        editor.setEnabled(false);
        String snapshot = editor.getText().toString();
        String previous = original;
        worker.execute(() -> {
            try {
                if (save) workspace.save(file, previous, snapshot);
                String result = save ? snapshot : workspace.read(file);
                runOnUiThread(() -> {
                    active = file;
                    original = result;
                    complete(save ? null : result, true, file.getName());
                });
            } catch (IOException e) {
                runOnUiThread(() -> complete(null, false, "Check UTF-8 and 64 KiB limit. " + e.getMessage()));
            }
        });
    }

    private void gradle() {
        if (active == null || dirty) { message("Open a project file and save edits first"); return; }
        try {
            File folder = workspace.project(active.getParentFile());
            new AlertDialog.Builder(this).setTitle("Gradle task").setItems(StudioProject.TASKS, (d,i) -> {
                String task = StudioProject.TASKS[i];
                new AlertDialog.Builder(this).setTitle("Run " + task + "?")
                        .setMessage(folder + "\n\nThis executes project code with VictorSuite permissions and may download dependencies. Only build trusted projects.")
                        .setPositiveButton("Run", (dialog, which) -> build(folder, task))
                        .setNegativeButton("Cancel", null).show();
            }).show();
        } catch (IOException e) { message(e.getMessage()); }
    }

    private void build(File folder, String task) {
        TextView output = new TextView(this);
        output.setTypeface(Typeface.MONOSPACE);
        output.setTextIsSelectable(true);
        output.setText("Starting Gradle…");
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(output);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(task).setView(scroll)
                .setPositiveButton("Close", null).setCancelable(false).show();
        java.util.concurrent.atomic.AtomicBoolean cancelled = new java.util.concurrent.atomic.AtomicBoolean();
        dialog.setOnDismissListener(d -> {
            cancelled.set(true);
            Process process = running;
            if (process != null) process.destroy();
        });
        worker.execute(() -> {
            StringBuilder tail = new StringBuilder();
            try {
                if (cancelled.get()) return;
                Process process = workspace.start(folder, task, new File(getFilesDir(), "usr"));
                running = process;
                if (cancelled.get() || closed) { process.destroy(); return; }
                process.getOutputStream().close();
                try (java.io.Reader reader = new java.io.InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8)) {
                    char[] chunk = new char[2048];
                    int count;
                    long last = 0;
                    while ((count = reader.read(chunk)) != -1) {
                        tail.append(chunk, 0, count);
                        if (tail.length() > 24000) tail.delete(0, tail.length() - 24000);
                        long now = android.os.SystemClock.elapsedRealtime();
                        if (now - last > 250) {
                            last = now;
                            String update = tail.toString();
                            runOnUiThread(() -> output.setText(update));
                        }
                    }
                }
                tail.insert(0, "Gradle exit " + process.waitFor() + "\n");
            } catch (IOException | InterruptedException e) {
                tail.insert(0, "Build interrupted or unavailable. " + e.getMessage() + "\n");
            } finally {
                if (running != null) running.destroy();
                running = null;
            }
            runOnUiThread(() -> output.setText(tail.toString()));
        });
    }

    private void search(boolean line) {
        EditText value = new EditText(this);
        if (line) value.setInputType(InputType.TYPE_CLASS_NUMBER);
        else value.setText(query);
        new AlertDialog.Builder(this).setTitle(line ? "Go to line" : "Find text").setView(value)
                .setPositiveButton("Go", (d, i) -> {
                    String input = value.getText().toString();
                    if (!line) { query = input; locate(); return; }
                    try {
                        int offset = StudioText.lineStart(editor.getText().toString(), Integer.parseInt(input));
                        if (offset >= 0) { editor.setSelection(offset); return; }
                    } catch (NumberFormatException ignored) {}
                    message("Line unavailable");
                }).setNegativeButton("Cancel", null).show();
    }

    private void locate() {
        int offset = StudioText.find(editor.getText().toString(), query, editor.getSelectionEnd());
        if (offset < 0) message("No match");
        else editor.setSelection(offset, offset + query.length());
    }

    private void voices() {
        Set<Voice> available = ready ? speech.getVoices() : null;
        ArrayList<Voice> local = new ArrayList<>();
        if (available != null) for (Voice voice : available)
            if (!voice.isNetworkConnectionRequired()) local.add(voice);
        if (local.isEmpty()) { message("No offline voices available"); return; }
        Collections.sort(local, (a,b) -> a.getName().compareTo(b.getName()));
        String[] labels = new String[local.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = local.get(i).getName();
        new AlertDialog.Builder(this).setTitle("Offline voice").setItems(labels, (d,i) -> {
            if (speech.setVoice(local.get(i)) != TextToSpeech.SUCCESS) message("Voice unavailable");
        }).show();
    }

    private void readSelection() {
        Voice voice = ready ? speech.getVoice() : null;
        if (voice == null || voice.isNetworkConnectionRequired()) { voices(); return; }
        int a = editor.getSelectionStart(), b = editor.getSelectionEnd();
        String text = editor.getText().toString();
        if (a != b) text = text.substring(Math.min(a,b), Math.max(a,b));
        if (text.trim().isEmpty() || text.length() > TextToSpeech.getMaxSpeechInputLength()) {
            message("Select 1–" + TextToSpeech.getMaxSpeechInputLength() + " characters to read");
            return;
        }
        if (speech.speak(text, TextToSpeech.QUEUE_FLUSH, null, "preview") == TextToSpeech.ERROR)
            message("Speech unavailable");
    }

    private void message(String text) { Toast.makeText(this, text, Toast.LENGTH_LONG).show(); }

    private void confirm(Runnable proceed) {
        if (!dirty) { proceed.run(); return; }
        new AlertDialog.Builder(this).setMessage("Discard unsaved edits?")
                .setPositiveButton("Discard", (d,i) -> proceed.run()).setNegativeButton("Cancel", null).show();
    }

    @Override public void onBackPressed() { if (!busy) confirm(this::finish); }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("text", editor.getText().toString());
        state.putInt("start", editor.getSelectionStart());
        state.putInt("end", editor.getSelectionEnd());
        state.putBoolean("dirty", dirty);
        state.putString("query", query);
        if (active != null) {
            state.putString("path", active.getPath());
            state.putString("original", original);
        }
    }

    @Override protected void onStop() { if (speech != null) speech.stop(); super.onStop(); }

    @Override protected void onDestroy() {
        if (speech != null) speech.shutdown();
        if (editor != null) editor.removeCallbacks(highlight);
        closed = true;
        Process process = running;
        if (process != null) process.destroy();
        worker.shutdownNow();
        super.onDestroy();
    }
}
