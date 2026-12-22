package juloo.keyboard2.suggestions;

import java.util.Collections;
import java.util.List;
import juloo.keyboard2.staged.Composer;

/** Only the active composer supplies candidates. */
public final class Suggestions
{
  private final Callback callback;
  public List<Composer.Candidate> candidates = Collections.emptyList();
  public String composing = "";
  public int composing_cursor = 0;

  public Suggestions(Callback callback) { this.callback = callback; }

  public void started() { candidates = Collections.emptyList(); }

  public void composition_candidates(List<Composer.Candidate> candidates)
  {
    this.candidates = candidates;
    callback.set_suggestions(this);
  }

  public interface Callback
  {
    void set_suggestions(Suggestions suggestions);
  }
}
