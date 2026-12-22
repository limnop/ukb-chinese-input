package juloo.keyboard2.prefs;

import android.content.res.Resources;
import java.util.*;
import juloo.keyboard2.R;

/** UKB v1 declarative settings. No preference access or partial results. */
public final class SettingsManifest
{
  public static final class Invalid extends Exception
  {
    public final int line;
    Invalid(int line, String reason)
    {
      super("第 " + line + " 行：" + reason);
      this.line = line;
    }
  }

  private interface Value { Object decode(String raw); }
  private static final class Field
  {
    final String preference;
    final Value value;
    Field(String preference, Value value)
    {
      this.preference = preference;
      this.value = value;
    }
  }

  private final Map<String, Field> fields = new HashMap<>();
  private final Set<String> sections = new HashSet<>();

  public SettingsManifest(Resources resources)
  {
    this(resources.getStringArray(R.array.pref_layout_values),
        resources.getStringArray(R.array.pref_theme_values));
  }

  SettingsManifest(String[] layouts, String[] themes)
  {
    Set<String> ids = new HashSet<>(Arrays.asList(layouts));
    ids.remove("custom");
    add("layout.layouts", "layouts", raw -> layoutList(raw, ids));
    add("layout.number_row", "number_row", choice("no_number_row", "no_symbols", "symbols"));
    add("layout.split", "split_layout", choice("wide", "landscape", "never"));
    add("layout.numpad", "show_numpad", choice("never", "landscape", "always"));
    add("keys.alt", "extra_key_alt", SettingsManifest::bool);
    add("keys.arrows_center", "extra_key_compose", SettingsManifest::bool);
    add("typing.auto_capitalization", "autocapitalisation", SettingsManifest::bool);
    add("typing.physical_keyboard", "physical_keyboard_behavior", choice("compose", "hide", "show"));
    add("typing.pinyin_swipe_guard", "pinyin_swipe_guard", SettingsManifest::bool);
    add("typing.pinyin_swipe_strength", "pinyin_swipe_strength", range(0, 100));
    add("typing.pinyin_fuzzy", "pinyin_fuzzy", SettingsManifest::bool);
    add("typing.pinyin_typo_correction", "pinyin_typo_correction", SettingsManifest::bool);
    add("feedback.sound", "keypress_sound", SettingsManifest::bool);
    add("feedback.volume", "keypress_volume", range(0, 100));
    add("feedback.custom_vibration", "vibrate_custom", SettingsManifest::bool);
    add("feedback.linear", "vibrate_linear", SettingsManifest::bool);
    add("feedback.strength", "vibrate_strength", range(0, 100));
    add("feedback.adaptive", "vibrate_adaptive", SettingsManifest::bool);
    add("feedback.duration_ms", "vibrate_duration", range(0, 100));
    add("appearance.theme", "theme", choice(themes));
    add("appearance.monet_seed", "monet_seed", SettingsManifest::seed);
    add("appearance.height_portrait", "keyboard_height", range(10, 100));
    add("appearance.height_landscape", "keyboard_height_landscape", range(20, 65));
    add("appearance.height_portrait_unfolded", "keyboard_height_unfolded", range(10, 50));
    add("appearance.height_landscape_unfolded", "keyboard_height_landscape_unfolded", range(20, 65));
    for (String orientation : new String[]{"portrait", "landscape", "portrait_unfolded", "landscape_unfolded"})
      add("appearance.margin_bottom_" + orientation, "margin_bottom_" + orientation,
          range(0, orientation.equals("landscape") ? 120 : 250));
  }

  private void add(String path, String key, Value value)
  {
    sections.add(path.substring(0, path.indexOf('.')));
    fields.put(path, new Field(key, value));
  }

  /** Values use storage types except layouts, which is an ordered list of IDs. */
  public Map<String, Object> parse(String text) throws Invalid
  {
    Map<String, Object> result = new LinkedHashMap<>();
    Set<String> seen = new HashSet<>();
    String section = null;
    boolean version = false;
    int line = 0;
    for (String source : text.split("\\r\\n?|\\n", -1))
    {
      line++;
      if (line == 1 && source.startsWith("\uFEFF")) source = source.substring(1);
      String s = uncomment(source).trim();
      if (s.isEmpty()) continue;
      if (!version)
      {
        if (!s.matches("version\\s*=\\s*1")) throw new Invalid(line, "首项必须是 version = 1");
        version = true;
        continue;
      }
      if (s.startsWith("[") && s.endsWith("]"))
      {
        section = s.substring(1, s.length() - 1).trim();
        if (!sections.contains(section)) throw new Invalid(line, "未知分组 " + section);
        if (!seen.add(section)) throw new Invalid(line, "重复分组 " + section);
        continue;
      }
      int eq = s.indexOf('=');
      if (eq <= 0 || section == null) throw new Invalid(line, "请在分组下填写 key = value");
      String path = section + "." + s.substring(0, eq).trim();
      Field field = fields.get(path);
      if (field == null) throw new Invalid(line, "未知设置 " + path);
      if (result.containsKey(field.preference)) throw new Invalid(line, "重复设置 " + path);
      try
      {
        result.put(field.preference, field.value.decode(s.substring(eq + 1).trim()));
      }
      catch (IllegalArgumentException e)
      {
        throw new Invalid(line, path + " " + e.getMessage());
      }
    }
    if (result.isEmpty()) throw new Invalid(line, "清单中没有设置项");
    return Collections.unmodifiableMap(result);
  }

  private static String uncomment(String s)
  {
    boolean quoted = false;
    for (int i = 0; i < s.length(); i++)
    {
      if (s.charAt(i) == '"') quoted = !quoted;
      if (!quoted && s.charAt(i) == '#') return s.substring(0, i);
    }
    return s;
  }

  private static boolean bool(String s)
  {
    if (s.equals("true")) return true;
    if (s.equals("false")) return false;
    throw new IllegalArgumentException("需要 true 或 false");
  }

  private static Value range(int min, int max)
  {
    return s -> {
      if (s.matches("0|[1-9][0-9]{0,8}"))
      {
        int n = Integer.parseInt(s);
        if (n >= min && n <= max) return n;
      }
      throw new IllegalArgumentException("需要 " + min + " 至 " + max + " 的整数");
    };
  }

  private static String string(String s)
  {
    if (!s.matches("\"[a-zA-Z0-9_#-]+\""))
      throw new IllegalArgumentException("需要双引号包围的标识符或颜色");
    return s.substring(1, s.length() - 1);
  }

  private static Value choice(String... values)
  {
    List<String> allowed = Arrays.asList(values);
    return s -> {
      String value = string(s);
      if (!allowed.contains(value)) throw new IllegalArgumentException("不支持该选项");
      return value;
    };
  }

  private static int seed(String raw)
  {
    String value = string(raw);
    if (value.equals("system")) return 0;
    if (!value.matches("#[0-9a-fA-F]{6}")) throw new IllegalArgumentException("需要 #RRGGBB 或 system");
    return 0xff000000 | Integer.parseInt(value.substring(1), 16);
  }

  private static List<String> layoutList(String raw, Set<String> ids)
  {
    if (!raw.startsWith("[") || !raw.endsWith("]") || raw.substring(1, raw.length()-1).trim().isEmpty())
      throw new IllegalArgumentException("需要非空布局数组");
    Set<String> ordered = new LinkedHashSet<>();
    for (String item : raw.substring(1, raw.length()-1).split(",", -1))
    {
      String id = string(item.trim());
      if (!ids.contains(id)) throw new IllegalArgumentException("未知布局 " + id);
      if (!ordered.add(id)) throw new IllegalArgumentException("重复布局 " + id);
    }
    return Collections.unmodifiableList(new ArrayList<>(ordered));
  }
}
