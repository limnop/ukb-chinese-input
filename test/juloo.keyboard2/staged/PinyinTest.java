package juloo.keyboard2.staged;

import static org.junit.Assert.*;
import java.util.Arrays;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** Buffer/decoder contract tests. Real decoding is exercised on Android. */
public class PinyinTest
{
  private Pinyin.Engine previous;
  private FakeEngine decoder;
  private static class FakeEngine implements Pinyin.Engine
  {
    String input, context, predictionContext, learnedInput, learnedWord, learnedContext;
    int queries;
    final List<Composer.Candidate> results = Arrays.asList(
        new Composer.Candidate("西安"), new Composer.Candidate("西", null, 3));
    public List<Composer.Candidate> candidates(String i, String c)
      { queries++; input = i; context = c; return results; }
    public List<Composer.Candidate> predict_continuation(String c)
      { predictionContext = c; return results; }
    public void record_selection(String i, String w, String c)
      { learnedInput = i; learnedWord = w; learnedContext = c; }
  }
  @Before public void setup()
  {
    previous = Pinyin.engine;
    decoder = new FakeEngine();
    Pinyin.engine = decoder;
  }
  @After public void restore() { Pinyin.engine = previous; }
  private Pinyin typed(String input)
  {
    Pinyin p = new Pinyin();
    assertTrue(p.type(input));
    return p;
  }
  @Test public void decoderReceivesUnsegmentedInputAndKeepsItsOrder()
  {
    Pinyin p = typed("Xi’An");
    assertSame(decoder.results, p.candidates());
    assertEquals("xi'an", decoder.input);
    assertEquals("Xi'An", p.text());
    assertEquals(5, p.cursor());
  }
  @Test public void punctuationStaysWithTheReadingUntilSelection()
  {
    Pinyin p = typed("xian");
    assertTrue(p.type("，"));
    assertTrue(p.type("xian"));
    assertTrue(p.type("？！"));
    assertEquals("xian，xian？！", p.text());
    List<Composer.Candidate> words = p.candidates();
    assertEquals("西安，西安？！", words.get(0).text);
    assertEquals("西安，", words.get(1).text);
    assertEquals("xian？！", p.accept(words.get(1)));
    assertEquals("西安？！", p.candidates().get(0).text);
    assertEquals("", p.accept(p.candidates().get(0)));
    assertNull(decoder.learnedInput);
    assertFalse(p.type("。"));
  }

  @Test public void punctuationCanBeEditedInPlace()
  {
    Pinyin p = typed("xianxian");
    p.move_cursor(-4);
    assertTrue(p.type("…"));
    assertEquals("西安…西安", p.candidates().get(0).text);
    assertTrue(p.backspace());
    assertEquals("xianxian", p.text());
    assertSame(decoder.results, p.candidates());
  }

  @Test public void unavailableEngineHasNoLegacyCandidates()
  {
    Pinyin.engine = null;
    assertTrue(typed("nihao").candidates().isEmpty());
  }
  @Test public void uppercaseLettersKeepTheirCaseWithoutChangingDecodingOrLearning()
  {
    Pinyin p = typed("NiHaO");
    p.candidates();
    assertEquals("nihao", decoder.input);
    assertEquals("NiHaO", p.text());
    assertEquals("O", p.accept(new Composer.Candidate("你好", null, 4)));
    assertEquals("niha", decoder.learnedInput);
    assertTrue(typed("V1+2").is_v_mode());
    assertTrue(typed("Umumu").is_special_mode());
    assertFalse(typed("I").is_prediction_mode());
  }
  @Test public void partialSelectionUsesRawOffsetsAndUpdatesContext()
  {
    Pinyin p = typed("xi'an");
    p.set_context("去");
    assertEquals("an", p.accept(decoder.results.get(1)));
    assertEquals("xi'", decoder.learnedInput);
    assertEquals("西", decoder.learnedWord);
    assertEquals("去", decoder.learnedContext);
    p.candidates();
    assertEquals("去西", decoder.context);
    assertEquals(2, p.cursor());
  }
  @Test public void boundarySeparatorIsRemovedWithSelectedPrefix()
  {
    Pinyin p = typed("xi'an");
    assertEquals("an", p.accept(new Composer.Candidate("西", null, 2)));
    assertEquals(2, p.cursor());
  }
  @Test public void wholeSelectionClearsBuffer()
  {
    Pinyin p = typed("xi'an");
    assertEquals("", p.accept(decoder.results.get(0)));
    assertEquals("xi'an", decoder.learnedInput);
    assertEquals(0, p.cursor());
    assertFalse(p.backspace());
  }
  @Test public void editsAtCaretPreserveWholeQuery()
  {
    Pinyin p = typed("nihao");
    assertTrue(p.move_cursor(-3));
    assertTrue(p.backspace());
    assertEquals("nhao", p.text());
    assertTrue(p.type("i"));
    p.candidates();
    assertEquals("nihao", decoder.input);
    assertEquals(2, p.cursor());
    assertTrue(p.move_cursor(-99));
    assertFalse(p.backspace());
    assertTrue(p.move_cursor(99));
    assertFalse(p.move_cursor(1));
  }
  @Test public void movingTheCaretReusesCandidatesUntilTheInputOrContextChanges()
  {
    Pinyin p = typed("nihao");
    p.candidates();
    assertTrue(p.move_cursor(-1));
    p.candidates();
    assertEquals(1, decoder.queries);

    assertTrue(p.backspace());
    p.candidates();
    assertEquals(2, decoder.queries);
    p.set_context("今天");
    p.candidates();
    assertEquals(3, decoder.queries);
    p.invalidate_candidates();
    p.candidates();
    assertEquals(4, decoder.queries);
  }
  @Test public void separatorsAreEditableAndRejectedTextIsAtomic()
  {
    Pinyin p = typed("xi'");
    assertTrue(p.backspace());
    assertEquals("xi", p.text());
    assertFalse(p.type("an!"));
    assertFalse(p.type(" "));
    assertFalse(p.type(""));
    assertEquals("xi", p.text());
  }
  @Test public void resetAndContextChangesCannotReuseStaleContext()
  {
    Pinyin p = typed("ni");
    p.set_context("昨天");p.candidates();
    p.set_context("今天");p.candidates();
    assertEquals("今天", decoder.context);
    p.reset();p.type("hao");p.candidates();
    assertEquals("", decoder.context);
    assertEquals("hao", decoder.input);
  }
  @Test public void vModeKeepsExpressionDigitsAndOperators()
  {
    Pinyin p = typed("v12.5*(3-1)");
    assertTrue(p.is_v_mode());
    assertTrue(p.is_special_mode());
    p.candidates();
    assertEquals("v12.5*(3-1)", decoder.input);
    assertEquals("", p.accept(new Composer.Candidate("25")));
    assertNull(decoder.learnedWord);
    assertFalse(p.is_special_mode());
    assertFalse(typed("nv").is_v_mode());
    assertFalse(typed("ni").type("2"));
  }

  @Test public void predictionUsesOnlyTheCurrentSentenceAndDoesNotLearnTheTrigger()
  {
    Pinyin p = typed("i");
    p.set_context("昨天回家了。\n今天下午， ");
    assertTrue(p.is_prediction_mode());
    assertSame(decoder.results, p.candidates());
    assertEquals("今天下午", decoder.predictionContext);
    assertEquals("", p.accept(new Composer.Candidate("开会")));
    assertFalse(p.is_prediction_mode());
    assertNull(decoder.learnedInput);
  }

  @Test public void typingAfterPredictionKeepsTheTriggerInTheInput()
  {
    Pinyin p = typed("i");
    p.set_context("你好。 」 ");
    assertTrue(p.candidates().isEmpty());
    assertNull(decoder.predictionContext);
    assertTrue(p.type("P"));
    assertFalse(p.is_prediction_mode());
    assertEquals("iP", p.text());
    assertEquals(2, p.cursor());
    p.candidates();
    assertEquals("ip", decoder.input);
    assertTrue(p.move_cursor(-1));
    assertTrue(p.backspace());
    assertEquals("P", p.text());
    assertFalse(p.is_prediction_mode());
  }

  @Test public void predictionUsesTheCommaStyleOnBothSidesOfTheCurrentParagraph()
  {
    assertEquals(",", predictedComma("先写一段，分开。\n中文, 继续|"));
    assertEquals(",", predictedComma("One clause| then another, later.\n隔一段，继续"));
    assertEquals("，", predictedComma("这一段, 再写|下一部分，结束"));
    assertEquals("，", predictedComma("另一段, 有逗号\n当前段|没有逗号"));
    StringBuilder longParagraph = new StringBuilder("前面,");
    for (int i = 0; i < 80; i++)
      longParagraph.append("字");
    assertEquals(",", predictedComma(longParagraph + "|后续"));
  }

  @Test public void predictionDoesNotOfferADuplicateOrSentenceInitialComma()
  {
    assertNull(predictedComma("你好， |接下来"));
    assertNull(predictedComma("你好| ,接下来"));
    assertNull(predictedComma("你好|。"));
    assertNull(predictedComma("你好。\n|下一段"));
  }

  private String predictedComma(String markedParagraph)
  {
    int cursor = markedParagraph.indexOf('|');
    Pinyin p = typed("i");
    p.set_prediction_context(markedParagraph.replace("|", ""), cursor, true);
    for (Composer.Candidate candidate : p.candidates())
    {
      if (candidate.text.equals(",") || candidate.text.equals("，"))
        return candidate.text;
    }
    return null;
  }

  @Test public void predictionOffersCommaWithoutWordCandidates()
  {
    Pinyin.engine = null;
    Pinyin p = typed("i");
    String text = "No match, keep going";
    p.set_prediction_context(text, text.length(), true);
    assertEquals(1, p.candidates().size());
    Composer.Candidate comma = p.candidates().get(0);
    assertEquals(",", comma.text);
    assertEquals("", p.accept(comma));
  }

  @Test public void componentSelectionsDoNotLearnComponentCodeAsPinyin()
  {
    Pinyin p = typed("umumu");
    assertTrue(p.is_special_mode());
    assertFalse(p.is_v_mode());
    p.accept(new Composer.Candidate("林"));
    assertNull(decoder.learnedWord);
    assertEquals("",p.text());
  }
  @Test public void modesCanBeDeletedAndReset()
  {
    Pinyin p = typed("v1+");
    assertTrue(p.backspace());assertEquals("v1",p.text());
    p.reset();assertFalse(p.is_special_mode());
    p.type("u");assertTrue(p.backspace());assertFalse(p.is_special_mode());
  }

  private Pinyin sequence(String input)
  {
    Pinyin p = new Pinyin();
    for (int i = 0; i < input.length(); i++)
    {
      assertTrue(p.type(input.substring(i, i + 1)));
      p.candidates();
    }
    return p;
  }

  @Test public void mixedEnglishKeepsCaseAndNormalChineseAlternatives()
  {
    Pinyin p = sequence("xianGitHubxian");
    assertEquals("西安GitHub西安", p.candidates().get(0).text);
    assertTrue(BundledPinyinLookup.contains(p.candidates(), "西安"));
    assertEquals("", p.accept(p.candidates().get(0)));
    assertNull(decoder.learnedInput);
    assertEquals("西安AI，西安hello", sequence("xianAI，xianhello").candidates().get(0).text);
    assertEquals("USB西安", sequence("USBxian").candidates().get(0).text);
    assertEquals("西安", sequence("ai").candidates().get(0).text);
  }

  @Test public void explicitEnglishPreservesSpacesDigitsPunctuationAndOffsets()
  {
    Pinyin p = sequence("xian`My vv2.0!`xian");
    assertFalse(p.in_english_span());
    assertEquals("西安My vv2.0!西安", p.candidates().get(0).text);
    assertEquals("西安My vv2.0!", p.candidates().get(1).text);
    assertEquals("xian", p.accept(p.candidates().get(1)));
    assertEquals(4, p.cursor());
    assertNull(decoder.learnedInput);
    assertEquals("西安", p.candidates().get(0).text);
    assertEquals("foo西安bar", sequence("`foo`xian`bar`").candidates().get(0).text);
  }

  @Test public void explicitEnglishCanBeEditedAndClosed()
  {
    Pinyin p = sequence("xian，`foo`");
    assertTrue(p.backspace());
    assertTrue(p.in_english_span());
    assertTrue(p.type("2"));
    assertTrue(p.type("`"));
    assertFalse(p.in_english_span());
    assertEquals("西安，foo2", p.candidates().get(0).text);
    assertTrue(p.move_cursor(-1));
    assertTrue(p.in_english_span());
    assertTrue(p.type("!"));
    assertEquals("西安，foo2!", p.candidates().get(0).text);
    assertEquals("xian，`foo2!`", p.text());
  }
}
