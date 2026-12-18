package juloo.keyboard2.staged;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Exact continuations, grouped by their first two code points in the asset. */
final class SentenceCompletions
{
  private final PackedLines _lines;

  SentenceCompletions(InputStream source) throws IOException
  {
    _lines = new PackedLines(source);
  }

  List<Composer.Candidate> complete(String prefix)
  {
    prefix = prefix.trim();
    if (prefix.codePointCount(0, prefix.length()) < 2)
      return Collections.emptyList();
    byte[] bucket = prefix.substring(0, prefix.offsetByCodePoints(0, 2))
      .getBytes(StandardCharsets.UTF_8);
    byte[] query = prefix.getBytes(StandardCharsets.UTF_8);
    List<Composer.Candidate> matches = new ArrayList<>();
    for (int line = _lines.first(bucket); line < _lines.size()
        && _lines.starts_with(line, bucket); line++)
    {
      int start = _lines.start(line) + query.length, end = _lines.end(line);
      if (start < end && _lines.starts_with(line, query))
      {
        matches.add(new Composer.Candidate(_lines.text(start, end)));
        if (matches.size() == 3)
          break;
      }
    }
    return matches;
  }
}
