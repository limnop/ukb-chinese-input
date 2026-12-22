package juloo.keyboard2;

import static org.junit.Assert.*;
import org.junit.Test;

public class MonetPaletteTest
{
  @Test public void toneBoundsHoldForSeedExtremes()
  {
    for (int seed : new int[]{0xff000000, 0xffffffff, 0xffff0000, 0xff00ff00, 0xff0000ff})
      for (boolean light : new boolean[]{true, false})
      {
        MonetPalette p = new MonetPalette(seed, light);
        for (int key : new int[]{p.key, p.space, p.action, p.pressed})
        {
          assertEquals(255, key >>> 24);
          for (int shift = 0; shift <= 16; shift += 8)
          {
            int difference = ((key >>> shift) & 255) - ((p.label >>> shift) & 255);
            assertTrue(light ? difference > 100 : difference < -100);
          }
        }
      }
  }
}
