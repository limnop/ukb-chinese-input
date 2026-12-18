package juloo.keyboard2.staged;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** U-mode component-pinyin lookup over the bundled, sorted TSV. */
public final class ComponentLookup
{
  private static final int MAX_CANDIDATES = 1000;
  private final PackedLines _lines;
  private final int[] _frequencies;

  public ComponentLookup(InputStream source) throws IOException
  {
    _lines = new PackedLines(source);
    _frequencies = new int[_lines.size()];
    for (int line = 0; line < _lines.size(); line++)
    {
      int end = _lines.end(line);
      int field = end;
      while (field > _lines.start(line) && _lines.at(field - 1) != '\t')
        field--;
      int frequency = 0;
      for (int i = field; i < end; i++)
        frequency = frequency * 10 + _lines.at(i) - '0';
      _frequencies[line] = frequency;
    }
  }

  public List<Composer.Candidate> candidates(String input)
  {
    byte[] prefix = input.replace("'", "").getBytes(StandardCharsets.UTF_8);
    if (prefix.length == 0)
      return Collections.emptyList();
    int first = _lines.first(prefix);
    long[] matches = new long[_lines.after(prefix) - first];
    for (int i = 0; i < matches.length; i++)
    {
      int line = first + i;
      // Sort exact codes first, then higher frequencies, then asset order.
      long rank = ((long)(Integer.MAX_VALUE - _frequencies[line]) << 32) | line;
      if (_lines.at(_lines.start(line) + prefix.length) == '\t')
        rank |= Long.MIN_VALUE;
      matches[i] = rank;
    }
    Arrays.sort(matches);
    List<Composer.Candidate> candidates = new ArrayList<>();
    Set<String> seen = new HashSet<>();
    for (long match : matches)
    {
      int line = (int)match, end = _lines.end(line);
      int word = next_field(_lines.start(line) + prefix.length, end);
      int reading = next_field(word, end);
      int frequency = next_field(reading, end);
      if (frequency >= end)
        continue;
      String text = _lines.text(word, reading - 1);
      if (seen.add(text))
      {
        candidates.add(new Composer.Candidate(text, _lines.text(reading, frequency - 1)));
        if (candidates.size() == MAX_CANDIDATES)
          break;
      }
    }
    return candidates;
  }

  private int next_field(int offset, int end)
  {
    while (offset < end && _lines.at(offset) != '\t')
      offset++;
    return offset + 1;
  }
}
