package juloo.keyboard2.staged;

import static org.junit.Assert.*;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.Test;

public class SentenceCompletionsTest
{
  @Test public void searchPreservesRankWithinEachPrefixBucket() throws Exception
  {
    String rows = "今天出门\n今天早上吃饭\n今天出太阳\n今天出远门\n今天出差\n明天起床\n𠮷野家\n";
    SentenceCompletions sentences = new SentenceCompletions(
        new ByteArrayInputStream(rows.getBytes(StandardCharsets.UTF_8)));
    List<Composer.Candidate> matches = sentences.complete(" 今天出 ");
    assertEquals(3, matches.size());
    assertEquals("门", matches.get(0).text);
    assertEquals("太阳", matches.get(1).text);
    assertEquals("远门", matches.get(2).text);
    assertEquals("家", sentences.complete("𠮷野").get(0).text);
    assertTrue(sentences.complete("明天起床").isEmpty());
  }
}
