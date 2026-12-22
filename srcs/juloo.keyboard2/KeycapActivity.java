package juloo.keyboard2;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.*;
import java.lang.ref.WeakReference;
import java.util.UUID;

public class KeycapActivity extends Activity
{
  private static WeakReference<KeycapActivity> picker = new WeakReference<>(null);
  private static final int[] GROUPS = {R.string.cap_all,R.string.cap_letters,R.string.cap_numbers,
      R.string.cap_actions,R.string.cap_space,R.string.cap_symbols};
  private static final int[] LABELS = {R.string.cap_plain,R.string.cap_dots,R.string.cap_lines,
      R.string.cap_grid,R.string.cap_weave,R.string.cap_flower,R.string.cap_stars,R.string.cap_paw};
  private SharedPreferences prefs;
  private String scope = "all", label, pattern;
  private boolean picking;
  private EditText test;
  private SeekBar strength;

  @Override public void onCreate(Bundle state)
  {
    super.onCreate(state);
    setContentView(R.layout.keycaps);
    if (getActionBar() != null) getActionBar().setDisplayHomeAsUpEnabled(true);
    prefs = Keycaps.preferences(this);
    test = findViewById(R.id.cap_test);
    strength = findViewById(R.id.cap_strength);
    label = getString(R.string.cap_all);
    if (state != null)
    {
      scope = state.getString("scope", scope);
      label = state.getString("label", label);
    }
    LinearLayout groups = findViewById(R.id.cap_groups);
    button(groups, R.string.cap_pick, v -> {
      picking = true;
      test.setHint(R.string.cap_tap);
      ((TextView)findViewById(R.id.cap_target)).setText(R.string.cap_tap);
      showKeyboard();
    });
    for (int i=0; i<GROUPS.length; i++)
    {
      final int index = i;
      button(groups, GROUPS[i], v -> select(Keycaps.SCOPES[index], getString(GROUPS[index])));
    }
    LinearLayout patterns = findViewById(R.id.cap_patterns);
    for (int i=0; i<LABELS.length; i++)
    {
      final String name = Keycaps.PATTERNS[i];
      Button b = button(patterns, LABELS[i], v -> save(name));
      BitmapDrawable icon = new BitmapDrawable(getResources(), Keycaps.tile(name));
      int size = (int)(32 * getResources().getDisplayMetrics().density);
      icon.setBounds(0,0,size,size);
      b.setCompoundDrawables(null,icon,null,null);
    }
    strength.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
      public void onProgressChanged(SeekBar bar, int n, boolean user) { showOpacity(); }
      public void onStartTrackingTouch(SeekBar bar) {}
      public void onStopTrackingTouch(SeekBar bar) { if (pattern != null) save(pattern); }
    });
    findViewById(R.id.cap_reset).setOnClickListener(v -> save(null));
    findViewById(R.id.cap_import).setOnClickListener(v -> {
      Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*")
          .addCategory(Intent.CATEGORY_OPENABLE);
      try { startActivityForResult(intent, 1); }
      catch (ActivityNotFoundException e) { error(); }
    });
    select(scope,label);
    showKeyboard();
  }

  private Button button(LinearLayout row, int text, View.OnClickListener click)
  {
    Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
    int pad = (int)(12 * getResources().getDisplayMetrics().density);
    b.setFitsSystemWindows(false);
    b.setMinWidth(4 * pad);
    b.setMinimumWidth(4 * pad);
    b.setPadding(pad, pad/2, pad, pad/2);
    b.setText(text);
    b.setAllCaps(false);
    b.setOnClickListener(click);
    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    params.setMarginEnd(pad / 2);
    row.addView(b, params);
    return b;
  }

  private void showKeyboard()
  {
    test.requestFocus();
    test.post(() -> ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE))
        .showSoftInput(test, InputMethodManager.SHOW_IMPLICIT));
  }

  @Override public boolean onOptionsItemSelected(MenuItem item)
  {
    if (item.getItemId() == android.R.id.home) { finish(); return true; }
    return super.onOptionsItemSelected(item);
  }

  @Override protected void onSaveInstanceState(Bundle out)
  {
    out.putString("scope",scope);
    out.putString("label",label);
    super.onSaveInstanceState(out);
  }

  @Override protected void onResume() { super.onResume(); picker = new WeakReference<>(this); }
  @Override protected void onPause() { picker.clear(); super.onPause(); }

  static boolean pick(KeyboardData.Key key)
  {
    KeycapActivity a = picker.get();
    if (a == null || !a.picking || !a.test.hasFocus() || !a.test.hasWindowFocus()) return false;
    String name = key.keys[0] == null ? a.getString(R.string.cap_arrow) : key.keys[0].getString();
    if (key.role == KeyboardData.Key.Role.Space_bar) name = a.getString(R.string.cap_space);
    a.select(Keycaps.id(key), a.getString(R.string.cap_current) + " · " + name);
    return true;
  }

  private void select(String target, String name)
  {
    scope = target;
    label = name;
    picking = false;
    test.setHint(R.string.cap_try);
    String value = prefs.getString(scope, null);
    int title = scope.equals("all") ? R.string.cap_plain : R.string.cap_reset;
    pattern = null;
    int opacity = 32;
    if (value != null)
    {
      String[] parts = value.split("/");
      pattern = parts[0];
      opacity = Integer.parseInt(parts[1]);
      title = R.string.cap_image;
      for (int i=0; i<LABELS.length; i++)
        if (Keycaps.PATTERNS[i].equals(pattern)) title = LABELS[i];
    }
    ((TextView)findViewById(R.id.cap_target)).setText(label + "  ·  " + getString(title));
    strength.setProgress(opacity);
    showOpacity();
  }

  private void showOpacity()
  {
    ((TextView)findViewById(R.id.cap_alpha)).setText(getString(R.string.cap_strength)
        + "   " + strength.getProgress() + "%");
  }

  private void save(String name)
  {
    String old = prefs.getString(scope, "").split("/")[0];
    SharedPreferences.Editor editor = prefs.edit();
    if (name == null) editor.remove(scope);
    else editor.putString(scope, name + "/" + strength.getProgress());
    editor.apply();
    if (old.endsWith(".png") && !old.equals(name) && old.matches("[0-9a-f-]{36}\\.png"))
    {
      Keycaps.Cache.images.remove(old);
      deleteFile(old);
    }
    select(scope,label);
  }

  @Override protected void onActivityResult(int request, int result, Intent data)
  {
    super.onActivityResult(request,result,data);
    if (request != 1 || result != RESULT_OK || data == null || data.getData() == null) return;
    Uri uri = data.getData();
    if (!"content".equals(uri.getScheme())) { error(); return; }
    String target = scope;
    Keycaps.IO.execute(() -> {
      String file = UUID.randomUUID() + ".png";
      try
      {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream input = getContentResolver().openInputStream(uri))
        { BitmapFactory.decodeStream(input,null,options); }
        if (options.outWidth <= 0 || options.outHeight <= 0) throw new IOException();
        options.inJustDecodeBounds = false;
        options.inSampleSize = 1;
        while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > 640)
          options.inSampleSize *= 2;
        Bitmap source;
        try (InputStream input = getContentResolver().openInputStream(uri))
        { source = BitmapFactory.decodeStream(input,null,options); }
        if (source == null) throw new IOException();
        int side = Math.min(source.getWidth(),source.getHeight());
        Bitmap square = Bitmap.createBitmap(source,(source.getWidth()-side)/2,(source.getHeight()-side)/2,side,side);
        Bitmap image = Bitmap.createScaledBitmap(square,160,160,true);
        try (OutputStream output = openFileOutput(file, MODE_PRIVATE))
        { if (!image.compress(Bitmap.CompressFormat.PNG,100,output)) throw new IOException(); }
        runOnUiThread(() -> {
          if (isDestroyed() || isFinishing() || !scope.equals(target)) { deleteFile(file); return; }
          Keycaps.Cache.images.put(file,image);
          save(file);
          showKeyboard();
        });
      }
      catch (IOException | RuntimeException e)
      {
        deleteFile(file);
        runOnUiThread(this::error);
      }
    });
  }

  private void error() { Toast.makeText(this,R.string.cap_error,Toast.LENGTH_LONG).show(); }
}
