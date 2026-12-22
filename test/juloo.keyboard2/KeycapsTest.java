package juloo.keyboard2;

import java.util.HashMap;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

public class KeycapsTest
{
  @Test public void plainOverridesAndRemovalRestoresInheritance()
  {
    Map<String,String> values = new HashMap<>();
    assertEquals("plain", Keycaps.resolve(values, "q", "letters"));
    values.put("all", "grid/25");
    values.put("letters", "dots/50");
    values.put("q", "plain/32");
    assertEquals("plain/32", Keycaps.resolve(values, "q", "letters"));
    values.remove("q");
    assertEquals("dots/50", Keycaps.resolve(values, "q", "letters"));
    assertEquals("grid/25", Keycaps.resolve(values, "2", "numbers"));
  }

  @Test public void semanticTargetsSurviveLayoutRecreation()
  {
    KeyboardData.Key q = LayoutLandscapeModifierTest.key("q",1);
    assertEquals("letters", Keycaps.group(q));
    assertEquals("numbers", Keycaps.group(LayoutLandscapeModifierTest.key("3",1)));
    assertEquals(Keycaps.id(q),Keycaps.id(LayoutLandscapeModifierTest.key("q",2)));
    assertNotEquals(Keycaps.id(q),Keycaps.id(LayoutLandscapeModifierTest.key("w",1)));
  }
}
