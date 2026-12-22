package juloo.keyboard2.prefs;

import android.preference.PreferenceActivity;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.preference.PreferenceManager;
import android.text.InputType;
import android.widget.EditText;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import juloo.keyboard2.DirectBootAwarePreferences;
import juloo.keyboard2.R;

public final class ManifestDialog
{
  public static void show(PreferenceActivity activity)
  {
    EditText text = new EditText(activity);
    text.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
        | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    text.setTypeface(Typeface.MONOSPACE);
    text.setTextSize(15);
    text.setMinLines(6);
    text.setMaxLines(14);
    text.setHint("version = 1\n\n[feedback]\nsound = true");
    int pad = (int)(20 * activity.getResources().getDisplayMetrics().density);
    text.setFitsSystemWindows(false);
    text.setPadding(pad, pad, pad, pad);
    TextView error = new TextView(activity);
    error.setFitsSystemWindows(false);
    error.setPadding(pad, 0, pad, pad/2);
    error.setVisibility(TextView.GONE);
    error.setAccessibilityLiveRegion(TextView.ACCESSIBILITY_LIVE_REGION_POLITE);
    LinearLayout content = new LinearLayout(activity);
    content.setOrientation(LinearLayout.VERTICAL);
    content.addView(error, -1, -2);
    content.addView(text, new LinearLayout.LayoutParams(-1, -2, 1));
    AlertDialog dialog = new AlertDialog.Builder(activity)
        .setTitle(R.string.manifest_title).setView(content)
        .setPositiveButton(R.string.manifest_check, null)
        .setNegativeButton(android.R.string.cancel, null).show();
    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
      try
      {
        error.setVisibility(TextView.GONE);
        review(activity, dialog, new SettingsManifest(activity.getResources()).parse(text.getText().toString()));
      }
      catch (SettingsManifest.Invalid e)
      {
        text.requestFocus();
        String source = text.getText().toString();
        int pos = 0;
        for (int i = 1; i < e.line; i++)
        {
          int next = source.indexOf('\n', pos);
          if (next < 0) break;
          pos = next + 1;
        }
        text.setSelection(pos);
        error.setText(e.getMessage());
        error.setVisibility(TextView.VISIBLE);
      }
    });
  }

  private static void review(PreferenceActivity activity, AlertDialog dialog, Map<String,Object> plan)
  {
    SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
    SharedPreferences ime = DirectBootAwarePreferences.get_shared_preferences(activity);
    Map<String,?> before = prefs.getAll();
    Map<String,Object> changes = new LinkedHashMap<>();
    StringBuilder summary = new StringBuilder();
    for (Map.Entry<String,Object> entry : plan.entrySet())
    {
      String key = entry.getKey();
      Object value = entry.getValue();
      Object old = before.get(key);
      if (key.equals("layouts"))
      {
        List<LayoutsPreference.Layout> layouts = new ArrayList<>();
        for (Object id : (List<?>)value)
          layouts.add("system".equals(id) ? new LayoutsPreference.SystemLayout()
              : new LayoutsPreference.NamedLayout((String)id));
        value = ListGroupPreference.save_to_string(layouts, LayoutsPreference.SERIALIZER);
        for (String index : new String[]{"current_layout_portrait", "current_layout_landscape"})
        {
          int active = ime.getInt(index, 0);
          int stored = prefs.getInt(index, 0);
          if (active < 0 || active >= layouts.size() || stored < 0 || stored >= layouts.size())
          {
            changes.put(index, 0);
            summary.append(index).append("\n").append(active).append(" → 0\n\n");
          }
        }
      }
      if (value.equals(old)) continue;
      changes.put(key, value);
      android.preference.Preference pref = activity.findPreference(key);
      summary.append(pref == null || pref.getTitle() == null ? key : pref.getTitle()).append("\n").append(display(activity, key, old))
          .append(" → ").append(display(activity, key, value)).append("\n\n");
    }
    if (changes.isEmpty())
    {
      Toast.makeText(activity, R.string.manifest_empty, Toast.LENGTH_SHORT).show();
      return;
    }
    new AlertDialog.Builder(activity).setTitle(R.string.manifest_review)
        .setMessage(summary.toString().trim()).setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(R.string.manifest_apply, (d, which) -> {
          Map<String,?> previousIme = ime.getAll();
          if (!write(prefs, changes, changes) || (ime != prefs && !write(ime, changes, changes)))
          {
            write(prefs, changes, before);
            if (ime != prefs) write(ime, changes, previousIme);
            Toast.makeText(activity, R.string.manifest_failed, Toast.LENGTH_LONG).show();
            return;
          }
          dialog.dismiss();
          Toast.makeText(activity, R.string.manifest_ok, Toast.LENGTH_SHORT).show();
          activity.recreate();
        }).show();
  }

  private static String display(PreferenceActivity a, String key, Object value)
  {
    if (value == null) return a.getString(R.string.manifest_default);
    if (key.equals("monet_seed") && value instanceof Integer)
      return (Integer)value == 0 ? "system" : String.format("#%06X", (Integer)value & 0xffffff);
    if (key.equals("layouts") && value.toString().contains("\"xml\""))
      return a.getString(R.string.manifest_custom);
    return value.toString();
  }

  private static boolean write(SharedPreferences prefs, Map<String,?> changed, Map<String,?> values)
  {
    SharedPreferences.Editor editor = prefs.edit();
    for (String key : changed.keySet())
    {
      Object v = values.get(key);
      if (v == null) editor.remove(key);
      else if (v instanceof Integer) editor.putInt(key, (Integer)v);
      else if (v instanceof Boolean) editor.putBoolean(key, (Boolean)v);
      else if (v instanceof Float) editor.putFloat(key, (Float)v);
      else editor.putString(key, (String)v);
    }
    return editor.commit();
  }
}
