package juloo.keyboard2.prefs;

import android.app.AlertDialog;
import android.content.Context;
import android.os.Bundle;
import android.graphics.drawable.GradientDrawable;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Button;
import juloo.keyboard2.DirectBootAwarePreferences;
import android.preference.ListPreference;
import android.util.AttributeSet;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import juloo.keyboard2.Config;
import juloo.keyboard2.R;

public class ThemePreference extends ListPreference
{
  public ThemePreference(Context context, AttributeSet attrs)
  {
    super(context, attrs);
  }

  private boolean isGroup(int position)
  {
    return getEntryValues()[position].toString().startsWith("group:");
  }

  @Override
  protected void showDialog(Bundle state)
  {
    super.showDialog(state);
    AlertDialog dialog = (AlertDialog)getDialog();
    dialog.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
    dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
    EditText test = dialog.findViewById(R.id.theme_test);
    focus(test);
    if (state == null)
    {
      int first = findIndexOfValue(getValue());
      while (first > 0 && !isGroup(first))
        first--;
      ((ListView)dialog.findViewById(R.id.theme_list)).setSelectionFromTop(Math.max(0, first), 0);
    }
  }

  @Override
  protected void onPrepareDialogBuilder(AlertDialog.Builder builder)
  {
    Context context = builder.getContext();
    CharSequence[] values = getEntryValues();
    ArrayAdapter<CharSequence> rows = new ArrayAdapter<CharSequence>(context,
        android.R.layout.simple_list_item_single_choice, getEntries()) {
      @Override public boolean areAllItemsEnabled() { return false; }
      @Override public boolean isEnabled(int position) { return getItemViewType(position) == 0; }
      @Override public int getViewTypeCount() { return 2; }
      @Override public int getItemViewType(int position)
      {
        return isGroup(position) ? 1 : 0;
      }

      @Override public View getView(int position, View recycled, ViewGroup parent)
      {
        if (!isEnabled(position))
        {
          TextView header = (TextView) recycled;
          if (header == null)
            header = (TextView) LayoutInflater.from(context).inflate(R.layout.theme_group_header, parent, false);
          header.setText(getItem(position));
          return header;
        }
        TextView row = (TextView) super.getView(position, recycled, parent);
        Context preview = new ContextThemeWrapper(context,
            Config.getThemeId(context.getResources(), values[position].toString()));
        row.setCompoundDrawablesRelativeWithIntrinsicBounds(preview.getDrawable(R.drawable.theme_swatch), null, null, null);
        row.setCompoundDrawablePadding(context.getResources().getDimensionPixelSize(R.dimen.theme_swatch_gap));
        return row;
      }
    };
    View content = LayoutInflater.from(context).inflate(R.layout.theme_picker, null);
    EditText test = content.findViewById(R.id.theme_test);
    ListView list = content.findViewById(R.id.theme_list);
    View colors = content.findViewById(R.id.monet_controls);
    updateLayout(list, colors, getValue());
    test.setOnEditorActionListener((v, action, event) -> true);
    setupColors(content, test);
    list.setAdapter(rows);
    list.setItemChecked(findIndexOfValue(getValue()), true);
    list.setOnItemClickListener((parent, view, position, id) -> {
      String value = values[position].toString();
      if (rows.isEnabled(position) && callChangeListener(value))
      {
        setValue(value);
        DirectBootAwarePreferences.get_shared_preferences(context).edit()
            .putString(getKey(), value).apply();
        updateLayout(list, colors, value);
        focus(test);
      }
    });
    builder.setView(content);
    builder.setPositiveButton(null, null);
    builder.setNegativeButton(R.string.theme_done, null);
  }

  // Keep the dialog height and the top of the list stable across theme groups.
  private void updateLayout(ListView list, View colors, String value)
  {
    boolean monet = value != null && value.startsWith("monet");
    colors.setVisibility(monet ? View.VISIBLE : View.GONE);
    ViewGroup.LayoutParams params = list.getLayoutParams();
    params.height = Math.round(368 * list.getResources().getDisplayMetrics().density)
        - (monet ? colors.getLayoutParams().height : 0);
    list.setLayoutParams(params);
  }

  private void focus(EditText test)
  {
    test.requestFocus();
    test.post(() -> {
      if (test.hasFocus() && test.isAttachedToWindow())
        ((InputMethodManager)test.getContext().getSystemService(Context.INPUT_METHOD_SERVICE))
            .showSoftInput(test, InputMethodManager.SHOW_IMPLICIT);
    });
  }

  private void setupColors(View content, EditText test)
  {
    EditText hex = content.findViewById(R.id.monet_hex);
    LinearLayout colors = content.findViewById(R.id.monet_colors);
    int seed = getSharedPreferences().getInt("monet_seed", 0);
    if (seed != 0) hex.setText(format(seed));
    hex.setSelectAllOnFocus(true);
    hex.setOnEditorActionListener((v, action, event) -> {
      if (parse(hex.getText().toString()) == 0)
        hex.setError("#RRGGBB");
      else
        focus(test);
      return true;
    });
    hex.addTextChangedListener(new android.text.TextWatcher() {
      public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
      public void onTextChanged(CharSequence s, int start, int before, int count) {}
      public void afterTextChanged(android.text.Editable s)
      {
        int color = parse(s.toString());
        if (color != 0) saveColor(color);
      }
    });
    content.findViewById(R.id.monet_system).setOnClickListener(v -> {
      hex.setText("");
      saveColor(0);
      focus(test);
    });
    float density = getContext().getResources().getDisplayMetrics().density;
    for (int color : new int[]{0xff4268ef, 0xff9255de, 0xffe34481, 0xffef672e,
        0xffeda820, 0xff369567, 0xff009da9, 0xff677585})
    {
      Button swatch = new Button(colors.getContext(), null, android.R.attr.borderlessButtonStyle);
      GradientDrawable dot = new GradientDrawable();
      dot.setShape(GradientDrawable.OVAL);
      dot.setColor(color);
      dot.setSize(Math.round(26 * density), Math.round(26 * density));
      swatch.setBackground(new android.graphics.drawable.InsetDrawable(dot, Math.round(9 * density)));
      swatch.setContentDescription(format(color));
      swatch.setOnClickListener(v -> {
        hex.setText(format(color));
        focus(test);
      });
      colors.addView(swatch, new LinearLayout.LayoutParams(
          Math.round(44 * density), Math.round(44 * density)));
    }
  }

  private static String format(int color)
  {
    return String.format(java.util.Locale.ROOT, "#%06X", color & 0xffffff);
  }

  private static int parse(String value)
  {
    if (!value.matches("#?[0-9a-fA-F]{6}")) return 0;
    return 0xff000000 | Integer.parseInt(value.substring(value.length() - 6), 16);
  }

  private void saveColor(int seed)
  {
    getSharedPreferences().edit().putInt("monet_seed", seed).apply();
    DirectBootAwarePreferences.get_shared_preferences(getContext()).edit()
        .putInt("monet_seed", seed).apply();
  }
}
