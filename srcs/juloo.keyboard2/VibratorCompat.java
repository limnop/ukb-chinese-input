package juloo.keyboard2;

import android.content.Context;
import android.os.Build.VERSION;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.view.HapticFeedbackConstants;
import android.view.View;

public final class VibratorCompat
{
  private static Vibrator _vibrator;
  private static VibrationEffect _linear_tick;
  private static boolean _initialized;

  public static void vibrate(View v, Config config)
  {
    if (config.vibrate_custom)
    {
      if (config.vibrate_duration > 0)
        vibrator_vibrate(v, config.vibrate_duration, config.vibrate_linear);
    }
    else
    {
      v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP,
          HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING);
    }
  }

  private static void vibrator_vibrate(View v, long duration, boolean linear)
  {
    try
    {
      init(v.getContext());
      if (_vibrator == null)
        return;
      if (linear && _linear_tick != null)
        _vibrator.vibrate(_linear_tick);
      else if (VERSION.SDK_INT >= 26)
        _vibrator.vibrate(VibrationEffect.createOneShot(duration,
              VibrationEffect.DEFAULT_AMPLITUDE));
      else
        _vibrator.vibrate(duration);
    }
    catch (RuntimeException e) {}
  }

  private static void init(Context context)
  {
    if (_initialized)
      return;
    if (VERSION.SDK_INT >= 31)
    {
      VibratorManager manager = context.getSystemService(VibratorManager.class);
      if (manager != null)
        _vibrator = manager.getDefaultVibrator();
    }
    else
      _vibrator = (Vibrator)context.getSystemService(Context.VIBRATOR_SERVICE);
    if (_vibrator != null && VERSION.SDK_INT >= 30
        && _vibrator.areAllEffectsSupported(VibrationEffect.EFFECT_TICK)
          == Vibrator.VIBRATION_EFFECT_SUPPORT_YES)
      _linear_tick = VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK);
    _initialized = true;
  }
}
