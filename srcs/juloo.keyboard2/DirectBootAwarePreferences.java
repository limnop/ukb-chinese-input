package juloo.keyboard2;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build.VERSION;
import android.preference.PreferenceManager;
import java.util.Map;
import java.util.Set;

public final class DirectBootAwarePreferences
{
  private static boolean cleaned;

  /** Remove retired preferences and legacy downloads after upgrade. */
  static synchronized void remove_obsolete_settings(Context context)
  {
    if (cleaned)
      return;
    if (VERSION.SDK_INT >= 24)
    {
      remove_retired_preferences(get_protected_prefs(context));
      if (!context.getSystemService(android.os.UserManager.class).isUserUnlocked())
        return;
    }
    remove_retired_preferences(PreferenceManager.getDefaultSharedPreferences(context));
    context.getSharedPreferences("syncclipboard_config", Context.MODE_PRIVATE)
        .edit().clear().apply();
    // The old installer recorded IDs in device storage, but wrote files
    // into credential storage. Only remove its own files after unlock.
    SharedPreferences retired = get_protected_prefs(context, "dictionaries");
    for (String id : retired.getStringSet("installed", java.util.Collections.emptySet()))
      if (id.matches("[a-zA-Z0-9_-]+"))
        context.deleteFile(id + ".dict");
    if (!retired.getAll().isEmpty())
      retired.edit().clear().apply();
    cleaned = true;
  }

  private static void remove_retired_preferences(SharedPreferences prefs)
  {
    prefs.edit().remove("syncclipboard_url").remove("syncclipboard_user")
        .remove("suggestions").remove("space_bar_auto_complete")
        .remove("syncclipboard_password").remove("syncclipboard_cert_pin").apply();
  }

  /* On API >= 24, preferences are read from the device protected storage. This
   * storage is less protected than the default, no personnal or sensitive
   * information is stored there (only the keyboard settings). This storage is
   * accessible during boot and allow the keyboard to read its settings and
   * allow typing the storage password. */
  public static SharedPreferences get_shared_preferences(Context context)
  {
    if (VERSION.SDK_INT < 24)
      return PreferenceManager.getDefaultSharedPreferences(context);
    SharedPreferences prefs = get_protected_prefs(context);
    check_need_migration(context, prefs);
    return prefs;
  }

  /* Copy shared preferences to device protected storage. Not using
   * [Context.moveSharedPreferencesFrom] because the settings activity still
   * use [PreferenceActivity], which can't work on a non-default shared
   * preference file. */
  public static void copy_preferences_to_protected_storage(Context context,
      SharedPreferences src)
  {
    if (VERSION.SDK_INT >= 24)
      copy_shared_preferences(src, get_protected_prefs(context));
  }

  /** Load the default preferences. */
  static SharedPreferences get_protected_prefs(Context context)
  {
    String pref_name =
      PreferenceManager.getDefaultSharedPreferencesName(context);
    return get_protected_prefs(context, pref_name);
  }

  /** Load the specified preferences. */
  public static SharedPreferences get_protected_prefs(Context context,
      String pref_name)
  {
    if (VERSION.SDK_INT >= 24)
      context = context.createDeviceProtectedStorageContext();
    return context.getSharedPreferences(pref_name, Context.MODE_PRIVATE);
  }

  static void check_need_migration(Context app_context,
      SharedPreferences protected_prefs)
  {
    if (!protected_prefs.getBoolean("need_migration", true))
      return;
    SharedPreferences prefs;
    try
    {
      prefs = PreferenceManager.getDefaultSharedPreferences(app_context);
    }
    catch (Exception e)
    {
      // Device is locked, migrate later.
      return;
    }
    // Materialize historical defaults before merging into a pre-unlock copy.
    Config.migrate(prefs);
    prefs.edit().putBoolean("need_migration", false).apply();
    copy_shared_preferences(prefs, protected_prefs);
  }

  static void copy_shared_preferences(SharedPreferences src, SharedPreferences dst)
  {
    SharedPreferences.Editor e = dst.edit();
    Map<String, ?> entries = src.getAll();
    for (String k : entries.keySet())
    {
      Object v = entries.get(k);
      if (v instanceof Boolean)
        e.putBoolean(k, (Boolean)v);
      else if (v instanceof Float)
        e.putFloat(k, (Float)v);
      else if (v instanceof Integer)
        e.putInt(k, (Integer)v);
      else if (v instanceof Long)
        e.putLong(k, (Long)v);
      else if (v instanceof String)
        e.putString(k, (String)v);
      else if (v instanceof Set)
        e.putStringSet(k, (Set<String>)v);
    }
    e.apply();
  }
}
