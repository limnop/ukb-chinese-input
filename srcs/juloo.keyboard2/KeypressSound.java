package juloo.keyboard2;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.util.SparseBooleanArray;
import android.view.KeyEvent;

/** Short virtual-key sounds decoded when the keyboard view is attached. */
final class KeypressSound
{
  private static final float VOLUME = 0.45f;
  private final SoundPool _pool;
  private final SparseBooleanArray _ready = new SparseBooleanArray();
  private final int _tap, _space, _delete, _enter;

  KeypressSound(Context context)
  {
    _pool = new SoundPool.Builder().setMaxStreams(4)
        .setAudioAttributes(new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build())
        .build();
    _pool.setOnLoadCompleteListener((pool, sample, status) -> {
      if (status == 0)
        _ready.put(sample, true);
    });
    _tap = _pool.load(context, R.raw.keypress_tap, 1);
    _space = _pool.load(context, R.raw.keypress_space, 1);
    _delete = _pool.load(context, R.raw.keypress_delete, 1);
    _enter = _pool.load(context, R.raw.keypress_enter, 1);
  }

  void play(KeyValue key)
  {
    int sample = _tap;
    switch (key.getKind())
    {
      case Editing:
        switch (key.getEditing())
        {
          case SPACE_BAR: sample = _space; break;
          case BACKSPACE:
          case DELETE_WORD:
          case FORWARD_DELETE_WORD: sample = _delete; break;
          default: break;
        }
        break;
      case Keyevent:
        switch (key.getKeyevent())
        {
          case KeyEvent.KEYCODE_DEL:
          case KeyEvent.KEYCODE_FORWARD_DEL: sample = _delete; break;
          case KeyEvent.KEYCODE_ENTER:
          case KeyEvent.KEYCODE_NUMPAD_ENTER: sample = _enter; break;
          case KeyEvent.KEYCODE_SPACE: sample = _space; break;
          default: break;
        }
        break;
      case Event:
        if (key.getEvent() == KeyValue.Event.ACTION)
          sample = _enter;
        break;
      case Char:
        if (key.getChar() == ' ')
          sample = _space;
        else if (key.getChar() == '\n')
          sample = _enter;
        break;
      default: break;
    }
    if (_ready.get(sample))
      _pool.play(sample, VOLUME, VOLUME, 1, 0, 1f);
  }

  void release()
  {
    _pool.release();
  }
}
