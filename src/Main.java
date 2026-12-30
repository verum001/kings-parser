package offline.kings;

import static android.provider.DocumentsContract.*;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public class Main extends Activity {
  static final int GOLD = 0xffe6bb68,
      CREAM = 0xfff4dbab,
      MUTED = 0xffcfb997,
      BLACK = 0xff100e0b,
      BROWN = 0xff241c12;
  static final String DIR = "Documents/king's parser/";
  static final String WRITE = android.Manifest.permission.WRITE_EXTERNAL_STORAGE;

  boolean needsPermission() {
    return Build.VERSION.SDK_INT < 29
        && checkSelfPermission(WRITE) != android.content.pm.PackageManager.PERMISSION_GRANTED;
  }

  public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
    super.onRequestPermissionsResult(code, permissions, results);
    if (code != 42) return;
    if (results.length == 0 || results[0] != 0 || needsPermission()) {
      fail("Storage permission denied. Allow storage in Settings and tap Search again.");
    } else if (input != null) {
      refresh();
      start();
    }
  }

  final ExecutorService worker = Executors.newSingleThreadExecutor();
  SharedPreferences prefs;
  Uri input;
  String filename;
  LinearLayout page, rows;
  TextView selected, log, status, total;
  Button choose, search;
  ProgressBar bar;
  ScrollView terminal;
  boolean busy;

  int dp(int d) {
    return Math.round(d * getResources().getDisplayMetrics().density);
  }

  LinearLayout box(boolean vertical) {
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(vertical ? 1 : 0);
    l.setGravity(Gravity.CENTER_VERTICAL);
    return l;
  }

  void add(LinearLayout parent, View child, int h, int gap) {
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, h < 0 ? h : dp(h));
    lp.topMargin = dp(gap);
    parent.addView(child, lp);
  }

  void flex(LinearLayout l, View v) {
    l.addView(v, new LinearLayout.LayoutParams(0, -2, 1));
  }

  GradientDrawable bg(int color, int border) {
    GradientDrawable g = new GradientDrawable();
    g.setColor(color);
    g.setCornerRadius(dp(10));
    g.setStroke(dp(1), border);
    return g;
  }

  TextView label(String t, int size, int color) {
    TextView v = new TextView(this);
    v.setText(t);
    v.setTextSize(size);
    v.setTextColor(color);
    return v;
  }

  TextView head(String s, int size) {
    TextView v = label(s, size, CREAM);
    v.setTypeface(Typeface.SERIF, Typeface.BOLD);
    return v;
  }

  Button button(String text, int icon) {
    Button b = new Button(this);
    b.setText(text);
    b.setAllCaps(false);
    b.setTextSize(16);
    b.setTypeface(Typeface.DEFAULT_BOLD);
    b.setMinHeight(dp(50));
    b.setPadding(dp(16), dp(10), dp(16), dp(10));
    Drawable d = getDrawable(icon).mutate();
    d.setBounds(0, 0, dp(22), dp(22));
    b.setCompoundDrawables(d, null, null, null);
    add(page, b, -2, 5);
    return b;
  }

  void style(Button b, boolean filled) {
    int tint = filled ? BLACK : GOLD;
    b.setTextColor(tint);
    b.getCompoundDrawables()[0].setTint(tint);
    GradientDrawable g = bg(0xff352818, 0xff957038);
    if (filled) g.setColors(new int[] {0xfff1cc82, 0xffbe8d40});
    b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55ffffff), g, null));
  }

  public void onCreate(Bundle state) {
    super.onCreate(state);
    prefs = getSharedPreferences("files", 0);
    ScrollView main = new ScrollView(this);
    main.setBackgroundColor(0xff19150f);
    main.setOnApplyWindowInsetsListener(
        (v, i) -> {
          v.setPadding(0, i.getSystemWindowInsetTop(), 0, i.getSystemWindowInsetBottom());
          return i.consumeSystemWindowInsets();
        });
    page = box(true);
    page.setPadding(dp(16), dp(10), dp(16), dp(20));
    main.addView(page);
    setContentView(main);
    TextView title = head("King’s Parser", 23);
    Drawable crown = getDrawable(getApplicationInfo().icon);
    crown.setBounds(0, 0, dp(32), dp(32));
    title.setCompoundDrawables(crown, null, null, null);
    title.setCompoundDrawablePadding(dp(5));
    add(page, title, -2, 0);
    add(page, label("Select a Russian document • TXT, DOC or DOCX", 13, MUTED), -2, 6);
    choose = button("Choose input file", android.R.drawable.ic_menu_agenda);
    selected = label("No file selected", 13, CREAM);
    add(page, selected, -2, 5);
    add(page, label("Find explicit RST references and export KJV verses.", 13, MUTED), -2, 12);
    search = button("Search", android.R.drawable.ic_menu_search);
    LinearLayout panel = box(true);
    panel.setBackground(bg(BLACK, 0xff59472e));
    panel.setPadding(dp(12), dp(9), dp(12), dp(10));
    add(page, panel, -2, 12);
    add(panel, label("PROGRESS", 11, GOLD), -2, 0);
    status = head("Ready", 17);
    status.setAccessibilityLiveRegion(1);
    add(panel, status, -2, 4);
    terminal = new ScrollView(this);
    log = label("› Choose an input file to begin.", 12, CREAM);
    log.setTypeface(Typeface.MONOSPACE);
    terminal.addView(log);
    add(panel, terminal, 66, 4);
    terminal.setOnTouchListener(
        (v, e) -> {
          v.getParent().requestDisallowInterceptTouchEvent(true);
          return false;
        });
    bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
    bar.setMax(6);
    bar.setProgressTintList(ColorStateList.valueOf(GOLD));
    add(panel, bar, 10, 5);
    LinearLayout list = box(true);
    list.setBackground(bg(BROWN, 0xff59472e));
    list.setPadding(dp(10), dp(10), dp(10), dp(8));
    add(page, list, -2, 12);
    LinearLayout heading = box(false);
    flex(heading, head("Manage outputs", 19));
    total = label("0 files", 12, MUTED);
    heading.addView(total);
    add(list, heading, -2, 0);
    add(list, label("Open, share or delete saved KJV files.", 13, MUTED), -2, 1);
    rows = box(true);
    ScrollView scroll = new ScrollView(this);
    scroll.addView(rows);
    add(list, scroll, 190, 6);
    scroll.setOnTouchListener(
        (v, e) -> {
          if (v.canScrollVertically(1) || v.canScrollVertically(-1))
            v.getParent().requestDisallowInterceptTouchEvent(true);
          return false;
        });
    choose.setOnClickListener(
        v ->
            launch(
                new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*"),
                1));
    search.setOnClickListener(
        v -> {
          if (needsPermission()) requestPermissions(new String[] {WRITE}, 42);
          else start();
        });
    if (state != null && state.getString("input") != null) {
      input = Uri.parse(state.getString("input"));
      filename = state.getString("filename");
      selected.setText(filename);
    }
    controls(false);
    refresh();
  }

  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    if (input != null) {
      b.putString("input", input.toString());
      b.putString("filename", filename);
    }
  }

  void controls(boolean running) {
    busy = running;
    choose.setEnabled(!running);
    search.setEnabled(!running && input != null);
    style(choose, input == null);
    style(search, input != null);
  }

  void launch(Intent i, int request) {
    try {
      startActivityForResult(i, request);
    } catch (Exception e) {
      fail("Android file picker unavailable.");
    }
  }

  void fail(String msg) {
    status.setText("Review");
    log.setText(msg);
    bar.setProgress(0);
    controls(false);
  }

  String name(Uri u) throws IOException {
    try (Cursor c =
        getContentResolver()
            .query(u, new String[] {OpenableColumns.DISPLAY_NAME}, Bundle.EMPTY, null)) {
      if (c == null || !c.moveToFirst() || c.isNull(0))
        throw new IOException("Cannot read file name.");
      return c.getString(0);
    }
  }

  protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (request != 1 || result != RESULT_OK || data == null || data.getData() == null) return;
    Uri u = data.getData();
    try {
      String n = name(u);
      input = u;
      filename = n;
      selected.setText("▤  " + n);
      status.setText("Ready");
      bar.setProgress(0);
      log.setText("› Tap Search to begin.\n› Duplicate verses are skipped.");
      controls(false);
    } catch (Exception e) {
      fail("Access unavailable. Select the file again.");
    }
  }

  void step(int n, String msg) {
    runOnUiThread(
        () -> {
          bar.setProgress(n);
          log.append("\n› " + msg);
          terminal.post(() -> terminal.fullScroll(View.FOCUS_DOWN));
        });
  }

  void start() {
    controls(true);
    status.setText("♔  🔍  Searching…");
    log.setText("› Opening document");
    bar.setProgress(0);
    Uri src = input;
    String n = filename;
    worker.execute(
        () -> {
          boolean writing = false;
          try {
            String text;
            try (InputStream in = getContentResolver().openInputStream(src)) {
              text = Input.load(n, in);
            }
            Engine.Result r = new Engine(getAssets()::open).search(text, true, this::step);
            StringBuilder notes = new StringBuilder();
            if (!r.warnings.isEmpty()) {
              notes.append("Review ").append(r.warnings.size()).append(" skipped:\n");
              for (int j = 0; j < Math.min(100, r.warnings.size()); j++)
                notes.append(r.warnings.get(j)).append('\n');
              if (r.warnings.size() > 100) notes.append("Showing first 100.\n");
            }
            if (r.count == 0) {
              runOnUiThread(
                  () ->
                      fail(
                          notes.length() == 0
                              ? "No explicit references found. Try Ин. 3:16."
                              : notes.toString()));
              return;
            }
            writing = true;
            step(5, "Saving " + r.count + " verses");
            String saved = save(n, r.output.toString());
            String summary =
                "Saved "
                    + r.count
                    + " verses • "
                    + r.duplicates
                    + " repeats skipped\nFind output at /sdcard/Documents/king's parser/\n"
                    + saved
                    + "\n"
                    + notes;
            runOnUiThread(
                () -> {
                  bar.setProgress(6);
                  status.setText(
                      r.warnings.isEmpty() ? "✓ Done" : "✓ Done • Review skipped references");
                  log.setText(summary);
                  terminal.post(() -> terminal.scrollTo(0, 0));
                  controls(false);
                  refresh();
                });
          } catch (Exception e) {
            boolean reset =
                writing && (e instanceof SecurityException || e instanceof FileNotFoundException);
            runOnUiThread(
                () -> {
                  String msg = e instanceof IOException ? e.getMessage() : null;
                  fail(
                      reset
                          ? "Cannot write Documents/king's parser. Check storage access."
                          : msg == null ? "Check file access and available storage." : msg);
                });
          }
        });
  }

  String save(String n, String text) throws Exception {
    String base = n.replaceFirst("\\.[^.]*$", "").replaceAll("[^\\p{L}\\p{N} _-]", "_").trim();
    if (base.isEmpty()) base = "verses";
    String out =
        base.substring(0, Math.min(base.length(), 45))
            + "_KJV_"
            + UUID.randomUUID().toString().substring(0, 8)
            + ".txt";
    ContentResolver cr = getContentResolver();
    ContentValues values = new ContentValues();
    values.put(MediaStore.MediaColumns.DISPLAY_NAME, out);
    values.put(MediaStore.MediaColumns.MIME_TYPE, "text/plain");
    boolean modern = Build.VERSION.SDK_INT >= 29;
    if (modern) {
      values.put(MediaStore.MediaColumns.RELATIVE_PATH, DIR);
      values.put(MediaStore.MediaColumns.IS_PENDING, 1);
    } else {
      File folder = new File(Environment.getExternalStorageDirectory(), DIR);
      if (!folder.mkdirs() && !folder.isDirectory()) throw new IOException("Cannot create " + DIR);
      File dest = new File(folder, out);
      if (dest.exists()) throw new IOException("Name in use. Tap Search to retry.");
      values.put(MediaStore.MediaColumns.DATA, dest.getAbsolutePath());
    }
    Uri u =
        cr.insert(MediaStore.Files.getContentUri(modern ? "external_primary" : "external"), values);
    if (u == null) throw new IOException("Could not create output. Check folder access.");
    try {
      byte[] bytes = text.getBytes("UTF-8");
      try (OutputStream stream = cr.openOutputStream(u, "w")) {
        stream.write(bytes);
      }
      try (InputStream verify = cr.openInputStream(u)) {
        if (!Arrays.equals(bytes, Input.read(verify, bytes.length)))
          throw new IOException("Saved file verification failed.");
      }
      if (modern) {
        values.clear();
        values.put(MediaStore.MediaColumns.IS_PENDING, 0);
        if (cr.update(u, values, null, null) != 1)
          throw new IOException("Could not publish output.");
      }
      String actual = name(u);
      prefs.edit().putString("file:" + u, actual).apply();
      return actual;
    } catch (Exception e) {
      try {
        cr.delete(u, null, null);
      } catch (Exception ignored) {
      }
      throw e;
    }
  }

  void refresh() {
    rows.removeAllViews();
    int count = 0;
    if (!needsPermission())
      for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
        if (!entry.getKey().startsWith("file:")) continue;
        Uri u = Uri.parse(entry.getKey().substring(5));
        try (Cursor c =
            getContentResolver()
                .query(
                    u,
                    new String[] {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE},
                    Bundle.EMPTY,
                    null)) {
          if (c != null && c.moveToFirst() && entry.getValue().equals(c.getString(0))) {
            row(u, c.getString(0), c.getLong(1));
            count++;
          }
        } catch (RuntimeException unavailable) {
          /* File may have been removed outside the app. */
        }
      }
    total.setText(count + " file" + (count == 1 ? "" : "s"));
    if (count == 0) add(rows, label("New outputs appear here automatically.", 13, MUTED), -2, 16);
  }

  void icon(LinearLayout l, int id, int color, String desc, View.OnClickListener click) {
    ImageButton b = new ImageButton(this);
    b.setImageResource(id);
    b.setColorFilter(color);
    b.setContentDescription(desc);
    b.setBackgroundResource(android.R.drawable.list_selector_background);
    b.setOnClickListener(click);
    l.addView(b, dp(48), dp(48));
  }

  void row(Uri u, String n, long size) {
    LinearLayout l = box(false);
    add(rows, l, -2, 3);
    TextView file =
        label(n + "\n" + android.text.format.Formatter.formatFileSize(this, size), 14, CREAM);
    file.setGravity(Gravity.CENTER_VERTICAL);
    file.setMinHeight(dp(52));
    file.setOnClickListener(v -> send(u, false));
    flex(l, file);
    icon(l, android.R.drawable.ic_menu_share, GOLD, "Share " + n, v -> send(u, true));
    icon(
        l,
        android.R.drawable.ic_menu_delete,
        0xffedac95,
        "Delete " + n,
        v ->
            new AlertDialog.Builder(this)
                .setTitle("Delete file?")
                .setMessage(n)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(
                    "Delete",
                    (d, w) -> {
                      try {
                        if (getContentResolver().delete(u, null, null) != 1)
                          throw new IOException();
                        prefs.edit().remove("file:" + u).apply();
                        refresh();
                      } catch (Exception e) {
                        Toast.makeText(this, "Could not delete file.", Toast.LENGTH_LONG).show();
                      }
                    })
                .show());
  }

  void send(Uri u, boolean share) {
    Intent i =
        share
            ? new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, u)
            : new Intent(Intent.ACTION_VIEW).setDataAndType(u, "text/plain");
    i.setClipData(ClipData.newRawUri("KJV", u));
    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    try {
      startActivity(share ? Intent.createChooser(i, "Share KJV text") : i);
    } catch (Exception e) {
      Toast.makeText(this, "No compatible app available.", Toast.LENGTH_LONG).show();
    }
  }

  protected void onDestroy() {
    worker.shutdown();
    super.onDestroy();
  }
}
