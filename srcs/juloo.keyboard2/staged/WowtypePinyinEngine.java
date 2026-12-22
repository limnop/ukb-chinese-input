package juloo.keyboard2.staged;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Android adapter for the vendored WowType Rust pinyin engine. */
public final class WowtypePinyinEngine
{
  private static final String LEXICON_ASSET = "wowtype_lexicon.tsv";
  private static volatile long _engine = 0;
  private static boolean _loading = false;
  private static Runnable _on_ready;
  private static String _history_path;
  private static String _user_dict_path;
  private static SharedPreferences _prefs;
  private static ComponentLookup _components;
  private static String _last_context;
  private static boolean _configured = false;
  private static boolean _last_fuzzy;
  private static boolean _last_typo_correction;

  static
  {
    try { System.loadLibrary("wowtype_jni"); }
    catch (UnsatisfiedLinkError e) { android.util.Log.e("WowType", "Native library unavailable", e); }
  }

  private WowtypePinyinEngine() {}

  /** Prepare the data and native engine off the keyboard thread. */
  public static void preload(final Context context)
  {
    preload(context, null);
  }

  public static synchronized void preload(final Context context, Runnable onReady)
  {
    if (Pinyin.engine != null) return;
    if (onReady != null) _on_ready = onReady;
    if (_loading) return;
    _loading = true;
    final Context app = context.getApplicationContext();
    new Thread(new Runnable()
        {
          @Override public void run()
          {
            try
            {
              File data_dir = new File(app.getFilesDir(), "wowtype");
              if (!data_dir.exists() && !data_dir.mkdirs())
                throw new IOException("Could not create WowType data directory");
              org.json.JSONObject manifest;
              try (InputStream in = app.getAssets().open("wowtype-data.json"))
              {
                java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
                byte[] buffer = new byte[4096]; int n;
                while ((n = in.read(buffer)) != -1) bytes.write(buffer, 0, n);
                manifest = new org.json.JSONObject(bytes.toString("UTF-8"));
              }
              File lexicon = installAsset(app, data_dir, LEXICON_ASSET, "lexicon.tsv",
                  manifest.getString(LEXICON_ASSET));
              File model = installAsset(app, data_dir, "wowtype_words.lm", "words.lm",
                  manifest.getString("wowtype_words.lm"));
              _history_path = new File(data_dir, "history.tsv").getAbsolutePath();
              _user_dict_path = new File(data_dir, "user.tsv").getAbsolutePath();
              _prefs = juloo.keyboard2.DirectBootAwarePreferences
                  .get_shared_preferences(app);
              _components = new ComponentLookup(app.getAssets().open("wowtype_components.tsv"));
              BundledPinyinLookup bundled = new BundledPinyinLookup();
              bundled.load(new java.io.InputStreamReader(
                  app.getAssets().open("wowtype_shijing.tsv"), "UTF-8"));
              bundled.load(new java.io.InputStreamReader(
                  app.getAssets().open("wowtype_software.tsv"), "UTF-8"));
              SentenceCompletions sentences = new SentenceCompletions(
                  app.getAssets().open("wowtype_sentences.txt"));
              long handle = nativeNew(lexicon.getAbsolutePath(), model.getAbsolutePath(),
                  _history_path, _user_dict_path);
              if (handle != 0)
              {
                _engine = handle;
                Pinyin.engine = new NativeEngine(bundled, sentences);
              }
              else
                android.util.Log.e("WowType", "Engine initialization failed");
            }
            catch (IOException | org.json.JSONException | java.security.NoSuchAlgorithmException | UnsatisfiedLinkError e)
            {
              android.util.Log.e("WowType", "Engine initialization failed", e);
            }
            finally
            {
              synchronized (WowtypePinyinEngine.class)
              {
                _loading = false;
                if (Pinyin.engine != null && _on_ready != null)
                  new android.os.Handler(app.getMainLooper()).post(_on_ready);
                _on_ready = null;
              }
            }
          }
        }, "wowtype-pinyin").start();
  }

  /** Replace bundled data atomically on content changes, preserving user history. */
  private static File installAsset(Context app, File dir, String asset,
      String name, String hash) throws IOException, java.security.NoSuchAlgorithmException
  {
    File file = new File(dir, name), stamp = new File(dir, name + ".sha256");
    if (file.isFile() && stamp.isFile())
      try (InputStream in = new java.io.FileInputStream(stamp))
      {
        byte[] value = new byte[64];
        if (in.read(value) == value.length && hash.equals(new String(value, "US-ASCII")))
        {
          try (InputStream installed = new java.io.FileInputStream(file))
          {
            if (hash.equals(copy_and_hash(installed, null)))
              return file;
          }
          android.util.Log.w("WowType", "Replacing damaged data: " + asset);
        }
      }
    File temp = new File(dir, name + ".tmp");
    try
    {
      try (InputStream in = app.getAssets().open(asset); FileOutputStream out = new FileOutputStream(temp))
      {
        if (!hash.equals(copy_and_hash(in, out)))
          throw new IOException("Asset checksum mismatch: " + asset);
        out.getFD().sync();
      }
      if (!temp.renameTo(file)) throw new IOException("Cannot install " + asset);
    }
    finally { if (temp.exists()) temp.delete(); }
    File cache = new File(dir, name + ".wcache");
    if (cache.exists() && !cache.delete()) throw new IOException("Cannot invalidate lexicon cache");
    File stampTemp = new File(dir, name + ".sha256.tmp");
    try (FileOutputStream out = new FileOutputStream(stampTemp)) { out.write(hash.getBytes("US-ASCII")); out.getFD().sync(); }
    if (!stampTemp.renameTo(stamp)) throw new IOException("Cannot write data version");
    return file;
  }

  private static String copy_and_hash(InputStream in, FileOutputStream out)
      throws IOException, java.security.NoSuchAlgorithmException
  {
    java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
    byte[] buffer = new byte[65536];
    int n;
    while ((n = in.read(buffer)) != -1)
    {
      digest.update(buffer, 0, n);
      if (out != null) out.write(buffer, 0, n);
    }
    StringBuilder actual = new StringBuilder();
    for (byte b : digest.digest())
      actual.append(String.format(java.util.Locale.ROOT, "%02x", b & 255));
    return actual.toString();
  }

  private static List<Composer.Candidate> candidates(String code, String context, int limit,
      boolean predict)
  {
    long engine = _engine;
    if (engine == 0)
      return Collections.emptyList();
    String[] rows;
    synchronized (WowtypePinyinEngine.class)
    {
      set_context(context);
      rows = nativeInput(engine, code, limit, predict);
    }
    if (rows == null || rows.length == 0)
      return Collections.emptyList();
    List<Composer.Candidate> out = new ArrayList<Composer.Candidate>(rows.length);
    for (String row : rows)
    {
      int tab = row.indexOf('\t');
      if (tab < 0 || tab + 1 >= row.length())
        continue;
      String text = row.substring(tab + 1);
      if (!code.startsWith("v") && !containsHan(text))
        continue;
      try
      {
        int consumed = Integer.parseInt(row.substring(0, tab));
        /* Composer uses zero for a candidate that answers the whole input;
           preserve positive lengths only for sentence-head candidates. */
        if (consumed >= code.length()) consumed = 0;
        out.add(new Composer.Candidate(text, null, consumed));
      }
      catch (NumberFormatException e) { /* Ignore a malformed native result. */ }
    }
    return out;
  }

  private static void configure(long engine)
  {
    boolean fuzzy = _prefs != null && _prefs.getBoolean("pinyin_fuzzy", false);
    boolean typo = _prefs == null || _prefs.getBoolean("pinyin_typo_correction", true);
    if (!_configured || fuzzy != _last_fuzzy || typo != _last_typo_correction)
    {
      nativeConfigure(engine, fuzzy, typo);
      _last_fuzzy = fuzzy;
      _last_typo_correction = typo;
      _configured = true;
    }
  }

  private static void set_context(String context)
  {
    long engine = _engine;
    if (engine == 0) return;
    String value = context == null ? "" : context;
    synchronized (WowtypePinyinEngine.class)
    {
      configure(engine);
      if (!value.equals(_last_context))
      {
        nativeSetContext(engine, value);
        _last_context = value;
      }
    }
  }

  private static boolean containsHan(String text)
  {
    for (int i = 0; i < text.length();)
    {
      int codepoint = text.codePointAt(i);
      i += Character.charCount(codepoint);
      Character.UnicodeBlock block = Character.UnicodeBlock.of(codepoint);
      if ((codepoint >= 0x20000 && codepoint <= 0x323AF)
          || block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS
          || block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A
          || block == Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS)
        return true;
    }
    return false;
  }

  private static native long nativeNew(String lexicon, String model, String history, String userDict);
  private static native String[] nativeInput(long engine, String code, int limit, boolean predict);
  private static native void nativeConfigure(long engine, boolean fuzzy, boolean typoCorrection);
  private static native void nativeSetContext(long engine, String context);
  private static native void nativeRecordSelection(long engine, String word,
      String pinyin, String history, String userDict);
  private static native void nativeFree(long engine);

  private static final class NativeEngine implements Pinyin.Engine
  {
    private static final int MAX_CANDIDATES = 1000;
    private final BundledPinyinLookup _bundled;

    private final SentenceCompletions _sentences;

    NativeEngine(BundledPinyinLookup bundled, SentenceCompletions sentences)
    {
      _bundled = bundled;
      _sentences = sentences;
    }

    @Override public boolean has_shortcut(String input)
    {
      return !_bundled.candidates(input).isEmpty();
    }

    @Override public List<Composer.Candidate> candidates(String input, String context)
    {
      List<Composer.Candidate> matches = _bundled.candidates(input);
      // Exact software names such as vscode may start with a U/V mode prefix.
      if (!matches.isEmpty() && (input.startsWith("u") || input.startsWith("v")))
        return matches;
      if (input.startsWith("u")) return _components.candidates(input.substring(1));
      List<Composer.Candidate> decoded = WowtypePinyinEngine.candidates(
          input, context, MAX_CANDIDATES, false);
      if (matches.isEmpty())
        return decoded;
      List<Composer.Candidate> results = new ArrayList<>(matches);
      for (Composer.Candidate candidate : decoded)
      {
        if (results.size() >= MAX_CANDIDATES)
          break;
        if (!BundledPinyinLookup.contains(matches, candidate.text))
          results.add(candidate);
      }
      return results;
    }

    @Override public List<Composer.Candidate> complete_sentence(String prefix)
    {
      return _sentences.complete(prefix);
    }

    @Override public List<Composer.Candidate> predict_continuation(String context)
    {
      return WowtypePinyinEngine.candidates("i", context, 9, true);
    }

    @Override public void record_selection(String input, String word, String context)
    {
      long engine = _engine;
      if (engine != 0 && !BundledPinyinLookup.contains(_bundled.candidates(input), word))
        synchronized (WowtypePinyinEngine.class)
        {
          set_context(context);
          nativeRecordSelection(engine, word, input, _history_path, _user_dict_path);
        }
    }
  }
}
