package cn.kejian;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.Locale;
import java.util.function.IntConsumer;

final class RgbPicker {
 static void show(Activity activity, int initial, IntConsumer apply) {
  LinearLayout body = UiKit.col(activity);
  TextView sample = UiKit.label(activity, "", 18, UiKit.INK, 700);
  sample.setGravity(Gravity.CENTER);
  body.addView(sample, new LinearLayout.LayoutParams(-1, UiKit.dp(activity, 72)));

  View spectrum = new View(activity);
  spectrum.setContentDescription("色谱，滑动选取色相");
  GradientDrawable spectrumBg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
   new int[]{Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN, Color.BLUE, Color.MAGENTA, Color.RED});
  spectrumBg.setCornerRadius(UiKit.dp(activity, 14));
  spectrumBg.setStroke(UiKit.dp(activity, 1), UiKit.LINE);
  spectrum.setBackground(spectrumBg);
  LinearLayout.LayoutParams strip = new LinearLayout.LayoutParams(-1, UiKit.dp(activity, 38));
  strip.topMargin = UiKit.dp(activity, 12);
  strip.bottomMargin = UiKit.dp(activity, 6);
  body.addView(spectrum, strip);

  SeekBar[] sliders = new SeekBar[3];
  int[] rgb = {Color.red(initial), Color.green(initial), Color.blue(initial)};
  TextView[] values = new TextView[3];
  String[] names = {"红 (R)", "绿 (G)", "蓝 (B)"};
  int[] channelTones = {0xffe05252, 0xff27ae60, 0xff3368ea};

  Runnable update = () -> {
   int color = Color.rgb(rgb[0], rgb[1], rgb[2]);
   sample.setText(String.format(Locale.ROOT, "#%06X", color & 0xffffff));
   sample.setBackground(UiKit.outlined(activity, color, 20, UiKit.LINE));
   sample.setTextColor(Color.luminance(color) > .179f ? 0xff14181f : 0xffffffff);
   for (int i = 0; i < 3; i++) values[i].setText(String.valueOf(rgb[i]));
  };

  for (int i = 0; i < 3; i++) {
   int channel = i;
   LinearLayout header = UiKit.row(activity);
   header.setPadding(UiKit.dp(activity, 4), UiKit.dp(activity, 10), UiKit.dp(activity, 4), UiKit.dp(activity, 2));
   header.addView(UiKit.label(activity, names[i], 13.5f, UiKit.INK_2, 500),
    new LinearLayout.LayoutParams(0, -2, 1));
   values[i] = UiKit.label(activity, "", 13.5f, UiKit.INK, 700);
   header.addView(values[i]);
   body.addView(header);

   SeekBar slider = new SeekBar(activity);
   sliders[i] = slider;
   slider.setMax(255);
   slider.setProgress(rgb[i]);
   slider.setContentDescription(names[i]);
   ColorStateList tint = ColorStateList.valueOf(channelTones[i]);
   slider.setProgressTintList(tint);
   slider.setThumbTintList(tint);
   body.addView(slider);
   slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
    public void onProgressChanged(SeekBar bar, int value, boolean user) { rgb[channel] = value; update.run(); }
    public void onStartTrackingTouch(SeekBar bar) {}
    public void onStopTrackingTouch(SeekBar bar) {}
   });
  }

  spectrum.setOnTouchListener((view, event) -> {
   int action = event.getActionMasked();
   if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP) {
    view.getParent().requestDisallowInterceptTouchEvent(action != MotionEvent.ACTION_UP);
    float hue = 359.99f * Math.max(0, Math.min(1, event.getX() / Math.max(1, view.getWidth())));
    int color = Color.HSVToColor(new float[]{hue, 1, 1});
    sliders[0].setProgress(Color.red(color));
    sliders[1].setProgress(Color.green(color));
    sliders[2].setProgress(Color.blue(color));
   }
   return true;
  });
  update.run();
  UiKit.prompt(activity, "自定义颜色", body, "使用颜色",
   () -> apply.accept(Color.rgb(rgb[0], rgb[1], rgb[2])), null, null).show();
 }
}
