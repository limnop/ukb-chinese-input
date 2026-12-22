package juloo.keyboard2.staged;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Android composition buffer for WowType. Decoding, segmentation, ranking and
    learning belong to the native engine; this class only edits raw input and
    applies the engine's consumed-input offsets. */
public final class Pinyin implements Composer
{
  public interface Engine
  {
    List<Composer.Candidate> candidates(String input, String context);
    default boolean has_shortcut(String input) { return false; }
    default List<Composer.Candidate> complete_sentence(String prefix) { return Collections.emptyList(); }
    List<Composer.Candidate> predict_continuation(String context);
    void record_selection(String input, String word, String context);
  }

  /** Published once the native engine finishes loading. No legacy fallback. */
  public static volatile Engine engine;
  private final StringBuilder _keys = new StringBuilder();
  private int _cursor;
  private String _context = "";
  private boolean _predicting;
  private String _prediction_comma;
  private Engine _candidate_engine;
  private List<Composer.Candidate> _candidates;

  private static final String MARKS = "[\\p{P}\\p{Sm}\\p{Sc}\\p{Sk}&&[^'’`]]";
  private static final java.util.regex.Pattern PUNCTUATION =
      java.util.regex.Pattern.compile("(?:" + MARKS + "|`)+");

  // Avoid short lowercase words that are also common pinyin syllables.
  // Match longer names before their prefixes, keeping the original spelling.
  private static final String ENGLISH =
      "`[^`]+(?:`|$)|(?i:chatgpt|openai|github|gitlab|android|iphone|ipad|"
      + "macos|linux|windows|ubuntu|vscode|python|javascript|typescript|kotlin|"
      + "docker|google|chrome|firefox|wechat|telegram|discord|youtube|wifi|"
      + "bluetooth|keyboard|computer|internet|email|server|office|excel|"
      + "powerpoint|software|download|update|hello|world|thanks|thank|please|"
      + "sorry|goodbye|welcome|happy|birthday|coffee|today|tomorrow|weekend|"
      + "friend|love|work|test|code|phone|apple|music|game|video|file|link|app)|[A-Z]{2,}";
  private static final java.util.regex.Pattern MIXED =
      java.util.regex.Pattern.compile(ENGLISH);
  private static final java.util.regex.Pattern SEPARATORS =
      java.util.regex.Pattern.compile(ENGLISH + "|" + MARKS + "+|`");

  public boolean in_english_span()
  {
    boolean inside = false;
    for (int i = _keys.indexOf("`"); i >= 0 && i < _cursor; i = _keys.indexOf("`", i + 1))
      inside = !inside;
    return inside;
  }

  public boolean can_buffer_punctuation(String text)
  {
    return _keys.length() > 0 && !is_special_mode()
        && PUNCTUATION.matcher(text).matches();
  }

  @Override public boolean type(String text)
  {
    if (text.isEmpty()) return false;
    if (can_buffer_punctuation(text) || in_english_span()
        || (text.equals("`") && !is_special_mode()))
    {
      _keys.insert(_cursor, text);
      _cursor += text.length();
      invalidate_candidates();
      return true;
    }
    boolean start_prediction = _keys.length() == 0 && text.equals("i");
    String proposed = new StringBuilder(_keys).insert(_cursor, text).toString();
    boolean calculator = proposed.charAt(0) == 'v' || proposed.charAt(0) == 'V';
    for (int i = 0; i < text.length(); i++)
    {
      char c = text.charAt(i);
      if (!((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
          || c == '\'' || c == '\u2019'
          || (calculator && "0123456789+-*/%^.()×÷".indexOf(c) >= 0))) return false;
    }
    _predicting = start_prediction;
    if (!_predicting)
      _prediction_comma = null;
    for (int i = 0; i < text.length(); i++)
    {
      char c = text.charAt(i);
      _keys.insert(_cursor++, c == '\u2019' ? '\'' : c);
    }
    invalidate_candidates();
    return true;
  }

  private boolean starts_with_english()
  {
    return (starts_with('v') || starts_with('u')) && MIXED.matcher(_keys).lookingAt();
  }

  public boolean is_v_mode() { return starts_with('v') && !starts_with_english(); }
  public boolean is_prediction_mode() { return _predicting; }
  public boolean is_special_mode()
  {
    return is_prediction_mode() || is_v_mode() || (starts_with('u') && !starts_with_english());
  }

  private boolean starts_with(char c)
  {
    return _keys.length() > 0 && Character.toLowerCase(_keys.charAt(0)) == c;
  }

  @Override public boolean backspace()
  {
    if (_cursor == 0) return false;
    _keys.deleteCharAt(--_cursor);
    invalidate_candidates();
    _predicting = false;
    _prediction_comma = null;
    return true;
  }

  @Override public String text() { return _keys.toString(); }
  public String normalized_text() { return text().toLowerCase(Locale.ROOT); }
  @Override public int cursor() { return _cursor; }

  @Override public boolean move_cursor(int delta)
  {
    int next = Math.max(0, Math.min(_keys.length(), _cursor + delta));
    if (next == _cursor) return false;
    _cursor = next;
    return true;
  }

  @Override public List<Composer.Candidate> candidates()
  {
    Engine current = engine;
    if (_keys.length() == 0)
      return Collections.emptyList();
    if (_candidates == null || _candidate_engine != current)
    {
      _candidates = decode_candidates(current);
      _candidate_engine = current;
    }
    return _candidates;
  }

  public void invalidate_candidates()
  {
    _candidates = null;
    _candidate_engine = null;
  }

  // Keep the original key offsets for partial selections. A full first
  // choice joins the best readings without sending punctuation to the decoder.
  private List<Composer.Candidate> segmented_candidates(Engine current, String input, boolean mixed)
  {
    List<Composer.Candidate> choices = new ArrayList<>();
    StringBuilder best = new StringBuilder();
    int start = 0;
    java.util.regex.Matcher marks = (mixed ? SEPARATORS : PUNCTUATION).matcher(input);
    while (start < input.length())
    {
      boolean found = marks.find(start);
      int end = found ? marks.start() : input.length();
      int next = found ? marks.end() : end;
      String literal = input.substring(end, next);
      if (mixed && literal.length() > 2 && literal.startsWith("`") && literal.endsWith("`"))
        literal = literal.substring(1, literal.length() - 1);
      if (end == start)
      {
        best.append(literal);
        start = next;
        continue;
      }
      String code = input.substring(start, end).toLowerCase(Locale.ROOT);
      List<Composer.Candidate> words = current.candidates(code, context_tail(_context + best));
      if (words.isEmpty()) break;
      Composer.Candidate full = null;
      boolean firstSegment = choices.isEmpty();
      for (Composer.Candidate word : words)
      {
        boolean complete = word.consumed <= 0 || word.consumed >= code.length();
        if (complete && full == null) full = word;
        if (firstSegment)
          choices.add(new Composer.Candidate(best.toString() + word.text
              + (complete ? literal : ""), word.annotation,
              complete ? next : start + word.consumed));
      }
      if (full == null) break;
      best.append(full.text).append(literal);
      start = next;
    }
    if (start == input.length() && (choices.isEmpty()
        || !choices.get(0).text.equals(best.toString())))
      choices.add(0, new Composer.Candidate(best.toString()));
    return choices;
  }

  private List<Composer.Candidate> decode_candidates(Engine current)
  {
    if (!is_prediction_mode())
    {
      if (current == null) return Collections.emptyList();
      String raw = text();
      String input = raw.toLowerCase(Locale.ROOT);
      if (is_special_mode()) return current.candidates(input, _context);
      boolean mixed = MIXED.matcher(raw).find();
      if (mixed && raw.indexOf('`') >= 0)
        return segmented_candidates(current, raw, true);
      List<Composer.Candidate> original = PUNCTUATION.matcher(input).find()
          ? segmented_candidates(current, input, false) : current.candidates(input, _context);
      if (!mixed || (raw.equals(input) && current.has_shortcut(input)))
        return original;
      List<Composer.Candidate> choices = segmented_candidates(current, raw, true);
      // Retain the normal decoder path for ambiguous spellings and Caps Lock.
      if (choices.isEmpty()) return original;
      java.util.HashSet<String> seen = new java.util.HashSet<>();
      for (Composer.Candidate c : choices) seen.add(c.text);
      boolean first = true;
      for (Composer.Candidate c : original)
        if (seen.add(c.text))
        {
          if (first) choices.add(1, c);
          else choices.add(c);
          first = false;
        }
      return choices;
    }
    String sentence = sentence_context(_context);
    String context = word_context(sentence);
    if (context.isEmpty())
      return Collections.emptyList();
    List<Composer.Candidate> words = current == null ? Collections.emptyList()
      : current.predict_continuation(context);
    List<Composer.Candidate> sentences = current == null ? Collections.emptyList()
      : current.complete_sentence(sentence);
    if (sentences.isEmpty() && _prediction_comma == null)
      return words;
    List<Composer.Candidate> candidates = new ArrayList<>(sentences);
    for (Composer.Candidate word : words)
      if (!BundledPinyinLookup.contains(candidates, word.text))
        candidates.add(word);
    if (_prediction_comma != null)
      candidates.add(Math.min(Math.max(1, sentences.size()), candidates.size()),
          new Composer.Candidate(_prediction_comma));
    return candidates;
  }

  @Override public void set_context(String context)
  {
    invalidate_candidates();
    _context = context_tail(context);
    _prediction_comma = null;
  }

  /** Prepare a comma candidate from the paragraph surrounding the insertion point. */
  public void set_prediction_context(CharSequence text, int cursor, boolean complete)
  {
    int tail = Math.max(0, cursor - 64);
    if (tail > 0 && Character.isLowSurrogate(text.charAt(tail)))
      tail++;
    set_context(text.subSequence(tail, cursor).toString());
    int start = cursor;
    while (start > 0 && !paragraph_break(text.charAt(start - 1)))
      start--;
    int end = cursor;
    while (end < text.length() && !paragraph_break(text.charAt(end)))
      end++;

    int left = cursor;
    while (left > start && Character.isWhitespace(text.charAt(left - 1)))
      left--;
    int right = cursor;
    while (right < end && Character.isWhitespace(text.charAt(right)))
      right++;
    if (left == start || !clause_end(Character.codePointBefore(text, left))
        || (right < end && !clause_start(Character.codePointAt(text, right))))
      return;

    _prediction_comma = "，";
    if (!complete && (start == 0 || end == text.length()))
      return;
    boolean has_ascii_comma = false;
    for (int i = start; i < end; i++)
    {
      char c = text.charAt(i);
      if (c == '，')
        return;
      has_ascii_comma |= c == ',';
    }
    if (has_ascii_comma)
      _prediction_comma = ",";
  }

  private static boolean paragraph_break(char c)
  {
    return c == '\r' || c == '\n' || c == '\u2028' || c == '\u2029';
  }

  private static boolean clause_end(int c)
  {
    return Character.isLetterOrDigit(c) || "”’」』）】)]\"'".indexOf(c) >= 0;
  }

  private static boolean clause_start(int c)
  {
    return Character.isLetterOrDigit(c) || "“‘「『（【([\"'".indexOf(c) >= 0;
  }

  private static String context_tail(String text)
  {
    if (text == null) return "";
    int start = Math.max(0, text.length() - 64);
    if (start > 0 && Character.isLowSurrogate(text.charAt(start))) start++;
    return text.substring(start);
  }

  private static String sentence_context(String text)
  {
    String boundaries = "。！？．｡!?….\r\n\u2028\u2029";
    int start = text.length();
    while (start > 0 && boundaries.indexOf(text.charAt(start - 1)) < 0)
      start--;
    return text.substring(start);
  }

  /** Word association needs the last word, even after a comma or space. */
  private static String word_context(String sentence)
  {
    int end = sentence.length();
    while (end > 0)
    {
      char c = sentence.charAt(end - 1);
      if (!Character.isSpaceChar(c) && c != '\t' && "，,、：:；;」』”’）)]】".indexOf(c) < 0)
        break;
      end--;
    }
    return sentence.substring(0, end);
  }

  @Override public String accept(Composer.Candidate candidate)
  {
    int consumed = candidate.consumed <= 0 ? _keys.length()
        : Math.min(candidate.consumed, _keys.length());
    Engine current = engine;
    if (current != null && consumed > 0 && !is_special_mode()
        && !PUNCTUATION.matcher(_keys.subSequence(0, consumed)).find()
        && !MIXED.matcher(_keys.subSequence(0, consumed)).find())
      current.record_selection(normalized_text().substring(0, consumed), candidate.text, _context);
    invalidate_candidates();
    _predicting = false;
    _prediction_comma = null;
    _context = context_tail(_context + candidate.text);
    _keys.delete(0, consumed);
    _cursor = Math.max(0, _cursor - consumed);
    while (_keys.length() > 0 && _keys.charAt(0) == '\'')
    {
      _keys.deleteCharAt(0);
      _cursor = Math.max(0, _cursor - 1);
    }
    return text();
  }

  @Override public void reset()
  {
    invalidate_candidates();
    _keys.setLength(0);
    _cursor = 0;
    _context = "";
    _predicting = false;
    _prediction_comma = null;
  }
}
