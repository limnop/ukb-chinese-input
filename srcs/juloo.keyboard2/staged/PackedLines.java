package juloo.keyboard2.staged;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Newline-delimited UTF-8 data sorted by the searchable prefix. */
final class PackedLines
{
  private final byte[] _data;
  private final int[] _offsets;

  PackedLines(InputStream source) throws IOException
  {
    try (InputStream in = source)
    {
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      byte[] buffer = new byte[32768];
      int read;
      while ((read = in.read(buffer)) != -1)
        bytes.write(buffer, 0, read);
      _data = bytes.toByteArray();
    }
    int count = 0;
    for (byte b : _data)
      if (b == '\n')
        count++;
    if (_data.length > 0 && _data[_data.length - 1] != '\n')
      throw new IOException("Truncated dictionary");
    _offsets = new int[count + 1];
    int line = 0;
    for (int i = 0; i < _data.length; i++)
      if (_data[i] == '\n')
        _offsets[++line] = i + 1;
  }

  int size() { return _offsets.length - 1; }
  int start(int line) { return _offsets[line]; }
  int end(int line) { return _offsets[line + 1] - 1; }
  byte at(int offset) { return _data[offset]; }

  String text(int start, int end)
  {
    return new String(_data, start, end - start, StandardCharsets.UTF_8);
  }

  boolean starts_with(int line, byte[] prefix)
  {
    return compare_prefix(line, prefix) == 0;
  }

  int first(byte[] prefix)
  {
    return bound(prefix, false);
  }

  int after(byte[] prefix)
  {
    return bound(prefix, true);
  }

  private int bound(byte[] prefix, boolean after_matches)
  {
    int low = 0, high = size();
    while (low < high)
    {
      int mid = (low + high) >>> 1;
      int comparison = compare_prefix(mid, prefix);
      if (comparison < 0 || (comparison == 0 && after_matches))
        low = mid + 1;
      else
        high = mid;
    }
    return low;
  }

  private int compare_prefix(int line, byte[] prefix)
  {
    int start = start(line);
    int length = Math.min(prefix.length, end(line) - start);
    for (int i = 0; i < length; i++)
    {
      int diff = (_data[start + i] & 0xff) - (prefix[i] & 0xff);
      if (diff != 0)
        return diff;
    }
    return length - prefix.length;
  }
}
