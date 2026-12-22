package juloo.keyboard2;

import org.junit.Test;
import static org.junit.Assert.*;

public class TypingHapticsTest
{
  @Test public void fastTapsRampDownAndPausesRestoreFeedback()
  {
    TypingHaptics h = new TypingHaptics();
    assertEquals(0f, h.tap(100), 0f);
    float first = h.tap(170);
    float second = h.tap(240);
    assertTrue(first > 0 && second > first && second < 1);
    assertTrue(TypingHaptics.duration(20, second) < TypingHaptics.duration(20, first));
    assertTrue(TypingHaptics.amplitude(60, second) < TypingHaptics.amplitude(60, first));
    assertEquals(0f, h.tap(590), 0f);
    h.tap(650);
    h.reset();
    assertEquals(0f, h.tap(710), 0f);
  }

  @Test public void limitsPreserveMuteAndMinimumPulse()
  {
    assertEquals(0, TypingHaptics.duration(0, 1f));
    assertEquals(0, TypingHaptics.amplitude(0, 1f));
    assertEquals(1, TypingHaptics.duration(1, 1f));
    assertTrue(TypingHaptics.amplitude(1, 1f) >= 1);
    assertEquals(255, TypingHaptics.amplitude(100, 0f));
    assertEquals(20, TypingHaptics.duration(20, 0f));
    assertEquals(8, TypingHaptics.duration(20, 1f));
  }

  @Test public void hardwareTickNeverOverridesCustomParameters()
  {
    assertTrue(TypingHaptics.useTick(true, false, 20, 60));
    assertFalse(TypingHaptics.useTick(false, false, 20, 60));
    assertFalse(TypingHaptics.useTick(true, true, 20, 60));
    assertFalse(TypingHaptics.useTick(true, false, 19, 60));
    assertFalse(TypingHaptics.useTick(true, false, 20, 61));
  }
}
