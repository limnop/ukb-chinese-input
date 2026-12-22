package juloo.keyboard2;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.Build;
import android.os.UserManager;
import android.util.LruCache;
import java.io.File;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

/** One cached overlay per visible key, independent of the keyboard theme. */
final class Keycaps implements SharedPreferences.OnSharedPreferenceChangeListener
{
  static final String[] SCOPES = {"all", "letters", "numbers", "actions", "space", "symbols"};
  static final String[] PATTERNS = {"plain","dots","lines","grid","weave","flower","stars","paw"};
  static final ExecutorService IO = Executors.newSingleThreadExecutor();
  static final class Cache
  {
    static final LruCache<String,Bitmap> images = new LruCache<>(64);
  }
  private static final Map<String,Bitmap> tiles = new HashMap<>();
  private final Keyboard2View view;
  private SharedPreferences prefs;
  private KeyboardData layout;
  private final Map<KeyboardData.Key,Paint> overlays = new IdentityHashMap<>();
  private final Set<String> pending = new HashSet<>();
  private final Matrix matrix = new Matrix();

  Keycaps(Keyboard2View view) { this.view = view; }

  static SharedPreferences preferences(Context c)
  {
    return c.getSharedPreferences("keycaps", Context.MODE_PRIVATE);
  }

  void attach()
  {
    Context c = view.getContext();
    if (prefs == null && (Build.VERSION.SDK_INT < 24 || c.getSystemService(UserManager.class).isUserUnlocked()))
    {
      prefs = preferences(c);
      prefs.registerOnSharedPreferenceChangeListener(this);
      refresh();
    }
  }

  void detach()
  {
    if (prefs != null) prefs.unregisterOnSharedPreferenceChangeListener(this);
    prefs = null;
    overlays.clear();
  }

  void bind(KeyboardData next)
  {
    layout = next;
    if (view.isAttachedToWindow()) attach();
    refresh();
  }

  @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) { refresh(); }

  static String group(KeyboardData.Key key)
  {
    if (key.role == KeyboardData.Key.Role.Space_bar) return "space";
    KeyValue center = key.keys[0];
    if (center != null && center.getKind() == KeyValue.Kind.Char)
    {
      if (Character.isDigit(center.getChar())) return "numbers";
      if (Character.isLetter(center.getChar())) return "letters";
    }
    return key.role == KeyboardData.Key.Role.Action ? "actions" : "symbols";
  }

  static String id(KeyboardData.Key key)
  {
    if (key.role == KeyboardData.Key.Role.Space_bar) return "key:space";
    if (key.keys[0] != null) return "key:" + key.keys[0].toString();
    return "key:" + Arrays.toString(key.keys);
  }

  static String resolve(Map<String,?> values, String id, String group)
  {
    for (String name : new String[]{id, group, "all"})
    {
      Object item = values.get(name);
      if (item instanceof String) return (String)item;
    }
    return "plain";
  }

  private void refresh()
  {
    overlays.clear();
    view.invalidate();
    if (prefs == null || layout == null) return;
    Map<String,?> values = prefs.getAll();
    if (values.isEmpty()) return;
    for (KeyboardData.Row row : layout.rows)
      for (KeyboardData.Key key : row.keys)
      {
        String value = resolve(values, id(key), group(key));
        String[] parts = value.split("/");
        if (parts.length != 2 || parts[0].equals("plain") || !parts[1].matches("[0-9]{1,3}")) continue;
        boolean photo = parts[0].endsWith(".png");
        Bitmap bitmap;
        if (photo)
        {
          if (!parts[0].matches("[0-9a-f-]{36}\\.png")) continue;
          bitmap = Cache.images.get(parts[0]);
          if (bitmap == null) { load(parts[0]); continue; }
        }
        else
        {
          bitmap = tiles.get(parts[0]);
          if (bitmap == null)
          {
            bitmap = tile(parts[0]);
            tiles.put(parts[0], bitmap);
          }
        }
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        paint.setAlpha(Math.min(65, Integer.parseInt(parts[1])) * 255 / 100);
        Shader.TileMode mode = photo ? Shader.TileMode.CLAMP : Shader.TileMode.REPEAT;
        paint.setShader(new BitmapShader(bitmap, mode, mode));
        overlays.put(key, paint);
      }
  }

  private void load(String file)
  {
    if (!pending.add(file)) return;
    File path = new File(view.getContext().getFilesDir(), file);
    IO.execute(() -> {
      Bitmap bitmap = BitmapFactory.decodeFile(path.getPath());
      if (bitmap != null) Cache.images.put(file, bitmap);
      view.post(() -> {
        pending.remove(file);
        if (bitmap != null && prefs != null) refresh();
      });
    });
  }

  void draw(Canvas canvas, KeyboardData.Key key, RectF bounds, float radius)
  {
    Paint paint = overlays.get(key);
    if (paint == null) return;
    float scale = Math.max(bounds.width(), bounds.height()) / 160f;
    matrix.setScale(scale, scale);
    matrix.postTranslate(bounds.centerX() - 80 * scale, bounds.centerY() - 80 * scale);
    paint.getShader().setLocalMatrix(matrix);
    canvas.drawRoundRect(bounds, radius, radius, paint);
  }

  static Bitmap tile(String kind)
  {
    Bitmap bitmap = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(bitmap);
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    p.setStrokeWidth(4);
    for (int pass = 0; pass < 2; pass++)
    {
      p.setColor(pass == 0 ? Color.BLACK : Color.WHITE);
      if (pass == 1) c.translate(-2,-2);
      for (int x = 0; x < 160; x += 32)
        for (int y = 0; y < 160; y += 32)
          switch (kind)
          {
            case "dots": c.drawCircle(x+16,y+16,5,p); break;
            case "lines": c.drawLine(x,y+32,x+32,y,p); break;
            case "grid":
              c.drawLine(x+8,y,x+8,y+32,p);
              c.drawLine(x,y+8,x+32,y+8,p);
              break;
            case "weave":
              if ((x+y)%64 == 0) c.drawRect(x+2,y+8,x+30,y+24,p);
              else c.drawRect(x+8,y+2,x+24,y+30,p);
              break;
          }
      for (int x : new int[]{28,132})
        for (int y : new int[]{28,132})
        {
          c.save();
          c.translate(x,y);
          if (kind.equals("flower"))
          {
            for (int i=0;i<5;i++) { c.drawOval(-6,-21,6,-4,p); c.rotate(72); }
          }
          else if (kind.equals("stars"))
          {
            for (int i=0;i<4;i++) { c.drawOval(-4,-22,4,2,p); c.rotate(90); }
          }
          else if (kind.equals("paw"))
          {
            c.drawOval(-13,0,13,17,p);
            for (int i : new int[]{-15,-5,5,15}) c.drawCircle(i, Math.abs(i)-19, 4.5f,p);
          }
          c.restore();
        }
    }
    return bitmap;
  }
}
