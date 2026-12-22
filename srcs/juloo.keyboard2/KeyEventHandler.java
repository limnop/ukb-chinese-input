package juloo.keyboard2;

import android.annotation.SuppressLint;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import juloo.keyboard2.staged.Composer;
import juloo.keyboard2.staged.Pinyin;
import juloo.keyboard2.staged.Zhuyin;
import juloo.keyboard2.suggestions.Suggestions;

public final class KeyEventHandler
  implements Config.IKeyEventHandler,
             ClipboardHistoryService.ClipboardPasteCallback,
             CurrentlyTypedWord.Callback
{
  IReceiver _recv;
  Autocapitalisation _autocap;
  Suggestions _suggestions;
  CurrentlyTypedWord _typedword;
  /** State of the system modifiers. It is updated whether a modifier is down
      or up and a corresponding key event is sent. */
  Pointers.Modifiers _mods;
  /** Consistent with [_mods]. This is a mutable state rather than computed
      from [_mods] to ensure that the meta state is correct while up and down
      events are sent for the modifier keys. */
  int _meta_state = 0;
  /** Whether to force sending arrow keys to move the cursor when
      [setSelection] could be used instead. */
  boolean _move_cursor_force_fallback = false;
  /** Whether the space bar automatically enters the best suggestion. */
  boolean _space_bar_auto_complete = false;
  /** Remember the action that was handled. This is used by autocorrect. */
  LastAction _last_action = null;
  LastAction _next_last_action = null;
  /** The input method that composes the text of the scripts that need more
      than one key per character, such as Hangul, Kana and Chinese. It is
      selected by the `script` attribute of the current layout. */
  Composer _composer = Composer.NONE;
  /** Chinese composers keep their letters in the candidates row instead of
      writing them into the editor as composing text. */
  boolean _composing_on_keyboard = false;
  /** Physical keyboard candidates only come from a live composition. */
  boolean _physical_keyboard = false;
  /** Latin input commits characters directly, without dictionary suggestions. */
  private boolean _latin_input = true;
  /** Wait for new input after leaving a Chinese layout. */
  private boolean _waiting_for_layout_input;
  /** A gesture started on an arrow key while a Chinese composition is live.
      A long swipe can be reinterpreted by Pointers as a neighbouring key;
      that stray key must be swallowed rather than committing the pinyin. */
  boolean _nav_gesture = false;

  public KeyEventHandler(IReceiver recv, Suggestions sg)
  {
    _recv = recv;
    Handler handler = recv.getHandler();
    _autocap = new Autocapitalisation(handler,
        this.new Autocapitalisation_callback());
    _mods = Pointers.Modifiers.EMPTY;
    _suggestions = sg;
    _typedword = new CurrentlyTypedWord(handler, this);
  }

  /** Editing just started. */
  public void started(Config conf, boolean restarting)
  {
    _composer.reset();
    if (!restarting)
      _waiting_for_layout_input = false;
    InputConnection ic = _recv.getCurrentInputConnection();
    _autocap.started(conf, ic);
    _typedword.started(conf, ic);
    _suggestions.started();
    _move_cursor_force_fallback =
      conf.editor_config.should_move_cursor_force_fallback;
    _space_bar_auto_complete = conf.space_bar_auto_complete;
    _last_action = null;
  }

  /** Select the composer of the current layout. A composer that is already
      handling the same script is kept, so that the composition is not lost
      when the layout is refreshed. */
  public void set_layout_script(String script, boolean physical_keyboard)
  {
    _physical_keyboard = physical_keyboard;
    boolean chinese = KeyboardData.is_chinese_script(script);
    boolean latin = KeyboardData.is_latin_input(script);
    boolean leaving_chinese = _composing_on_keyboard && !chinese;
    if (leaving_chinese)
      _waiting_for_layout_input = true;
    Composer composer = composer_of(script);
    /* Finish with the previous composer's commit behavior. */
    if (composer.getClass() != _composer.getClass())
    {
      if (is_predicting())
        cancel_composition();
      else
        finish_composition(latin);
      _composer = composer;
    }
    _composing_on_keyboard = chinese;
    boolean entering_latin = !_latin_input && latin;
    _latin_input = latin;
    if (leaving_chinese || entering_latin)
      _suggestions.composition_candidates(Collections.emptyList());
  }

  /** Return the composer of the given layout script. Scripts that are typed
      one key at a time do not compose. */
  static Composer composer_of(String script)
  {
    if (script == null)
      return Composer.NONE;
    switch (script)
    {
      case "pinyin": return new Pinyin();
      case "zhuyin": return new Zhuyin();
      default: return Composer.NONE;
    }
  }

  /** Whether a composition is ongoing. */
  boolean has_composition()
  {
    return _composer.text().length() > 0;
  }

  boolean is_calculating()
  {
    return _composer instanceof Pinyin && ((Pinyin)_composer).is_v_mode();
  }

  private boolean is_predicting()
  {
    return _composer instanceof Pinyin && ((Pinyin)_composer).is_prediction_mode();
  }

  void cancel_composition()
  {
    if (!has_composition())
      return;
    _composer.reset();
    send_composition();
  }

  /** Remove the first tap of the physical emoji shortcut if it is still live. */
  boolean undo_physical_v(String composition, int cursor)
  {
    if (cursor != composing_cursor() || !composing_text().equals(composition)
        || !_composer.backspace())
      return false;
    send_composition();
    return true;
  }

  /** Handle keys owned by physical pinyin input. Unclaimed keys keep their
      original events, including the device's shortcuts and modifier state. */
  boolean physical_key_down(KeyEvent event)
  {
    boolean shifted = event.hasModifiers(KeyEvent.META_SHIFT_ON);
    if (!event.hasNoModifiers() && !shifted)
      return false;
    boolean composing = has_composition();
    boolean first_press = event.getRepeatCount() == 0;
    if (composing && event.hasNoModifiers())
    {
      switch (event.getKeyCode())
      {
        case KeyEvent.KEYCODE_SPACE:
          if (first_press && !accept_physical_candidate(0))
            finish_composition();
          return true;
        case KeyEvent.KEYCODE_ESCAPE:
          if (first_press)
            cancel_composition();
          return true;
        case KeyEvent.KEYCODE_DEL:
          handle_backspace();
          return true;
        case KeyEvent.KEYCODE_FORWARD_DEL:
          if (_composer.move_cursor(1))
            handle_backspace();
          return true;
        case KeyEvent.KEYCODE_DPAD_LEFT:
        case KeyEvent.KEYCODE_DPAD_RIGHT:
          if (_composer.move_cursor(event.getKeyCode() == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1))
            send_composition();
          return true;
        case KeyEvent.KEYCODE_DPAD_UP:
        case KeyEvent.KEYCODE_PAGE_UP:
          _recv.page_candidates(-1);
          return true;
        case KeyEvent.KEYCODE_DPAD_DOWN:
        case KeyEvent.KEYCODE_PAGE_DOWN:
          _recv.page_candidates(1);
          return true;
        case KeyEvent.KEYCODE_TAB:
        case KeyEvent.KEYCODE_MOVE_HOME:
        case KeyEvent.KEYCODE_MOVE_END:
          finish_composition();
          return false;
      }
    }
    int c = event.getUnicodeChar();
    if (is_calculating())
    {
      if (c == '=')
      {
        if (first_press)
          accept_physical_candidate(0);
        return true;
      }
      if (c > 0 && "0123456789+-*/%^.()×÷".indexOf(c) >= 0)
      {
        send_text(String.valueOf((char)c));
        return true;
      }
    }
    if (composing && c >= '0' && c <= '9')
    {
      if (first_press)
        accept_physical_candidate(candidate_index_of_digit((char)c));
      return true;
    }
    if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
        || (composing && c == '\''))
    {
      send_text(String.valueOf((char)c));
      return true;
    }
    String punctuation = physical_chinese_punctuation(c);
    if (composing && _composer instanceof Pinyin && c > 0 && c <= Character.MAX_VALUE)
    {
      String mark = punctuation != null ? punctuation : String.valueOf((char)c);
      if (((Pinyin)_composer).can_buffer_punctuation(mark))
      {
        send_text(mark);
        return true;
      }
    }
    if (punctuation != null)
    {
      if (composing && !is_predicting())
        accept_physical_candidate(0);
      send_text(punctuation);
      return true;
    }
    if (composing && event.isPrintingKey())
      finish_composition();
    return false;
  }

  boolean physical_enter_down(KeyEvent event)
  {
    if (!has_composition() || !is_enter_keycode(event.getKeyCode())
        || !(event.hasNoModifiers() || event.hasModifiers(KeyEvent.META_SHIFT_ON)))
      return false;
    if (event.getRepeatCount() == 0)
      finish_composition(true);
    return true;
  }

  private static boolean is_enter_keycode(int keycode)
  {
    return keycode == KeyEvent.KEYCODE_ENTER || keycode == KeyEvent.KEYCODE_NUMPAD_ENTER;
  }

  private boolean accept_physical_candidate(int digit)
  {
    Composer.Candidate candidate = _recv.candidate_at_digit(digit);
    if (candidate == null)
      return false;
    suggestion_entered(candidate);
    return true;
  }

  static String physical_chinese_punctuation(int c)
  {
    switch (c)
    {
      case ',': return "，";
      case '.': return "。";
      case '?': return "？";
      case '!': return "！";
      case ';': return "；";
      case ':': return "：";
      case '(': return "（";
      case ')': return "）";
      case '<': return "《";
      case '>': return "》";
      case '{': return "「";
      case '}': return "」";
      default: return null;
    }
  }

  /** The letters of the live composition, shown above the candidates row on
      Chinese layouts. Reading it from the composer keeps it correct even
      after the word has been committed or the composition was abandoned. */
  public String composing_text()
  {
    return _composer.text();
  }

  /** Caret inside the pinyin, drawn by the composing line of the candidates
      view. */
  public int composing_cursor()
  {
    return _composer.cursor();
  }

  /** Left/right arrow keys belong to the pinyin caret while a Chinese
      composition is live; up/down page through the candidates. Selection
      sliders keep their normal meaning. */
  boolean composition_cursor_slider(KeyValue.Slider s)
  {
    return _composing_on_keyboard && has_composition()
        && _composer instanceof Pinyin
        && (s == KeyValue.Slider.Cursor_left
            || s == KeyValue.Slider.Cursor_right);
  }

  /** Any key whose only job is moving a caret. A layout may express the left
      and right arrows as a slider or as a DPAD key event; either way they
      must never end a Chinese composition. */
  static boolean is_caret_key(KeyValue key)
  {
    switch (key.getKind())
    {
      case Slider:
        KeyValue.Slider s = key.getSlider();
        return s == KeyValue.Slider.Cursor_left
            || s == KeyValue.Slider.Cursor_right;
      case Keyevent:
        int code = key.getKeyevent();
        return code == KeyEvent.KEYCODE_DPAD_LEFT
            || code == KeyEvent.KEYCODE_DPAD_RIGHT;
      default:
        return false;
    }
  }

  /** The two shapes the return key takes on the keyboard: a raw ENTER key
      event, or the editor's action key (Done / Go / Search) that replaces it
      in most text fields. Both commit a Chinese composition and neither may
      also be sent to the editor while the composition is live. */
  static boolean is_enter_key(KeyValue key)
  {
    switch (key.getKind())
    {
      case Keyevent:
        return is_enter_keycode(key.getKeyevent());
      case Event:
        return key.getEvent() == KeyValue.Event.ACTION;
      default:
        return false;
    }
  }

  /** Up/down arrows page through the candidate row while a Chinese
      composition is live. */
  boolean composition_page_slider(KeyValue.Slider s)
  {
    return _composing_on_keyboard && has_composition()
        && (s == KeyValue.Slider.Cursor_up
            || s == KeyValue.Slider.Cursor_down);
  }

  /** Up/down arrows, expressed either as sliders or as DPAD key events.
      These page through the candidate row. */
  static boolean is_paging_key(KeyValue key)
  {
    switch (key.getKind())
    {
      case Slider:
        return key.getSlider() == KeyValue.Slider.Cursor_up
            || key.getSlider() == KeyValue.Slider.Cursor_down;
      case Keyevent:
        int code = key.getKeyevent();
        return code == KeyEvent.KEYCODE_DPAD_UP
            || code == KeyEvent.KEYCODE_DPAD_DOWN;
      default:
        return false;
    }
  }

  /** The four arrows belong to the keyboard during a Chinese composition:
      left/right move the pinyin caret, up/down page the candidates, and
      none of them may end the composition. */
  static boolean is_navigation_key(KeyValue key)
  {
    return is_caret_key(key) || is_paging_key(key);
  }

  /** Position of the candidate selected by a digit, or -1. '0' selects the
      tenth candidate, the same way '1' selects the first. */
  static int candidate_index_of_digit(char c)
  {
    if (c >= '1' && c <= '9')
      return c - '1';
    if (c == '0')
      return 9;
    return -1;
  }

  /** Write the composition to the editor as composing text, so that it can be
      replaced by the next key. Chinese compositions are the exception: their
      letters live in the candidates row, so the editor is left untouched and
      only the word the user picks is ever committed. */
  void send_composition()
  {
    String text = _composer.text();
    if (!_composing_on_keyboard)
    {
      InputConnection conn = _recv.getCurrentInputConnection();
      if (conn != null)
      {
        if (text.length() == 0)
          conn.commitText("", 1);
        else
          conn.setComposingText(text, 1);
      }
    }
    currently_typed_word(text);
  }

  /** Commit the composition and forget it, leaving the editor with the
      dictionary suggestions. */
  void finish_composition()
  {
    finish_composition(false);
  }

  private void finish_composition(boolean preserve_pinyin_case)
  {
    if (!preserve_pinyin_case && is_predicting())
    {
      cancel_composition();
      return;
    }
    String text = !preserve_pinyin_case && _composer instanceof Pinyin
      ? ((Pinyin)_composer).normalized_text() : _composer.text();
    if (text.length() == 0)
      return;
    boolean had_candidates = !_composing_on_keyboard && !_composer.candidates().isEmpty();
    _composer.reset();
    if (_composing_on_keyboard)
    {
      /* Ending a pinyin composition puts the raw letters into the editor:
         pressing Enter writes "nihao" as plain text. Silently dropping the
         composition lost whatever the user had typed. */
      _suggestions.composition_candidates(
          Collections.<Composer.Candidate>emptyList());
      InputConnection conn = _recv.getCurrentInputConnection();
      if (conn != null)
      {
        _autocap.typed(text);
        conn.commitText(text, 1);
        _typedword.track_commit(text);
      }
      return;
    }
    /* Only give the row back when the composer had taken it: for Hangul it
       belongs to the dictionary between compositions as well. */
    if (had_candidates)
      _suggestions.composition_candidates(
          Collections.<Composer.Candidate>emptyList());
    InputConnection conn = _recv.getCurrentInputConnection();
    if (conn == null)
      return;
    // Committing text replaces the composing text, the text of the editor does
    // not change. [CurrentlyTypedWord] reads it back from the editor.
    _autocap.typed(text);
    conn.commitText(text, 1);
    /* The composition is the word in the editor now. Read it back and query
       the dictionary: without this no query is issued and the row stays empty
       until the next keystroke. */
    _typedword.refresh_current_word();
  }

  /** Selection has been updated. */
  public void selection_updated(int oldSelStart, int newSelStart, int newSelEnd)
  {
    if (is_predicting() && (oldSelStart != newSelStart || newSelStart != newSelEnd))
      cancel_composition();
    _autocap.selection_updated(oldSelStart, newSelStart);
    _typedword.selection_updated(oldSelStart, newSelStart, newSelEnd);
  }

  /** A key is being pressed. There will not necessarily be a corresponding
      [key_up] event. */
  @Override
  public void key_down(KeyValue key, boolean isSwipe)
  {
    if (key == null)
      return;
    /* Only the genuine start of a gesture ([isSwipe] false) resets the flag.
       Pointers calls onPointerDown(k, true) again when a long swipe is
       reinterpreted as a neighbouring key; that must not drop the
       protection, otherwise the stray key ends the composition. */
    if (!isSwipe)
      _nav_gesture = _composing_on_keyboard && has_composition()
          && is_navigation_key(key);
    // Stop auto capitalisation when pressing some keys
    switch (key.getKind())
    {
      case Modifier:
        switch (key.getModifier())
        {
          case CTRL:
          case ALT:
          case META:
            _autocap.stop();
            break;
        }
        break;
      case Compose_pending:
        _autocap.stop();
        break;
      case Slider:
        // Don't wait for the next key_up and move the cursor right away. This
        // is called after the trigger distance have been travelled.
        handle_slider(key.getSlider(), key.getSliderRepeat(), true);
        break;
      default: break;
    }
  }

  /** A key has been released. */
  @Override
  public void key_up(KeyValue key, Pointers.Modifiers mods)
  {
    if (key == null)
      return;
    _next_last_action = LastAction.OTHER;
    Pointers.Modifiers old_mods = _mods;
    update_meta_state(mods);
    /* Keys that are not part of a composition commit it. The keys that type
       text or that are consumed by the composer are handled below. Cursor
       keys are the exception: they only move the caret inside the pinyin, so
       letting them end the composition would throw the typed letters away. */
    boolean keep_for_nav = _composing_on_keyboard
        && has_composition() && is_navigation_key(key);
    /* The return key commits the raw letters (see finish_composition below)
       and is then swallowed. Sending it as well would insert a newline or run
       a command in the editor in the middle of typing Chinese. This is
       computed before the composition is finished, which empties the
       composer. */
    if (_composer instanceof Pinyin && ((Pinyin)_composer).is_special_mode()
        && key.getKind() == KeyValue.Kind.Keyevent && key.getKeyevent() == KeyEvent.KEYCODE_ESCAPE)
    {
      _composer.reset();
      send_composition();
      update_meta_state(old_mods);
      _last_action = _next_last_action;
      return;
    }
    boolean swallow_enter = _composing_on_keyboard
        && has_composition() && is_enter_key(key);
    boolean keep_for_caps_lock = _composer instanceof Pinyin
        && key.getKind() == KeyValue.Kind.Event && key.getEvent() == KeyValue.Event.CAPS_LOCK;
    /* Let set_layout_script finish pinyin once the destination script is known. */
    boolean keep_for_layout_switch = _composer instanceof Pinyin
        && key.getKind() == KeyValue.Kind.Event
        && (key.getEvent() == KeyValue.Event.SWITCH_FORWARD
            || key.getEvent() == KeyValue.Event.SWITCH_BACKWARD
            || key.getEvent() == KeyValue.Event.SWITCH_TEXT);
    /* A long swipe on an arrow key can be reinterpreted by Pointers as a
       neighbouring key (a letter, a digit, a layout switch). Swallow that
       stray key: the caret has reached the edge of the pinyin and waits
       there, it must not commit the letters. */
    boolean nav_gesture = _nav_gesture && _composing_on_keyboard
        && has_composition();
    if (nav_gesture && !is_navigation_key(key))
    {
      update_meta_state(old_mods);
      _last_action = _next_last_action;
      return;
    }
    switch (key.getKind())
    {
      case Char:
      case String:
      case Modifier:
        break;
      case Editing:
        switch (key.getEditing())
        {
          case SPACE_BAR:
          case BACKSPACE:
            break;
          default:
            if (!keep_for_nav)
              finish_composition();
            break;
        }
        break;
      case Slider:
        if (!keep_for_nav)
          finish_composition();
        break;
      default:
        if (!keep_for_nav && !keep_for_caps_lock && !keep_for_layout_switch)
          finish_composition(swallow_enter);
        break;
    }
    switch (key.getKind())
    {
      case Char:
        if (_composer instanceof Pinyin && ((Pinyin)_composer).is_v_mode()
            && key.getChar() == '=')
        {
          List<Composer.Candidate> results = _composer.candidates();
          if (!results.isEmpty()) suggestion_entered(results.get(0));
          break;
        }
        int digit = candidate_index_of_digit(key.getChar());
        if (_composing_on_keyboard && has_composition() && digit >= 0
            && !(_composer instanceof Pinyin && ((Pinyin)_composer).is_v_mode()))
        {
          /* Digits pick a candidate by its position on the page currently
             shown. Ask the row itself so the index can never drift from what
             the user sees after paging. Past the end of the page the key is
             swallowed: a digit in pinyin is meaningless and would otherwise
             end the composition. */
          Composer.Candidate word = _recv.candidate_at_digit(digit);
          if (word != null)
            suggestion_entered(word);        }
        else
          send_text(String.valueOf(key.getChar()));
        break;
      case String: send_text(key.getString()); break;
      case Event:
        if (!swallow_enter)
        {
          _recv.handle_event_key(key.getEvent());
          // Switching between layouts of the same script keeps the composer.
          if (keep_for_layout_switch)
            finish_composition();
        }
        break;
      case Keyevent:
        /* The letters are already on screen: don't also send the return key. */
        if (swallow_enter)
          break;
        /* A layout that uses DPAD key events for its arrows either moves the
           pinyin caret or pages the candidates, never the editor. */
        if (keep_for_nav)
        {
          if (is_paging_key(key))
            _recv.page_candidates(
                key.getKeyevent() == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1);
          else
          {
            int d = (key.getKeyevent() == KeyEvent.KEYCODE_DPAD_LEFT) ? -1 : 1;
            if (_composer.move_cursor(d))
              send_composition();
          }
        }
        else
          send_key_down_up(key.getKeyevent());
        break;
      case Modifier: break;
      case Editing: handle_editing_key(key.getEditing()); break;
      case Compose_pending: _recv.set_compose_pending(true); break;
      case Slider: handle_slider(key.getSlider(), key.getSliderRepeat(), false); break;
      case Macro: evaluate_macro(key.getMacro()); break;
      case Stateful: handle_stateful(key.getStateful()); break;
    }
    update_meta_state(old_mods);
    _last_action = _next_last_action;
  }

  @Override
  public void mods_changed(Pointers.Modifiers mods)
  {
    update_meta_state(mods);
  }

  @Override
  public void suggestion_entered(String text)
  {
    suggestion_entered(new Composer.Candidate(text));
  }

  /** Enter a candidate of the composition. A candidate that answers only the
      beginning of the pinyin ("你" for "nihao") leaves the rest of the letters
      composed, so a long word is typed part by part; the row then shows the
      candidates of what is left. */
  public void suggestion_entered(Composer.Candidate candidate)
  {
    /* A candidate of the composition replaces it in place. */
    if (has_composition())
    {
      InputConnection conn = _recv.getCurrentInputConnection();
      String rest = _composer.accept(candidate);
      last_replaced_word = null;
      last_replacement_word_len = 0;
      if (conn != null)
      {
        conn.commitText(candidate.text, 1);
        if (_composing_on_keyboard)
          _typedword.track_commit(candidate.text);
      }
      if (rest.length() > 0)
      {
        /* Letters are left: keep them on the keyboard with their candidates
           instead of ending the composition. */
        send_composition();
        return;
      }
      _suggestions.composition_candidates(
          Collections.<Composer.Candidate>emptyList());
      if (conn != null && !_composing_on_keyboard)
      {
        /* The candidate is the word in the editor now: read it back and query
           the dictionary, so that the row shows its suggestions right away. */
        _typedword.refresh_current_word();
      }
      return;
    }
    if (_physical_keyboard || _composing_on_keyboard || _latin_input || _waiting_for_layout_input)
      return;
    String old = _typedword.get();
    int cur_rel = _typedword.cursor_relative();
    replace_surrounding_text(old.length() + cur_rel, -cur_rel, candidate.text);
    last_replaced_word = old;
    last_replacement_word_len = candidate.text.length();
    _next_last_action = LastAction.SUGGESTION_ENTERED;
  }

  @Override
  public void paste_from_clipboard_pane(String content)
  {
    send_text(content);
  }

  @Override
  public void currently_typed_word(String word)
  {
    /* A composer that offers no candidate, Hangul for instance, leaves the row
       to the dictionary, so that words are still suggested while the
       composition is live. */
    List<Composer.Candidate> candidates = _composer.candidates();
    if (_physical_keyboard || _composing_on_keyboard || _latin_input || _waiting_for_layout_input
        || !candidates.isEmpty())
    {
      _suggestions.composition_candidates(candidates);
      return;
    }
    _suggestions.currently_typed_word(word);
  }

  public void dictionary_changed()
  {
    if (_composer instanceof Pinyin)
      ((Pinyin)_composer).invalidate_candidates();
    // Refresh the suggestions immediately after dictionary changed.
    currently_typed_word(_typedword.get());
  }

  /** Update [_mods] to be consistent with the [mods], sending key events if
      needed. */
  void update_meta_state(Pointers.Modifiers mods)
  {
    // Released modifiers
    Iterator<KeyValue> it = _mods.diff(mods);
    while (it.hasNext())
      sendMetaKeyForModifier(it.next(), false);
    // Activated modifiers
    it = mods.diff(_mods);
    while (it.hasNext())
      sendMetaKeyForModifier(it.next(), true);
    _mods = mods;
  }

  // private void handleDelKey(int before, int after)
  // {
  //  CharSequence selection = getCurrentInputConnection().getSelectedText(0);

  //  if (selection != null && selection.length() > 0)
  //  getCurrentInputConnection().commitText("", 1);
  //  else
  //  getCurrentInputConnection().deleteSurroundingText(before, after);
  // }

  void sendMetaKey(int eventCode, int meta_flags, boolean down)
  {
    if (down)
    {
      _meta_state = _meta_state | meta_flags;
      send_keyevent(KeyEvent.ACTION_DOWN, eventCode, _meta_state);
    }
    else
    {
      send_keyevent(KeyEvent.ACTION_UP, eventCode, _meta_state);
      _meta_state = _meta_state & ~meta_flags;
    }
  }

  void sendMetaKeyForModifier(KeyValue kv, boolean down)
  {
    switch (kv.getKind())
    {
      case Modifier:
        switch (kv.getModifier())
        {
          case CTRL:
            sendMetaKey(KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.META_CTRL_LEFT_ON | KeyEvent.META_CTRL_ON, down);
            break;
          case ALT:
            sendMetaKey(KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.META_ALT_LEFT_ON | KeyEvent.META_ALT_ON, down);
            break;
          case SHIFT:
            sendMetaKey(KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.META_SHIFT_LEFT_ON | KeyEvent.META_SHIFT_ON, down);
            break;
          case META:
            sendMetaKey(KeyEvent.KEYCODE_META_LEFT, KeyEvent.META_META_LEFT_ON | KeyEvent.META_META_ON, down);
            break;
          default:
            break;
        }
        break;
    }
  }

  void send_key_down_up(int keyCode)
  {
    send_key_down_up(keyCode, _meta_state);
  }

  /** Ignores currently pressed system modifiers. */
  void send_key_down_up(int keyCode, int metaState)
  {
    send_keyevent(KeyEvent.ACTION_DOWN, keyCode, metaState);
    send_keyevent(KeyEvent.ACTION_UP, keyCode, metaState);
  }

  void send_keyevent(int eventAction, int eventCode, int metaState)
  {
    InputConnection conn = _recv.getCurrentInputConnection();
    if (conn == null)
      return;
    conn.sendKeyEvent(new KeyEvent(1, 1, eventAction, eventCode, 0,
          metaState, KeyCharacterMap.VIRTUAL_KEYBOARD, 0,
          KeyEvent.FLAG_SOFT_KEYBOARD | KeyEvent.FLAG_KEEP_TOUCH_MODE));
    if (eventAction == KeyEvent.ACTION_UP)
    {
      _autocap.event_sent(eventCode, metaState);
      _typedword.event_sent(eventCode, metaState);
    }
  }

  void send_text(String text)
  {
    InputConnection conn = _recv.getCurrentInputConnection();
    if (conn == null)
      return;
    if (_composer instanceof Pinyin && !has_composition())
    {
      _composer.set_context("");
      if (!_recv.is_password_editor())
      {
        if (text.equals("i"))
        {
          if (!_typedword.is_selection_not_empty())
            set_prediction_context((Pinyin)_composer, conn);
        }
        else
        {
          try
          {
            CharSequence before = conn.getTextBeforeCursor(64, 0);
            if (before != null)
              _composer.set_context(before.toString());
          }
          catch (RuntimeException e) { /* Some editors reject surrounding-text queries. */ }
        }
      }
    }
    if (_composer.type(text))
    {
      send_composition();
      return;
    }
    finish_composition();
    commit_text(conn, text);
  }

  private void set_prediction_context(Pinyin pinyin, InputConnection conn)
  {
    try
    {
      ExtractedText extracted = get_cursor_pos(conn);
      if (extracted != null && extracted.selectionStart != extracted.selectionEnd)
        return;
      if (extracted != null && extracted.text != null && extracted.startOffset == 0
          && extracted.partialStartOffset < 0 && extracted.selectionStart >= 0
          && extracted.selectionStart <= extracted.text.length())
      {
        pinyin.set_prediction_context(extracted.text, extracted.selectionStart, true);
        return;
      }
    }
    catch (RuntimeException e) { /* The editor may not support extracted text. */ }
    try
    {
      CharSequence before = conn.getTextBeforeCursor(4096, 0);
      if (before == null)
        return;
      pinyin.set_context(before.toString());
      CharSequence after = conn.getTextAfterCursor(4096, 0);
      if (after != null)
        pinyin.set_prediction_context(before.toString() + after, before.length(), false);
    }
    catch (RuntimeException e) { /* Keep any usable text already read before the cursor. */ }
  }

  void commit_text(InputConnection conn, String text)
  {
    if (_waiting_for_layout_input && !_composing_on_keyboard && !_physical_keyboard)
    {
      _typedword.start_new_word();
      _waiting_for_layout_input = false;
    }
    _autocap.typed(text);
    _typedword.typed(text);
    conn.commitText(text, 1);
  }

  void replace_surrounding_text(int remove_before, int remove_after,
      String new_text)
  {
    InputConnection conn = _recv.getCurrentInputConnection();
    if (conn == null)
      return;
    conn.beginBatchEdit();
    conn.deleteSurroundingText(remove_before, remove_after);
    conn.commitText(new_text, 1);
    _typedword.remove_surrounding_text(remove_before, remove_after);
    _typedword.typed(new_text);
    conn.endBatchEdit();
  }

  /** See {!InputConnection.performContextMenuAction}. */
  void send_context_menu_action(int id)
  {
    InputConnection conn = _recv.getCurrentInputConnection();
    if (conn == null)
      return;
    conn.performContextMenuAction(id);
  }

  @SuppressLint("InlinedApi")
  void handle_editing_key(KeyValue.Editing ev)
  {
    switch (ev)
    {
      case COPY: if(_typedword.is_selection_not_empty()) send_context_menu_action(android.R.id.copy); break;
      case PASTE: send_context_menu_action(android.R.id.paste); break;
      case CUT: if(_typedword.is_selection_not_empty()) send_context_menu_action(android.R.id.cut); break;
      case SELECT_ALL: send_context_menu_action(android.R.id.selectAll); break;
      case SHARE: send_context_menu_action(android.R.id.shareText); break;
      case PASTE_PLAIN: send_context_menu_action(android.R.id.pasteAsPlainText); break;
      case UNDO: send_context_menu_action(android.R.id.undo); break;
      case REDO: send_context_menu_action(android.R.id.redo); break;
      case REPLACE: send_context_menu_action(android.R.id.replaceText); break;
      case ASSIST: send_context_menu_action(android.R.id.textAssist); break;
      case AUTOFILL: send_context_menu_action(android.R.id.autofill); break;
      case DELETE_WORD: send_key_down_up(KeyEvent.KEYCODE_DEL, KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON); break;
      case FORWARD_DELETE_WORD: send_key_down_up(KeyEvent.KEYCODE_FORWARD_DEL, KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON); break;
      case SELECTION_CANCEL: cancel_selection(); break;
      case SPACE_BAR: handle_space_bar(); break;
      case BACKSPACE: handle_backspace(); break;
    }
  }

  static ExtractedTextRequest _move_cursor_req = null;

  /** Query the cursor position and any text the editor supplies. */
  ExtractedText get_cursor_pos(InputConnection conn)
  {
    if (_move_cursor_req == null)
    {
      _move_cursor_req = new ExtractedTextRequest();
      _move_cursor_req.hintMaxChars = 0;
    }
    return conn.getExtractedText(_move_cursor_req, 0);
  }

  /** [r] might be negative, in which case the direction is reversed. */
  void handle_slider(KeyValue.Slider s, int r, boolean key_down)
  {
    if (composition_cursor_slider(s))
    {
      /* A tap sends one key_down and one key_up, while a continuous slide
         sends its repeats through key_up (onPointerHold) and no final key_up
         at all. Moving only on key_up therefore gives one step per tap and
         one step per slide increment without ever doubling. */
      if (!key_down)
      {
        int step = (r == 0) ? 1 : r;
        int d = (s == KeyValue.Slider.Cursor_left) ? -step : step;
        if (_composer.move_cursor(d))
          send_composition();
      }
      return;
    }
    if (composition_page_slider(s))
    {
      /* Same one-event-per-step rule as the caret: key_down is the start of
         the slide, only key_up (and the repeats) actually page. [r] carries
         the direction of a slide and is positive for a tap, exactly as in
         the caret case above, so combine it with the slider itself. */
      if (!key_down)
      {
        int step = (r == 0) ? 1 : r;
        int d = (s == KeyValue.Slider.Cursor_up) ? -step : step;
        _recv.page_candidates(d < 0 ? -1 : 1);
      }
      return;
    }
    switch (s)
    {
      case Cursor_left: move_cursor(-r); break;
      case Cursor_right: move_cursor(r); break;
      case Cursor_up: move_cursor_vertical(-r); break;
      case Cursor_down: move_cursor_vertical(r); break;
      case Selection_cursor_left: move_cursor_sel(r, true, key_down); break;
      case Selection_cursor_right: move_cursor_sel(r, false, key_down); break;
    }
  }

  void handle_stateful(KeyValue.Stateful st)
  {
    switch (st)
    {
      case Complete_first:
      case Complete_second:
      case Complete_third:
      case Complete_emoji:
        suggestion_entered(st.toString());
        break;
    }
  }

  /** Move the cursor right or left, if possible without sending key events.
      Unlike arrow keys, the selection is not removed even if shift is not on.
      Falls back to sending arrow keys events if the editor do not support
      moving the cursor or a modifier other than shift is pressed. */
  void move_cursor(int d)
  {
    InputConnection conn = _recv.getCurrentInputConnection();
    if (conn == null)
      return;
    ExtractedText et = get_cursor_pos(conn);
    if (et != null && can_set_selection(conn))
    {
      int sel_start = et.selectionStart;
      int sel_end = et.selectionEnd;
      // Continue expanding the selection even if shift is not pressed
      if (sel_end != sel_start)
      {
        sel_end += d;
        if (sel_end == sel_start) // Avoid making the selection empty
          sel_end += d;
      }
      else
      {
        sel_end += d;
        // Leave 'sel_start' where it is if shift is pressed
        if ((_meta_state & KeyEvent.META_SHIFT_ON) == 0)
          sel_start = sel_end;
      }
      if (conn.setSelection(sel_start, sel_end))
        return; // Fallback to sending key events if [setSelection] failed
    }
    move_cursor_fallback(d);
  }

  /** Move one of the two side of a selection. If [sel_left] is true, the left
      position is moved, otherwise the right position is moved. */
  void move_cursor_sel(int d, boolean sel_left, boolean key_down)
  {
    InputConnection conn = _recv.getCurrentInputConnection();
    if (conn == null)
      return;
    ExtractedText et = get_cursor_pos(conn);
    if (et != null && can_set_selection(conn))
    {
      int sel_start = et.selectionStart;
      int sel_end = et.selectionEnd;
      // Reorder the selection when the slider has just been pressed. The
      // selection might have been reversed if one end crossed the other end
      // with a previous slider.
      if (key_down && sel_start > sel_end)
      {
        sel_start = et.selectionEnd;
        sel_end = et.selectionStart;
      }
      do
      {
        if (sel_left)
          sel_start += d;
        else
          sel_end += d;
        // Move the cursor twice if moving it once would make the selection
        // empty and stop selection mode.
      } while (sel_start == sel_end);
      if (conn.setSelection(sel_start, sel_end))
        return; // Fallback to sending key events if [setSelection] failed
    }
    move_cursor_fallback(d);
  }

  /** Returns whether the selection can be set using [conn.setSelection()].
      This can happen on Termux or when system modifiers are activated for
      example. */
  boolean can_set_selection(InputConnection conn)
  {
    final int system_mods =
      KeyEvent.META_CTRL_ON | KeyEvent.META_ALT_ON | KeyEvent.META_META_ON;
    return !_move_cursor_force_fallback && (_meta_state & system_mods) == 0;
  }

  void move_cursor_fallback(int d)
  {
    if (d < 0)
      send_key_down_up_repeat(KeyEvent.KEYCODE_DPAD_LEFT, -d);
    else
      send_key_down_up_repeat(KeyEvent.KEYCODE_DPAD_RIGHT, d);
  }

  /** Move the cursor up and down. This sends UP and DOWN key events that might
      make the focus exit the text box. */
  void move_cursor_vertical(int d)
  {
    if (d < 0)
      send_key_down_up_repeat(KeyEvent.KEYCODE_DPAD_UP, -d);
    else
      send_key_down_up_repeat(KeyEvent.KEYCODE_DPAD_DOWN, d);
  }

  void evaluate_macro(KeyValue[] keys)
  {
    if (keys.length == 0)
      return;
    // Ignore modifiers that are activated at the time the macro is evaluated
    mods_changed(Pointers.Modifiers.EMPTY);
    evaluate_macro_loop(keys, 0, Pointers.Modifiers.EMPTY, _autocap.pause());
  }

  /** Evaluate the macro asynchronously to make sure event are processed in the
      right order. */
  void evaluate_macro_loop(final KeyValue[] keys, int i, Pointers.Modifiers mods, final boolean autocap_paused)
  {
    boolean should_delay = false;
    KeyValue kv = KeyModifier.modify_no_modmap(keys[i], mods);
    if (kv != null)
    {
      if (kv.hasFlagsAny(KeyValue.FLAG_LATCH))
      {
        // Non-special latchable keys clear latched modifiers
        if (!kv.hasFlagsAny(KeyValue.FLAG_SPECIAL))
          mods = Pointers.Modifiers.EMPTY;
        mods = mods.with_extra_mod(kv);
      }
      else
      {
        key_down(kv, false);
        key_up(kv, mods);
        mods = Pointers.Modifiers.EMPTY;
      }
      should_delay = wait_after_macro_key(kv);
    }
    i++;
    if (i >= keys.length) // Stop looping
    {
      _autocap.unpause(autocap_paused);
    }
    else if (should_delay)
    {
      // Add a delay before sending the next key to avoid race conditions
      // causing keys to be handled in the wrong order. Notably, KeyEvent keys
      // handling is scheduled differently than the other edit functions.
      final int i_ = i;
      final Pointers.Modifiers mods_ = mods;
      _recv.getHandler().postDelayed(new Runnable() {
        public void run()
        {
          evaluate_macro_loop(keys, i_, mods_, autocap_paused);
        }
      }, 1000/30);
    }
    else
      evaluate_macro_loop(keys, i, mods, autocap_paused);
  }

  boolean wait_after_macro_key(KeyValue kv)
  {
    switch (kv.getKind())
    {
      case Keyevent:
      case Editing:
      case Event:
        return true;
      case Slider:
        return _move_cursor_force_fallback;
      default:
        return false;
    }
  }

  /** Repeat calls to [send_key_down_up]. */
  void send_key_down_up_repeat(int event_code, int repeat)
  {
    while (repeat-- > 0)
      send_key_down_up(event_code);
  }

  void cancel_selection()
  {
    InputConnection conn = _recv.getCurrentInputConnection();
    if (conn == null)
      return;
    ExtractedText et = get_cursor_pos(conn);
    if (et == null) return;
    final int curs = et.selectionStart;
    // Notify the receiver as Android's [onUpdateSelection] is not triggered.
    if (conn.setSelection(curs, curs))
      _recv.selection_state_changed(false);
  }

  /** The word that was replaced by a suggestion when the last action was to
      enter a suggestion (with the space bar or the candidates view) or [null]
      otherwise. */
  String last_replaced_word = null;
  /** Length of the text before the cursor that should be replaced by
      backspace. */
  int last_replacement_word_len = 0;

  /** Implement autocorrect when enabled in the settings. */
  void handle_space_bar()
  {
    /* The space bar enters the best candidate of a composition. */
    if (has_composition())
    {
      List<Composer.Candidate> candidates = _composer.candidates();
      if (candidates.size() > 0)
      {
        suggestion_entered(candidates.get(0));
        return;
      }
      if (is_predicting())
      {
        cancel_composition();
        return;
      }
      finish_composition();
    }
    if (!_latin_input && _space_bar_auto_complete && _suggestions.candidates.size() > 0
        && !_typedword.is_selection_not_empty()
        && _typedword.cursor_relative() == 0)
      suggestion_entered(_suggestions.candidates.get(0).text + " ");
    else
      send_text(" ");
  }

  /** Undo the last autocorrect. */
  void handle_backspace()
  {
    if (_composer.backspace())
    {
      send_composition();
      return;
    }
    if (_composing_on_keyboard && has_composition())
      return;
    if (_last_action == LastAction.SUGGESTION_ENTERED
        && last_replaced_word != null)
    {
      replace_surrounding_text(last_replacement_word_len, 0, last_replaced_word);
      last_replaced_word = null;
    }
    else
    {
      send_key_down_up(KeyEvent.KEYCODE_DEL);
    }
  }

  public static interface IReceiver extends Suggestions.Callback
  {
    public void handle_event_key(KeyValue.Event ev);
    /** Page the candidate row: -1 toward the first candidates, +1 later. */
    public void page_candidates(int dir);
    /** Word at [digit] on the candidate page currently shown, or [null]. */
    public Composer.Candidate candidate_at_digit(int digit);
    public void set_shift_state(boolean state, boolean lock);
    public void set_compose_pending(boolean pending);
    public void selection_state_changed(boolean selection_is_ongoing);
    public InputConnection getCurrentInputConnection();
    public default boolean is_password_editor() { return false; }
    public Handler getHandler();
  }

  class Autocapitalisation_callback implements Autocapitalisation.Callback
  {
    @Override
    public void update_shift_state(boolean should_enable, boolean should_disable)
    {
      if (should_enable)
        _recv.set_shift_state(true, false);
      else if (should_disable)
        _recv.set_shift_state(false, false);
    }
  }

  public static enum LastAction
  {
    SUGGESTION_ENTERED,
    OTHER
  }
}
