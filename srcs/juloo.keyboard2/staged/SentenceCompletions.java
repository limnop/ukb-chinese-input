package juloo.keyboard2.staged;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Exact continuations of long dictionary phrases and punctuated verse. */
final class SentenceCompletions
{
  private final Map<String, List<String>> _by_prefix = new HashMap<>();

  SentenceCompletions(Reader source) throws IOException
  {
    try (BufferedReader reader = new BufferedReader(source))
    {
      String phrase;
      while ((phrase = reader.readLine()) != null)
      {
        if (phrase.codePointCount(0, phrase.length()) < 3)
          continue;
        String key = phrase.substring(0, phrase.offsetByCodePoints(0, 2));
        List<String> bucket = _by_prefix.get(key);
        if (bucket == null)
        {
          bucket = new ArrayList<>();
          _by_prefix.put(key, bucket);
        }
        bucket.add(phrase);
      }
    }
  }

  List<Composer.Candidate> complete(String prefix)
  {
    prefix = prefix.trim();
    if (prefix.codePointCount(0, prefix.length()) < 2)
      return Collections.emptyList();
    List<String> bucket = _by_prefix.get(prefix.substring(0, prefix.offsetByCodePoints(0, 2)));
    if (bucket == null)
      return Collections.emptyList();
    List<Composer.Candidate> matches = new ArrayList<>();
    for (String phrase : bucket)
    {
      if (phrase.length() > prefix.length() && phrase.startsWith(prefix))
      {
        matches.add(new Composer.Candidate(phrase.substring(prefix.length())));
        if (matches.size() == 3)
          break;
      }
    }
    return matches;
  }
}
