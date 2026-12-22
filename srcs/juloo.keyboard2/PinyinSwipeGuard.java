package juloo.keyboard2;

/** Only consulted before a symbol swipe starts. All distances use the
    original touch-down point, so no extra hold time is required. */
final class PinyinSwipeGuard
{
  static final int PAUSE_MS = 350;
  private static final int FAST_MS = 160;

  static boolean letter(KeyValue key)
  {
    if (key == null || key.getKind() != KeyValue.Kind.Char) return false;
    char c = key.getChar();
    return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
  }

  static boolean symbol(KeyValue key)
  {
    return key != null && key.getKind() == KeyValue.Kind.Char
        && !Character.isLetter(key.getChar()) && !Character.isWhitespace(key.getChar());
  }

  // At strength 50, require 20%, 40% or 60% extra travel.
  static float extra(long gap, boolean composing, boolean overlap, int strength)
  {
    if (overlap) return strength * 0.012f;
    if (gap < 0 || gap >= PAUSE_MS) return 0f;
    if (gap < FAST_MS) return strength * 0.008f;
    return composing ? strength * 0.004f : 0f;
  }

  static boolean allow(float dx, float dy, float initialX, float initialY,
      float base, float extra)
  {
    if (extra <= 0f) return true;
    float distance = (float)Math.sqrt(dx * dx + dy * dy);
    float initial = (float)Math.sqrt(initialX * initialX + initialY * initialY);
    // A sustained outward stroke within about 15 degrees of the early
    // direction, or a long single-frame flick, needs less protection.
    boolean straight = initial > 0 && distance - initial >= base * 0.35f
        && dx * initialX + dy * initialY >= 0.966f * distance * initial;
    boolean flick = initial == 0 && distance >= base * 1.3f;
    if (straight || flick) extra *= 0.5f;
    // Blend out the diagonal advantage of Manhattan distance. Keep the
    // transition continuous even for very low guard strengths.
    float manhattan = Math.abs(dx) + Math.abs(dy);
    float corrected = manhattan + Math.min(1f, extra * 2f) * (distance - manhattan);
    return corrected >= base * (1f + extra);
  }
}
