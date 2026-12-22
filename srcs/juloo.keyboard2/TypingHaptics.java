package juloo.keyboard2;

/** Per-view timing only. Never stores keys or delays feedback. */
final class TypingHaptics
{
  static final int DEFAULT_STRENGTH = 60;
  private long lastTap = -1;
  private float speed;

  void reset()
  {
    lastTap = -1;
    speed = 0f;
  }

  float tap(long now)
  {
    long gap = now - lastTap;
    if (lastTap < 0 || gap >= 350 || gap < 0)
      speed = 0f;
    else
    {
      // Smooth brief bursts. Intervals of 80 ms or less reach the fast limit.
      float target = Math.min(1f, (350 - gap) / 270f);
      speed += (target - speed) * 0.5f;
    }
    lastTap = now;
    return speed;
  }

  static int duration(int ms, float speed)
  {
    return ms <= 0 ? 0 : Math.max(1, Math.round(ms * (1f - 0.6f * speed)));
  }

  static int amplitude(int percent, float speed)
  {
    return percent <= 0 ? 0 : Math.max(1,
        Math.round(Math.min(100, percent) * 2.55f * (1f - 0.45f * speed)));
  }

  static boolean useTick(boolean linear, boolean adaptive, int ms, int strength)
  {
    // Android's predefined tick has fixed duration and amplitude.
    return linear && !adaptive && ms == 20 && strength == DEFAULT_STRENGTH;
  }
}
