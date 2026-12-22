package juloo.keyboard2;

import android.content.Intent;
import juloo.keyboard2.prefs.ManifestDialog;
import android.app.AlertDialog;
import android.os.Bundle;
import android.preference.PreferenceActivity;

public class SettingsActivity extends PreferenceActivity
{
  @Override
  public void onCreate(Bundle savedInstanceState)
  {
    super.onCreate(savedInstanceState);
    // The preferences can't be read when in direct-boot mode. Avoid crashing
    // and don't allow changing the settings.
    // Run the config migration on this prefs as it might be different from the
    // one used by the keyboard, which have been migrated.
    try
    {
      DirectBootAwarePreferences.remove_obsolete_settings(this);
      Config.migrate(getPreferenceManager().getSharedPreferences());
    }
    catch (Exception _e) { fallbackEncrypted(); return; }
    addPreferencesFromResource(R.xml.settings);

    if (getActionBar() != null) getActionBar().hide();
    getListView().setDivider(null);
    for (int i = 0; i < getPreferenceScreen().getPreferenceCount(); i++)
    {
      android.preference.Preference item = getPreferenceScreen().getPreference(i);
      if (item instanceof android.preference.PreferenceCategory)
        item.setLayoutResource(R.layout.aster_category);
    }
    String version = getString(R.string.app_name);
    try { version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
    catch (android.content.pm.PackageManager.NameNotFoundException ignored) {}
    String display = version.replace("-", " · Build ");
    findPreference("aster_header").setTitle(version.split("-")[0]);
    findPreference("about_ukb").setSummary(display);
    findPreference("about_ukb").setOnPreferenceClickListener(p -> {
      new AlertDialog.Builder(this).setTitle(R.string.about_ukb)
          .setMessage("UKB " + display + "\n\n" + getPackageName() + "\nGPL-3.0")
          .setPositiveButton(android.R.string.ok, null).show();
      return true;
    });
    findPreference("settings_manifest").setOnPreferenceClickListener(p -> {
      ManifestDialog.show(this);
      return true;
    });
    findPreference("keycaps").setOnPreferenceClickListener(p -> {
      startActivity(new Intent(this, KeycapActivity.class));
      return true;
    });

    boolean foldableDevice = FoldStateTracker.isFoldableDevice(this);
    findPreference("margin_bottom_portrait_unfolded").setEnabled(foldableDevice);
    findPreference("margin_bottom_landscape_unfolded").setEnabled(foldableDevice);
    findPreference("horizontal_margin_portrait_unfolded").setEnabled(foldableDevice);
    findPreference("horizontal_margin_landscape_unfolded").setEnabled(foldableDevice);
    findPreference("keyboard_height_unfolded").setEnabled(foldableDevice);
    findPreference("keyboard_height_landscape_unfolded").setEnabled(foldableDevice);
  }

  void fallbackEncrypted()
  {
    // Can't communicate with the user here.
    finish();
  }

  protected void onStop()
  {
    DirectBootAwarePreferences
      .copy_preferences_to_protected_storage(this,
          getPreferenceManager().getSharedPreferences());
    super.onStop();
  }
}
