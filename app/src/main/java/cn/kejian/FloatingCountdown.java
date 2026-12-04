package cn.kejian;

import android.animation.ValueAnimator;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Locale;

public class FloatingCountdown extends Service {
 static final String DURATION = "duration_seconds";
 static final String PREFS = "countdown";
 private static final String CHANNEL = "floating_countdown";
 private static final int NOTIFICATION_ID = 7411;

 private final Countdown timer = new Countdown();
 private final Handler handler = new Handler(Looper.getMainLooper());
 private final Runnable tick = this::refresh;
 private final Runnable stopwatchFrame = this::drawStopwatchFrame;
 private long stopwatchElapsed;
 private long stopwatchStarted = -1;
 private WindowManager windows;
 private WindowManager.LayoutParams position;
 private LinearLayout panel;
 private TextView display;
 private TextView state;
 private Button pause;
 private ValueAnimator snap;
 private boolean dockRight = true;
 private float downX;
 private float downY;
 private int startX;
 private int startY;
 private boolean dragging;
 private Point dragArea;
 private View completionBanner;
 private boolean completionShown;

 protected boolean isStopwatch() {
  return false;
 }

 @Override public int onStartCommand(Intent intent, int flags, int startId) {
  int duration = intent == null ? 0 : intent.getIntExtra(DURATION, 0);
  boolean stopwatch = isStopwatch();
  if (!stopwatch && (duration < 1 || duration > Countdown.MAX_SECONDS)) {
   stopSelf(startId);
   return START_NOT_STICKY;
  }
  NotificationManager notifications = getSystemService(NotificationManager.class);
  String channel = stopwatch ? "floating_stopwatch" : CHANNEL;
  String title = stopwatch ? "悬浮秒表" : "悬浮倒计时";
  notifications.createNotificationChannel(new NotificationChannel(
   channel, title, NotificationManager.IMPORTANCE_LOW));
  int icon = getResources().getIdentifier(
   stopwatch ? "ic_tool_stopwatch" : "ic_tool_countdown", "drawable", getPackageName());
  startForeground(stopwatch ? NOTIFICATION_ID + 1 : NOTIFICATION_ID, new Notification.Builder(this, channel)
   .setSmallIcon(icon)
   .setContentTitle(title)
   .setOngoing(true)
   .build());
  boolean opening = panel == null;
  if (opening && !attachPanel()) {
   Toast.makeText(this, "无法显示计时悬浮窗，请检查权限。", Toast.LENGTH_SHORT).show();
   stopSelf(startId);
   return START_NOT_STICKY;
  }
  if (!stopwatch) {
   clearCompletion();
   timer.start(duration, SystemClock.elapsedRealtime());
   getSharedPreferences(PREFS, MODE_PRIVATE).edit().putInt(DURATION, duration).apply();
  }
  refresh();
  return START_NOT_STICKY;
 }

 private int modeColor() {
  if (isStopwatch()) return UiKit.dark ? 0xff78dcc9 : 0xff126f65;
  return UiKit.dark ? 0xffffc476 : 0xffa1510e;
 }

 private boolean attachPanel() {
  UiKit.apply(this);
  windows = getSystemService(WindowManager.class);
  LinearLayout card = UiKit.col(this);
  card.setPadding(dp(12), dp(8), dp(12), dp(10));
  GradientDrawable surface = UiKit.outlined(this, UiKit.SURFACE, 24, UiKit.LINE);
  surface.setStroke(dp(1.2f), UiKit.LINE);
  card.setBackground(surface);
  UiKit.lift(card, 10);

  LinearLayout handle = UiKit.col(this);
  handle.setPadding(0, dp(2), 0, dp(8));
  card.addView(handle, new LinearLayout.LayoutParams(-1, -2));

  View grip = new View(this);
  grip.setBackground(UiKit.shape(this, UiKit.MUTED, 3));
  grip.setAlpha(.45f);
  LinearLayout.LayoutParams gripLayout = new LinearLayout.LayoutParams(dp(28), dp(3));
  gripLayout.gravity = Gravity.CENTER;
  gripLayout.bottomMargin = dp(6);
  handle.addView(grip, gripLayout);

  int accentTone = modeColor();
  LinearLayout modeRow = UiKit.row(this);
  modeRow.setGravity(Gravity.CENTER);
  ImageView modeGlyph = UiKit.glyph(this, isStopwatch() ? Glyph.Shape.STOPWATCH : Glyph.Shape.HOURGLASS, accentTone, 14);
  LinearLayout.LayoutParams mgp = new LinearLayout.LayoutParams(dp(14), dp(14));
  mgp.setMarginEnd(dp(4));
  modeRow.addView(modeGlyph, mgp);
  state = UiKit.label(this, "", 12, accentTone, 600);
  modeRow.addView(state);
  handle.addView(modeRow);

  display = UiKit.label(this, "", 28, UiKit.INK, 700);
  if (isStopwatch()) display.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
  display.setFontFeatureSettings("tnum");
  display.setSingleLine(true);
  display.setAutoSizeTextTypeUniformWithConfiguration(10, 28, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
  display.setGravity(Gravity.CENTER);
  display.setPadding(0, dp(2), 0, 0);
  handle.addView(display);
  handle.setOnTouchListener((view, event) -> drag(event));

  LinearLayout controls = UiKit.row(this);
  card.addView(controls);
  pause = addControl(controls, "暂停", true, () -> {
   long now = SystemClock.elapsedRealtime();
   if (!isStopwatch()) {
    timer.togglePause(now);
   } else if (stopwatchStarted >= 0) {
    stopwatchElapsed += now - stopwatchStarted;
    stopwatchStarted = -1;
   } else {
    stopwatchStarted = now;
   }
   refresh();
  });
  addControl(controls, isStopwatch() ? "归零" : "重置", false, () -> {
   if (isStopwatch()) {
    stopwatchElapsed = 0;
    stopwatchStarted = -1;
   } else {
    clearCompletion();
    timer.reset(SystemClock.elapsedRealtime());
   }
   refresh();
  });
  addControl(controls, "停止", false, this::stopSelf);

  Point area = usableSize();
  position = new WindowManager.LayoutParams(
   Math.min(dp(246), area.x), -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
   WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
  position.gravity = Gravity.TOP | Gravity.LEFT;
  if (Build.VERSION.SDK_INT >= 30) {
   position.setFitInsetsTypes(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
   position.setFitInsetsIgnoringVisibility(true);
  }
  position.x = edgeX(area);
  position.y = dp(isStopwatch() ? 150 : 24);
  try {
   windows.addView(card, position);
   panel = card;
   card.post(this::reposition);
   return true;
  } catch (WindowManager.BadTokenException | SecurityException denied) {
   return false;
  }
 }

 private Button addControl(LinearLayout controls, String label, boolean primary, Runnable action) {
  Button button = UiKit.action(this, label, primary, action);
  button.setTextSize(13);
  button.setMinHeight(dp(38));
  button.setMinimumHeight(dp(38));
  button.setPadding(0, 0, 0, 0);
  LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(38), 1);
  lp.setMargins(dp(2), 0, dp(2), 0);
  controls.addView(button, lp);
  return button;
 }

 private boolean drag(MotionEvent event) {
  switch (event.getActionMasked()) {
   case MotionEvent.ACTION_DOWN:
    cancelSnap();
    downX = event.getRawX();
    downY = event.getRawY();
    startX = position.x;
    startY = position.y;
    dragging = false;
    dragArea = usableSize();
    return true;
   case MotionEvent.ACTION_MOVE:
    int dx = Math.round(event.getRawX() - downX);
    int dy = Math.round(event.getRawY() - downY);
    if (!dragging && Math.hypot(dx, dy) >= ViewConfiguration.get(this).getScaledTouchSlop()) {
     dragging = true;
    }
    if (dragging) move(startX + dx, startY + dy, dragArea);
    return true;
   case MotionEvent.ACTION_UP:
   case MotionEvent.ACTION_CANCEL:
    snapToEdge();
    dragging = false;
    return true;
   default:
    return true;
  }
 }

 private void snapToEdge() {
  Point area = usableSize();
  dockRight = position.x * 2 >= area.x - position.width;
  int target = edgeX(area);
  if (position.x == target) return;
  snap = ValueAnimator.ofInt(position.x, target);
  snap.setDuration(180);
  snap.setInterpolator(UiKit.ENTER);
  snap.addUpdateListener(animation -> move((int) animation.getAnimatedValue(), position.y, area));
  snap.start();
 }

 private int edgeX(Point area) {
  int gap = Math.min(dp(6), Math.max(0, area.x - position.width) / 2);
  return dockRight ? area.x - position.width - gap : gap;
 }

 private void move(int x, int y, Point area) {
  if (panel == null) return;
  position.x = Math.max(0, Math.min(x, area.x - position.width));
  position.y = Math.max(0, Math.min(y, area.y - panel.getHeight()));
  try {
   windows.updateViewLayout(panel, position);
  } catch (IllegalArgumentException | SecurityException detached) {
   stopSelf();
  }
 }

 private Point usableSize() {
  if (Build.VERSION.SDK_INT >= 30) {
   android.view.WindowMetrics metrics = windows.getMaximumWindowMetrics();
   Insets insets = metrics.getWindowInsets().getInsetsIgnoringVisibility(
    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
   return new Point(metrics.getBounds().width() - insets.left - insets.right,
    metrics.getBounds().height() - insets.top - insets.bottom);
  }
  Point size = new Point();
  windows.getDefaultDisplay().getSize(size);
  return size;
 }

 @Override public void onConfigurationChanged(Configuration configuration) {
  super.onConfigurationChanged(configuration);
  handler.post(this::reposition);
 }

 private void reposition() {
  if (panel == null) return;
  cancelSnap();
  Point area = usableSize();
  position.width = Math.min(dp(246), area.x);
  move(edgeX(area), position.y, area);
 }

 private void cancelSnap() {
  if (snap != null) {
   snap.cancel();
   snap = null;
  }
 }

 private void refresh() {
  if (isStopwatch()) {
   display.removeCallbacks(stopwatchFrame);
   boolean running = stopwatchStarted >= 0;
   state.setText(running ? "秒表" : "已暂停");
   pause.setText(running ? "暂停" : stopwatchElapsed > 0 ? "继续" : "开始");
   drawStopwatchFrame();
   return;
  }
  handler.removeCallbacks(tick);
  long now = SystemClock.elapsedRealtime();
  long remaining = timer.remaining(now);
  long seconds = (remaining + 999) / 1000;
  display.setText(String.format(Locale.ROOT, "%02d:%02d:%02d",
   seconds / 3600, seconds / 60 % 60, seconds % 60));
  boolean running = timer.running(now);
  state.setText(running ? "倒计时" : remaining == 0 ? "已结束" : "已暂停");
  pause.setText(running || remaining == 0 ? "暂停" : "继续");
  pause.setEnabled(remaining > 0);
  pause.setAlpha(remaining > 0 ? 1f : .45f);
  if (running) handler.postDelayed(tick, (remaining - 1) % 1000 + 1);
  if (remaining == 0 && !completionShown) {
   completionShown = true;
   showCompletion();
  }
 }

 private void drawStopwatchFrame() {
  if (panel == null) return;
  boolean running = stopwatchStarted >= 0;
  long millis = stopwatchElapsed;
  if (running) millis += SystemClock.elapsedRealtime() - stopwatchStarted;
  display.setText(Stopwatch.format(millis));
  if (running) display.postOnAnimation(stopwatchFrame);
 }

 private void showCompletion() {
  int amber = UiKit.dark ? 0xffffc476 : 0xffa1510e;
  LinearLayout banner = UiKit.row(this);
  banner.setPadding(dp(16), dp(12), dp(18), dp(12));
  banner.setBackground(UiKit.outlined(this, UiKit.SURFACE, 22, UiKit.LINE));
  UiKit.lift(banner, 10);
  banner.setContentDescription("倒计时已结束，点击或上滑关闭");

  ImageView icon = UiKit.glyph(this, Glyph.Shape.HOURGLASS, amber, 18);
  icon.setScaleType(ImageView.ScaleType.CENTER);
  icon.setBackground(UiKit.shape(this, UiKit.tint(amber), 17));
  LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(34), dp(34));
  ip.setMarginEnd(dp(12));
  banner.addView(icon, ip);

  LinearLayout copy = UiKit.col(this);
  copy.addView(UiKit.label(this, "倒计时已结束", 15, UiKit.INK, 700));
  copy.addView(UiKit.label(this, "点击或上滑关闭", 12, UiKit.MUTED, 400));
  banner.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));

  banner.setOnClickListener(view -> dismissCompletion(banner));
  banner.setOnTouchListener(new View.OnTouchListener() {
   private float down;
   private boolean swiping;

   @Override public boolean onTouch(View view, MotionEvent event) {
    switch (event.getActionMasked()) {
     case MotionEvent.ACTION_DOWN:
      banner.animate().cancel();
      down = event.getRawY();
      swiping = false;
      return true;
     case MotionEvent.ACTION_MOVE:
      float offset = Math.min(0, event.getRawY() - down);
      swiping |= Math.abs(offset) > ViewConfiguration.get(FloatingCountdown.this).getScaledTouchSlop();
      banner.setTranslationY(offset);
      banner.setAlpha(Math.max(.35f, 1f + offset / dp(80)));
      return true;
     case MotionEvent.ACTION_UP:
      if (!swiping) banner.performClick();
      else if (event.getRawY() - down <= -dp(18)) dismissCompletion(banner);
      else banner.animate().translationY(0).alpha(1).setDuration(140).start();
      return true;
     case MotionEvent.ACTION_CANCEL:
      banner.animate().translationY(0).alpha(1).setDuration(140).start();
      return true;
     default:
      return true;
    }
   }
  });

  WindowManager.LayoutParams layout = new WindowManager.LayoutParams(
   Math.max(1, Math.min(dp(380), usableSize().x - dp(24))), -2,
   WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
   WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
  layout.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
  layout.y = dp(8);
  if (Build.VERSION.SDK_INT >= 30) {
   layout.setFitInsetsTypes(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
   layout.setFitInsetsIgnoringVisibility(true);
  }
  try {
   banner.setTranslationY(-dp(16));
   banner.setAlpha(0);
   windows.addView(banner, layout);
   completionBanner = banner;
   banner.animate().translationY(0).alpha(1).setDuration(220)
    .setInterpolator(UiKit.ENTER).start();
  } catch (WindowManager.BadTokenException | SecurityException ignored) {
   // The countdown panel still shows its finished state.
  }
 }

 private void dismissCompletion(View banner) {
  banner.setOnTouchListener((view, event) -> true);
  banner.animate().translationY(-dp(24)).alpha(0).setDuration(160).withEndAction(() -> {
   if (completionBanner == banner) removeCompletion();
  }).start();
 }

 private void removeCompletion() {
  View banner = completionBanner;
  completionBanner = null;
  if (banner == null) return;
  banner.animate().cancel();
  windows.removeViewImmediate(banner);
 }

 private void clearCompletion() {
  removeCompletion();
  completionShown = false;
 }

 private int dp(float value) {
  return UiKit.dp(this, value);
 }

 @Override public void onDestroy() {
  cancelSnap();
  handler.removeCallbacksAndMessages(null);
  if (display != null) display.removeCallbacks(stopwatchFrame);
  removeCompletion();
  if (panel != null && panel.isAttachedToWindow()) windows.removeViewImmediate(panel);
  panel = null;
  stopForeground(STOP_FOREGROUND_REMOVE);
  super.onDestroy();
 }

 @Override public IBinder onBind(Intent intent) {
  return null;
 }
}
