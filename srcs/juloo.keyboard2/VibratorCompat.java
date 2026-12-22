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
  private static boolean _amplitudeControl;

  public static void vibrate(View v, Config config)
  {
    vibrate(v, config, 0f);
  }

  static void vibrate(View v, Config config, float speed)
  {
    if (config.vibrate_custom)
    {
      int ms = config.vibrate_duration;
      int strength = config.vibrate_strength;
      if (ms > 0 && strength > 0)
        vibrator_vibrate(v, TypingHaptics.duration(ms, speed),
            TypingHaptics.amplitude(strength, speed),
            TypingHaptics.useTick(config.vibrate_linear, config.vibrate_adaptive, ms, strength));
    }
    else
    {
      v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP,
          HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING);
    }
  }

  private static void vibrator_vibrate(View v, long duration, int amplitude, boolean linear)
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
              _amplitudeControl ? amplitude : VibrationEffect.DEFAULT_AMPLITUDE));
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
    _amplitudeControl = _vibrator != null && VERSION.SDK_INT >= 26
        && _vibrator.hasAmplitudeControl();
    if (_vibrator != null && VERSION.SDK_INT >= 30
        && _vibrator.areAllEffectsSupported(VibrationEffect.EFFECT_TICK)
          == Vibrator.VIBRATION_EFFECT_SUPPORT_YES)
      _linear_tick = VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK);
    _initialized = true;
  }
}
