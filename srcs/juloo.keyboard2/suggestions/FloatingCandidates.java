package juloo.keyboard2.suggestions;

import android.graphics.RectF;
import android.graphics.Region;
import android.graphics.drawable.Drawable;
import android.os.Build.VERSION;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.inputmethod.CursorAnchorInfo;
import android.widget.FrameLayout;
import android.widget.TextView;
import juloo.keyboard2.R;

/** Positions the physical-keyboard candidates inside the IME window. */
public final class FloatingCandidates extends FrameLayout
{
  private final View _card;
  private final View _composing;
  private final CandidatesView _candidates;
  private final TextView _badge;
  private View _popup;
  private final Drawable _card_background;
  private final Drawable _composing_background;
  private final int _gap;
  private final int[] _location = new int[2];
  private final RectF _caret = new RectF();

  public FloatingCandidates(View card)
  {
    super(card.getContext());
    _card = card;
    _candidates = card.findViewById(R.id.candidates_view);
    _composing = card.findViewById(R.id.candidates_composing);
    _card_background = card.getBackground();
    _composing_background = _composing.getBackground();
    _gap = dp(8);
    LayoutParams params = new LayoutParams(LayoutParams.WRAP_CONTENT,
        LayoutParams.WRAP_CONTENT);
    params.setMargins(_gap, _gap, _gap, _gap);
    addView(card, params);
    card.setBackgroundResource(R.drawable.floating_candidates_background);
    _composing.setBackground(null);
    card.setClipToOutline(true);
    card.setElevation(dp(4));

    _badge = new TextView(getContext(), null, 0, R.style.candidates_text);
    _badge.setText("中");
    _badge.setTextSize(13);
    _badge.setGravity(Gravity.CENTER);
    _badge.setBackgroundResource(R.drawable.floating_candidates_background);
    _badge.setElevation(dp(4));
    _badge.setAlpha(0.55f);
    _badge.setContentDescription(getResources().getString(R.string.physical_keyboard_mode_chinese));
    LayoutParams badge_params = new LayoutParams(dp(32), dp(32), Gravity.BOTTOM | Gravity.END);
    badge_params.setMargins(_gap, 0, _gap, _gap);
    addView(_badge, badge_params);
    set_opacity(_card_background.getAlpha());

    setOnApplyWindowInsetsListener((view, insets) -> {
      if (VERSION.SDK_INT >= 35)
      {
        android.graphics.Insets bars = insets.getInsets(
            WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
        setPadding(bars.left, bars.top, bars.right, bars.bottom);
      }
      return insets;
    });
  }

  public void set_opacity(int opacity)
  {
    _card.getBackground().mutate().setAlpha(opacity);
    _badge.getBackground().mutate().setAlpha(opacity);
  }

  public void set_state(boolean chinese, boolean composing)
  {
    boolean show_card = chinese && composing && _popup == null;
    // Keep the row measured while idle so a digit can select immediately.
    _card.setVisibility(show_card ? View.VISIBLE : View.INVISIBLE);
    _badge.setVisibility(chinese && !composing && _popup == null ? View.VISIBLE : View.GONE);
  }

  public void set_popup(View popup)
  {
    if (_popup == popup)
      return;
    if (_popup != null)
      removeView(_popup);
    _popup = popup;
    if (popup != null)
    {
      LayoutParams params = new LayoutParams(LayoutParams.WRAP_CONTENT,
          LayoutParams.WRAP_CONTENT, Gravity.CENTER);
      popup.setBackgroundResource(R.drawable.floating_candidates_background);
      popup.getBackground().mutate().setAlpha(216);
      popup.setClipToOutline(true);
      popup.setElevation(dp(10));
      if (popup.getParent() instanceof ViewGroup)
        ((ViewGroup)popup.getParent()).removeView(popup);
      addView(popup, params);
    }
  }

  @Override
  protected void onMeasure(int widthSpec, int heightSpec)
  {
    if (_popup != null)
    {
      int width = MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight();
      _popup.getLayoutParams().width = Math.max(0, Math.min(dp(480), width - 2 * dp(24)));
    }
    super.onMeasure(widthSpec, heightSpec);
  }

  @Override
  protected void measureChildWithMargins(View child, int widthSpec, int widthUsed,
      int heightSpec, int heightUsed)
  {
    if (child == _card)
    {
      int available = Math.max(0, MeasureSpec.getSize(widthSpec) - getPaddingLeft()
          - getPaddingRight() - 2 * _gap - widthUsed);
      int limit = Math.min(dp(400), available);
      _candidates.set_compact_width_limit(limit);
      widthUsed += available - limit;
    }
    super.measureChildWithMargins(child, widthSpec, widthUsed, heightSpec, heightUsed);
  }

  public void set_cursor_anchor(CursorAnchorInfo info)
  {
    float x = info.getInsertionMarkerHorizontal();
    _caret.set(x, info.getInsertionMarkerTop(), x + 1, info.getInsertionMarkerBottom());
    info.getMatrix().mapRect(_caret);
    if ((info.getInsertionMarkerFlags() & CursorAnchorInfo.FLAG_HAS_INVISIBLE_REGION) != 0
        && (info.getInsertionMarkerFlags() & CursorAnchorInfo.FLAG_HAS_VISIBLE_REGION) == 0)
      _caret.setEmpty();
    requestLayout();
  }

  @Override
  protected void onLayout(boolean changed, int l, int t, int r, int b)
  {
    super.onLayout(changed, l, t, r, b);
    int width = _card.getMeasuredWidth(), height = _card.getMeasuredHeight();
    int left = getPaddingLeft() + _gap;
    int top = getPaddingTop() + _gap;
    int maxLeft = getWidth() - getPaddingRight() - _gap - width;
    int maxTop = getHeight() - getPaddingBottom() - _gap - height;
    int x = left, y = maxTop;
    if (_caret.left < _caret.right && _caret.top < _caret.bottom)
    {
      getLocationOnScreen(_location);
      x = Math.round(_caret.left) - _location[0];
      y = Math.round(_caret.bottom) - _location[1] + _gap;
      if (y > maxTop)
        y = Math.round(_caret.top) - _location[1] - _gap - height;
    }
    x = Math.max(left, Math.min(x, maxLeft));
    y = Math.max(top, Math.min(y, maxTop));
    _card.layout(x, y, x + width, y + height);
  }

  public void set_touchable_region(Region region)
  {
    // The idle badge is only an indicator. Let the app receive touches through it.
    View touchable = _popup != null ? _popup : _card;
    if (touchable.getVisibility() != View.VISIBLE)
    {
      region.setEmpty();
      return;
    }
    touchable.getLocationInWindow(_location);
    region.set(_location[0], _location[1],
        _location[0] + touchable.getWidth(), _location[1] + touchable.getHeight());
  }

  public void detach_card()
  {
    set_popup(null);
    removeView(_card);
    _card_background.setAlpha(_card.getBackground().getAlpha());
    _card.setBackground(_card_background);
    _composing.setBackground(_composing_background);
    _card.setVisibility(View.VISIBLE);
    _card.setClipToOutline(false);
    _card.setElevation(0);
  }

  private int dp(int value)
  {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }
}
