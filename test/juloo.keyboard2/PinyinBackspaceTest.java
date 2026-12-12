package juloo.keyboard2;

import static org.junit.Assert.*;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import juloo.keyboard2.staged.Composer;
import juloo.keyboard2.suggestions.Suggestions;
import org.junit.Test;

public class PinyinBackspaceTest
{
  @Test public void deletingLastLetterRefreshesStripWithDictionarySuggestionsDisabled()
  {
    List<String> displayed = new ArrayList<>();
    KeyEventHandler handler = new KeyEventHandler(receiver_without_editor(), null);
    handler.set_layout_script("pinyin", false);
    Suggestions strip = new Suggestions(row -> displayed.add(handler.composing_text()), null);
    handler._suggestions = strip;
    handler._composer.type("ni");
    handler.send_composition();
    handler.handle_backspace();
    handler._composer.move_cursor(-1);
    handler.handle_backspace();
    assertEquals("n", handler.composing_text());
    handler._composer.move_cursor(1);
    handler.handle_backspace();
    assertEquals(Arrays.asList("ni", "n", ""), displayed);
    assertEquals(0, handler.composing_cursor());
    assertTrue(strip.candidates.isEmpty());
  }

  @Test public void physicalEnglishClearsCandidatesAndIgnoresStaleCandidateTaps()
  {
    Suggestions strip = new Suggestions(row -> {}, null);
    KeyEventHandler handler = new KeyEventHandler(receiver_without_editor(), strip);
    handler.set_layout_script("pinyin", true);
    Composer.Candidate stale = new Composer.Candidate("你好");
    strip.composition_candidates(Collections.singletonList(stale));

    handler.set_layout_script(null, true);
    handler.currently_typed_word("你好中国");
    assertTrue(strip.candidates.isEmpty());
    handler.suggestion_entered(stale);
  }

  @Test public void leavingChineseClearsTheSoftCandidateRowAndIgnoresDelayedUpdates()
  {
    Suggestions strip = new Suggestions(row -> {}, null);
    KeyEventHandler handler = new KeyEventHandler(receiver_without_editor(), strip);
    handler.set_layout_script("pinyin", false);
    Composer.Candidate stale = new Composer.Candidate("你好");
    strip.composition_candidates(Collections.singletonList(stale));

    handler.set_layout_script("latin", false);
    assertTrue(strip.candidates.isEmpty());
    strip.composition_candidates(Collections.singletonList(stale));
    handler.currently_typed_word("你好中国");
    assertTrue(strip.candidates.isEmpty());
    handler.suggestion_entered(stale);
  }

  @Test public void softLayoutSwitchLetsTheDestinationCommitMixedCasePinyin()
  {
    Suggestions strip = new Suggestions(row -> {}, null);
    KeyEventHandler[] handler = new KeyEventHandler[1];
    KeyEventHandler.IReceiver receiver = (KeyEventHandler.IReceiver)Proxy.newProxyInstance(
        getClass().getClassLoader(), new Class<?>[]{KeyEventHandler.IReceiver.class},
        (proxy, method, args) -> {
          switch (method.getName())
          {
            case "getHandler":
            case "getCurrentInputConnection":
              return null;
            case "handle_event_key":
              assertEquals("NiHaO", handler[0].composing_text());
              handler[0].set_layout_script("latin", false);
              return null;
            default:
              throw new AssertionError("Unexpected editor access: " + method.getName());
          }
        });
    handler[0] = new KeyEventHandler(receiver, strip);
    handler[0].set_layout_script("pinyin", false);
    handler[0]._composer.type("NiHaO");
    handler[0].key_up(KeyValue.getKeyByName("switch_forward"), Pointers.Modifiers.EMPTY);
    assertFalse(handler[0].has_composition());
  }

  @Test public void englishTypingClearsCandidatesWithoutWaitingForALayoutSwitch()
  {
    Suggestions strip = new Suggestions(row -> {}, null);
    KeyEventHandler handler = new KeyEventHandler(receiver_without_editor(), strip);
    handler.set_layout_script("latin", false);
    Composer.Candidate stale = new Composer.Candidate("hello");
    strip.composition_candidates(Collections.singletonList(stale));

    handler.currently_typed_word("hel");
    assertTrue(strip.candidates.isEmpty());
    handler.suggestion_entered(stale);
  }

  private KeyEventHandler.IReceiver receiver_without_editor()
  {
    return (KeyEventHandler.IReceiver)Proxy.newProxyInstance(
        getClass().getClassLoader(), new Class<?>[]{KeyEventHandler.IReceiver.class},
        (proxy, method, args) -> {
          if (method.getName().equals("getHandler")) return null;
          throw new AssertionError("Unexpected editor access: " + method.getName());
        });
  }
}
