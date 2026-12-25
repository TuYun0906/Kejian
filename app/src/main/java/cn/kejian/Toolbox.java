package cn.kejian;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Locale;

final class Toolbox {
 private Toolbox() {}

 static void show(Activity activity) {
  LinearLayout panel = UiKit.card(activity);
  panel.setBackground(UiKit.outlined(activity, UiKit.SURFACE, 28, UiKit.LINE));
  panel.setPadding(UiKit.dp(activity, 20), UiKit.dp(activity, 18), UiKit.dp(activity, 20), UiKit.dp(activity, 24));

  Dialog dialog = UiKit.popup(activity, panel);

  LinearLayout header = UiKit.row(activity);
  header.addView(UiKit.label(activity, "百宝箱", 20, UiKit.INK, 700), new LinearLayout.LayoutParams(0, -2, 1));
  header.addView(UiKit.iconButton(activity, Glyph.Shape.CLOSE, "关闭百宝箱", dialog::dismiss),
   new LinearLayout.LayoutParams(UiKit.dp(activity, 40), UiKit.dp(activity, 40)));
  panel.addView(header);

  LinearLayout row = new LinearLayout(activity);
  LinearLayout.LayoutParams rowLayout = new LinearLayout.LayoutParams(-1, -2);
  rowLayout.topMargin = UiKit.dp(activity, 20);
  panel.addView(row, rowLayout);

  row.setWeightSum(4);
  addTile(activity, row, "倒计时", Glyph.Shape.HOURGLASS, UiKit.dark ? 0xffffc476 : 0xffa1510e, () -> {
   dialog.dismiss();
   showCountdown(activity);
  });
  addTile(activity, row, "秒表", Glyph.Shape.STOPWATCH, UiKit.dark ? 0xff78dcc9 : 0xff126f65, () -> {
   dialog.dismiss();
   showStopwatch(activity);
  });

  dialog.show();
  Window window = dialog.getWindow();
  if (window != null) {
   int available = Math.min(activity.getResources().getDisplayMetrics().widthPixels,
    activity.getResources().getDisplayMetrics().heightPixels);
   int side = Math.min(UiKit.dp(activity, 420), available - UiKit.dp(activity, 36));
   window.setLayout(side, -2);
  }
 }

 private static void addTile(Activity activity, LinearLayout row, String label, Glyph.Shape shape,
                             int color, Runnable action) {
  LinearLayout tile = UiKit.col(activity);
  tile.setGravity(Gravity.CENTER);
  tile.setPadding(UiKit.dp(activity, 4), UiKit.dp(activity, 8), UiKit.dp(activity, 4), UiKit.dp(activity, 8));
  tile.setBackground(UiKit.ripple(activity, android.graphics.Color.TRANSPARENT, 18));
  tile.setContentDescription(label);
  tile.setFocusable(true);
  tile.setOnClickListener(view -> action.run());
  UiKit.pressable(tile, .94f);
  row.addView(tile, new LinearLayout.LayoutParams(0, -2, 1));

  ImageView icon = UiKit.glyph(activity, shape, color, 26);
  icon.setScaleType(ImageView.ScaleType.CENTER);
  icon.setBackground(UiKit.shape(activity, UiKit.tint(color), 18));
  int size = UiKit.dp(activity, 56);
  tile.addView(icon, new LinearLayout.LayoutParams(size, size));

  TextView name = UiKit.label(activity, label, 13, UiKit.INK, 500);
  name.setGravity(Gravity.CENTER);
  name.setPadding(0, UiKit.dp(activity, 8), 0, 0);
  tile.addView(name);
 }

 private static void showCountdown(Activity activity) {
  LinearLayout body = UiKit.col(activity);

  LinearLayout wheelCard = UiKit.row(activity);
  wheelCard.setPadding(UiKit.dp(activity, 12), UiKit.dp(activity, 12), UiKit.dp(activity, 12), UiKit.dp(activity, 12));
  wheelCard.setBackground(UiKit.outlined(activity, UiKit.SURFACE_2, 20, UiKit.LINE));
  body.addView(wheelCard);

  NumberPicker hours = wheel(activity, wheelCard, "小时", 24);
  wheelCard.addView(colon(activity));
  NumberPicker minutes = wheel(activity, wheelCard, "分钟", 59);
  wheelCard.addView(colon(activity));
  NumberPicker seconds = wheel(activity, wheelCard, "秒", 59);

  int savedDuration = activity.getSharedPreferences(FloatingCountdown.PREFS, Activity.MODE_PRIVATE)
   .getInt(FloatingCountdown.DURATION, 0);
  if (savedDuration >= 1 && savedDuration <= Countdown.MAX_SECONDS) {
   hours.setValue(savedDuration / 3600);
   minutes.setValue(savedDuration / 60 % 60);
   seconds.setValue(savedDuration % 60);
  }

  LinearLayout presets = UiKit.row(activity);
  LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2);
  pp.topMargin = UiKit.dp(activity, 12);
  for (int preset : new int[]{5, 15, 25, 45}) {
   TextView chip = UiKit.chip(activity, preset + "分钟", false, () -> {
    hours.setValue(0);
    minutes.setValue(preset);
    seconds.setValue(0);
   });
   LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, -2, 1);
   cp.setMargins(UiKit.dp(activity, 3), 0, UiKit.dp(activity, 3), 0);
   presets.addView(chip, cp);
  }
  body.addView(presets, pp);

  TextView message = UiKit.label(activity, "可设置 1 秒至 24 小时", 13, UiKit.MUTED, 400);
  message.setGravity(Gravity.CENTER);
  message.setPadding(0, UiKit.dp(activity, 12), 0, UiKit.dp(activity, 12));
  body.addView(message);

  ScrollView scroll = new ScrollView(activity);
  scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
  scroll.addView(body);
  Dialog dialog = UiKit.sheet(activity, "倒计时", scroll);
  Button start = UiKit.primary(activity, "开始倒计时", () -> {
   int duration = hours.getValue() * 3600 + minutes.getValue() * 60 + seconds.getValue();
   if (duration < 1 || duration > Countdown.MAX_SECONDS) {
    message.setText("请选择 1 秒至 24 小时");
    return;
   }
   if (!Settings.canDrawOverlays(activity)) {
    showOverlayPermission(activity, "开始倒计时");
    return;
   }
   try {
    activity.startForegroundService(new Intent(activity, FloatingCountdown.class)
     .putExtra(FloatingCountdown.DURATION, duration));
    dialog.dismiss();
   } catch (IllegalStateException | SecurityException unavailable) {
    message.setText("暂时无法启动悬浮窗，请重试。");
   }
  });
  body.addView(start, new LinearLayout.LayoutParams(-1, UiKit.dp(activity, 48)));
  dialog.show();
 }

 private static TextView colon(Activity activity) {
  TextView sep = UiKit.label(activity, ":", 22, UiKit.MUTED, 700);
  sep.setPadding(UiKit.dp(activity, 4), 0, UiKit.dp(activity, 4), UiKit.dp(activity, 20));
  return sep;
 }

 private static void showStopwatch(Activity activity) {
  if (!Settings.canDrawOverlays(activity)) {
   showOverlayPermission(activity, "秒表");
   return;
  }
  try {
   activity.startForegroundService(new Intent(activity, Stopwatch.class));
  } catch (IllegalStateException | SecurityException unavailable) {
   Toast.makeText(activity, "暂时无法启动秒表悬浮窗，请重试。", Toast.LENGTH_SHORT).show();
  }
 }

 private static void showOverlayPermission(Activity activity, String action) {
  TextView explanation = UiKit.label(activity,
   "请在系统设置中允许「课间」显示在其他应用上层。开启后返回，再点「" + action + "」。",
   15, UiKit.INK);
  UiKit.prompt(activity, "开启悬浮窗权限", explanation, "前往设置", () -> {
   try {
    activity.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
     Uri.parse("package:" + activity.getPackageName())));
   } catch (ActivityNotFoundException unavailable) {
    throw new IllegalArgumentException("请手动打开系统设置，为「课间」开启悬浮窗权限。");
   }
  }, null, null).show();
 }

 private static NumberPicker wheel(Activity activity, LinearLayout row, String unit, int max) {
  LinearLayout column = UiKit.col(activity);
  column.setGravity(Gravity.CENTER);
  row.addView(column, new LinearLayout.LayoutParams(0, -2, 1));
  NumberPicker picker = new NumberPicker(activity);
  picker.setMinValue(0);
  picker.setMaxValue(max);
  String[] values = new String[max + 1];
  for (int i = 0; i <= max; i++) values[i] = String.format(Locale.ROOT, "%02d", i);
  picker.setDisplayedValues(values);
  picker.setDescendantFocusability(NumberPicker.FOCUS_BLOCK_DESCENDANTS);
  picker.setContentDescription(unit);
  if (android.os.Build.VERSION.SDK_INT >= 29) {
   picker.setTextColor(UiKit.INK);
   picker.setSelectionDividerHeight(UiKit.dp(activity, 1));
  }
  column.addView(picker, new LinearLayout.LayoutParams(-1, -2));
  TextView label = UiKit.label(activity, unit, 12.5f, UiKit.MUTED, 500);
  label.setGravity(Gravity.CENTER);
  column.addView(label, new LinearLayout.LayoutParams(-1, -2));
  return picker;
 }
}
