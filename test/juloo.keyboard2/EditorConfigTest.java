package juloo.keyboard2;

import android.text.InputType;
import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class EditorConfigTest
{
  @Test
  public void onlyChineseLayoutsUseTheCandidateStrip()
  {
    assertEquals(true, KeyboardData.is_chinese_script("pinyin"));
    assertEquals(true, KeyboardData.is_chinese_script("zhuyin"));
    for (String script : new String[]{null, "latin", "cyrillic", "arabic", "hangul", "kana"})
      assertEquals(false, KeyboardData.is_chinese_script(script));
  }

  @Test
  public void password_editor_detection()
  {
    assertEquals(true, EditorConfig._is_password(
          InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD));
    assertEquals(true, EditorConfig._is_password(
          InputType.TYPE_CLASS_TEXT
          | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD));
    assertEquals(true, EditorConfig._is_password(
          InputType.TYPE_CLASS_TEXT
          | InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD));
    assertEquals(false, EditorConfig._is_password(
          InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_NORMAL));
    assertEquals(false, EditorConfig._is_password(
          InputType.TYPE_CLASS_TEXT
          | InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE
          | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS));
    assertEquals(false, EditorConfig._is_password(InputType.TYPE_NULL));
    assertEquals(false, EditorConfig._is_password(InputType.TYPE_CLASS_NUMBER));
  }
}
