package juloo.keyboard2;

import org.junit.Test;
import static org.junit.Assert.*;
import static juloo.keyboard2.PinyinSwipeGuard.*;

public class PinyinSwipeGuardTest
{
  @Test public void pauseAndZeroRestoreNormalDistance()
  {
    assertEquals(0f, extra(-1, true, false, 50), 0f);
    assertEquals(0f, extra(350, true, false, 50), 0f);
    assertEquals(0f, extra(80, true, true, 0), 0f);
    assertEquals(0f, extra(220, false, false, 50), 0f);
    assertTrue(allow(50, 50, 0, 0, 100, 0));
  }

  @Test public void overlappingThumbsReceiveMostProtection()
  {
    assertEquals(.2f, extra(200, true, false, 50), .001f);
    assertEquals(.4f, extra(100, true, false, 50), .001f);
    assertEquals(.6f, extra(100, false, true, 50), .001f);
    assertFalse(allow(70, 70, 0, 0, 100, .4f));
    assertFalse(allow(90, 90, 0, 0, 100, .6f));
    assertTrue(allow(150, 150, 0, 0, 100, .6f));
  }

  @Test public void deliberateMotionGetsThroughEarlier()
  {
    assertFalse(allow(135, 0, 0, 50, 100, .6f));
    assertTrue(allow(135, 0, 50, 0, 100, .6f));
    assertTrue(allow(135, 0, 0, 0, 100, .6f));
    assertTrue(allow(-100, -100, -25, -25, 100, .6f));
  }

  @Test public void onlyProtectLettersAndPrintableSymbols()
  {
    assertTrue(letter(KeyValue.makeCharKey('g')));
    assertFalse(letter(KeyValue.makeCharKey(' ')));
    assertFalse(letter(KeyValue.makeCharKey('1')));
    assertFalse(symbol(KeyValue.makeCharKey('a')));
    assertFalse(symbol(KeyValue.makeCharKey(' ')));
    assertFalse(symbol(null));
    assertTrue(symbol(KeyValue.makeCharKey('，')));
    assertTrue(symbol(KeyValue.makeCharKey('7')));
  }
}
