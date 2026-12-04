package cn.kejian;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

final class SideDrawer extends Dialog {
 private final Activity activity;
 private final View panel;
 private boolean closing;
 private ValueAnimator shade;
 private float dim;

 SideDrawer(Activity activity, View content) {
  super(activity);
  this.activity = activity;
  this.panel = content;
  setContentView(content);
  Window window = getWindow();
  if (window != null) {
   window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
   window.setGravity(Gravity.RIGHT | Gravity.TOP);
   window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
   window.setDimAmount(0);
   window.setWindowAnimations(0);
  }
  setCanceledOnTouchOutside(true);
 }

 @Override public void show() {
  super.show();
  Window window = getWindow();
  if (window == null) return;
  int width = Math.min(UiKit.dp(activity, 360),
   (int) (activity.getResources().getDisplayMetrics().widthPixels * .80f));
  window.setLayout(width, -1);
  fade(.32f, 300);
  panel.setTranslationX(width);
  panel.animate().translationX(0).setDuration(320).setInterpolator(UiKit.ENTER).start();
 }

 private void fade(float target, int duration) {
  if (shade != null) shade.cancel();
  shade = ValueAnimator.ofFloat(dim, target);
  shade.setDuration(duration);
  shade.setInterpolator(target > dim ? UiKit.ENTER : UiKit.EXIT);
  shade.addUpdateListener(frame -> {
   dim = (float) frame.getAnimatedValue();
   Window window = getWindow();
   if (window != null) window.setDimAmount(dim);
  });
  shade.start();
 }

 @Override public void dismiss() {
  if (closing) return;
  if (activity.isFinishing() || activity.isDestroyed() || !isShowing()) {
   try { super.dismiss(); } catch (RuntimeException ignored) {}
   return;
  }
  closing = true;
  fade(0, 200);
  panel.animate().translationX(Math.max(panel.getWidth(), UiKit.dp(activity, 320)))
   .setDuration(200).setInterpolator(UiKit.EXIT)
   .withEndAction(() -> {
    try { super.dismiss(); }
    catch (RuntimeException ignored) {}
    finally { closing = false; }
   }).start();
 }
}
