package juloo.keyboard2;

/** Mix an opaque seed with neutral tones to keep key labels legible. */
final class MonetPalette
{
  final int surface, key, action, space, pressed, label, secondary, accent;

  MonetPalette(int seed, boolean light)
  {
    surface = mix(seed, light ? 244 : 18, light ? 17 : 12);
    key = mix(seed, light ? 255 : 42, light ? 6 : 16);
    action = mix(seed, light ? 255 : 22, light ? 36 : 32);
    space = mix(seed, light ? 255 : 18, light ? 44 : 38);
    pressed = mix(seed, light ? 238 : 38, 43);
    label = mix(seed, light ? 10 : 255, 6);
    secondary = mix(seed, light ? 45 : 234, 12);
    accent = mix(seed, light ? 0 : 255, 40);
  }

  private static int mix(int seed, int gray, int percent)
  {
    int result = 0xff000000;
    for (int shift = 0; shift <= 16; shift += 8)
    {
      int channel = (seed >>> shift) & 255;
      result |= ((channel * percent + gray * (100 - percent)) / 100) << shift;
    }
    return result;
  }
}
