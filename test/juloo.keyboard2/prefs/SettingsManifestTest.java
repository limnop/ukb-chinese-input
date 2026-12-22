package juloo.keyboard2.prefs;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Map;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.w3c.dom.NodeList;
import static org.junit.Assert.*;

public class SettingsManifestTest
{
  private static String[] values(String file, String name) throws Exception
  {
    NodeList arrays = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(new File("res/values/" + file + ".xml")).getElementsByTagName("string-array");
    for (int i = 0; i < arrays.getLength(); i++)
    {
      org.w3c.dom.Element array = (org.w3c.dom.Element)arrays.item(i);
      if (!name.equals(array.getAttribute("name"))) continue;
      NodeList items = array.getElementsByTagName("item");
      String[] values = new String[items.getLength()];
      for (int j = 0; j < values.length; j++) values[j] = items.item(j).getTextContent();
      return values;
    }
    throw new AssertionError(name);
  }

  private final SettingsManifest parser;
  public SettingsManifestTest() throws Exception
  {
    parser = new SettingsManifest(values("layouts", "pref_layout_values"),
        values("arrays", "pref_theme_values"));
  }

  private void invalid(int line, String text)
  {
    try { parser.parse(text); fail(text); }
    catch (SettingsManifest.Invalid e) { assertEquals(text, line, e.line); }
  }

  @Test public void obsoleteDictionaryOptionCannotBeReenabled()
  {
    invalid(3, "version=1\n[typing]\nsuggestions=true");
  }

  @Test public void swipeProtectionRequiresValidOptions()
  {
    invalid(3, "version=1\n[typing]\npinyin_swipe_strength=101");
    invalid(3, "version=1\n[typing]\npinyin_swipe_strength=-1");
    invalid(3, "version=1\n[typing]\npinyin_swipe_guard=1");
  }

  @Test public void exampleUsesRealLayoutsAndStorageKeys() throws Exception
  {
    Map<String,Object> plan = parser.parse(new String(Files.readAllBytes(
        new File("doc/aster-example.toml").toPath()), "UTF-8"));
    assertEquals(16, plan.size());
    assertEquals(true, plan.get("pinyin_swipe_guard"));
    assertEquals(50, plan.get("pinyin_swipe_strength"));
    assertEquals(60, plan.get("vibrate_strength"));
    assertEquals(false, plan.get("vibrate_adaptive"));
    assertEquals(20, plan.get("vibrate_duration"));
    assertEquals(45, plan.get("keypress_volume"));
    assertEquals(Arrays.asList("latn_qwerty_us", "latn_pinyin_zh"), plan.get("layouts"));
    assertEquals("no_symbols", plan.get("number_row"));
    assertEquals(false, plan.get("extra_key_compose"));
    assertEquals(true, plan.get("extra_key_alt"));
    assertEquals(false, plan.get("autocapitalisation"));
    assertEquals(25, plan.get("keyboard_height"));
    assertEquals(12, plan.get("margin_bottom_portrait"));
    assertEquals(true, plan.get("vibrate_linear"));
    assertFalse(plan.containsKey("version"));
  }

  @Test public void commentsAndColorAreDistinct() throws Exception
  {
    Map<String,Object> plan = parser.parse("\uFEFF# comment\r\nversion=1\r\n[appearance]\r\ntheme=\"monetdark\"\r\nmonet_seed=\"#00ffAa\" # green");
    assertEquals(2, plan.size());
    assertEquals("monetdark", plan.get("theme"));
    assertEquals(0xff00ffaa, plan.get("monet_seed"));
    assertEquals(0, parser.parse("version=1\n[appearance]\nmonet_seed=\"system\"").get("monet_seed"));
  }

  @Test public void rejectsBadHeadersAndDuplicates()
  {
    invalid(1, "");
    invalid(1, "version=2");
    invalid(1, "[keys]\nalt=true");
    invalid(2, "version=1\n[unknown]");
    invalid(2, "version=1\n[keys]");
    invalid(4, "version=1\n[keys]\nalt=true\nalt=false");
    invalid(4, "version=1\n[keys]\nalt=true\n[keys]");
  }

  @Test public void refusesInvalidTypesAndInternalPreferences()
  {
    for (String field : new String[]{"sound=1", "sound=\"true\"", "linear=TRUE", "version=6",
        "aster_defaults=true", "strength=-1", "strength=101", "adaptive=1", "duration_ms=-1", "duration_ms=101", "duration_ms=999999999999",
        "duration_ms=1.2", "sound=true; run()", "sound=true=false"})
      invalid(3, "version=1\n[feedback]\n" + field);
  }

  @Test public void rejectsInvalidChoicesAndLayouts()
  {
    for (String raw : new String[]{"[]", "[\"custom\"]", "[\"bad\"]", "[\"system\",]",
        "[\"system\",\"system\"]", "\"system\"", "[\"system]"})
      invalid(3, "version=1\n[layout]\nlayouts=" + raw);
    for (String field : new String[]{"theme=\"group:system\"", "theme=\"invalid\"", "monet_seed=\"#abc\"",
        "height_portrait=9", "height_portrait_unfolded=51", "margin_bottom_landscape=121"})
      invalid(3, "version=1\n[appearance]\n" + field);
  }

  @Test public void keypressVolumeAcceptsOnlyWholePercentages() throws Exception
  {
    String prefix = "version=1\n[feedback]\nvolume=";
    for (int volume : new int[]{0, 1, 100})
      assertEquals(volume, parser.parse(prefix + volume).get("keypress_volume"));
    for (String value : new String[]{"-1", "101", "0.5", "true"})
      invalid(3, prefix + value);
  }

  @Test public void invalidInputDoesNotLeakIntoNextPlan() throws Exception
  {
    invalid(5, "version=1\n[keys]\nalt=true\n# comment\ninvalid");
    Map<String,Object> plan = parser.parse("version=1\n[feedback]\nduration_ms=0");
    assertEquals(1, plan.size());
    assertEquals(0, plan.get("vibrate_duration"));
  }
}
