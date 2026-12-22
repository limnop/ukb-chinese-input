package juloo.keyboard2;

import static org.junit.Assert.*;
import org.junit.Test;

public class AsterHeightTest
{
  @Test public void addingRowsKeepsPortraitAreaConstant()
  {
    for (int height : new int[]{1920, 2400, 2700})
      for (float units : new float[]{3.95f, 4.7f, 5f})
        assertEquals(height / 4f, Theme.rowHeight(height / 4, units, height, 120) * units, .01f);
  }

  @Test public void legacyAndLandscapeKeepTheirReferenceRow()
  {
    assertEquals(170f, Theme.rowHeight(0, 4.7f, 2400, 170), .01f);
    assertEquals(120f, Theme.rowHeight(0, 3.95f, 1080, 120), .01f);
  }

  @Test public void candidateSpaceIsReservedAtMaximumHeight()
  {
    assertEquals(2200f, Theme.rowHeight(2400, 4.7f, 2400, 200) * 4.7f, .01f);
  }
}
