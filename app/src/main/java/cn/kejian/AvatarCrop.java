package cn.kejian;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.Consumer;

final class AvatarCrop extends View {
 private final Bitmap image;
 private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
 private final Path outsideCircle = new Path();
 private final ScaleGestureDetector zoom;
 private float scale;
 private float minimumScale;
 private float x;
 private float y;
 private float lastX;
 private float lastY;

 static void show(Activity activity, Bitmap image, Consumer<Bitmap> save) {
  AvatarCrop crop = new AvatarCrop(activity, image);
  crop.setOutlineProvider(new ViewOutlineProvider() {
   @Override public void getOutline(View view, Outline outline) {
    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), UiKit.dp(activity, 24));
   }
  });
  crop.setClipToOutline(true);

  LinearLayout body = UiKit.col(activity);
  int edge = Math.max(1, Math.min(UiKit.dp(activity, 288), Math.min(
   activity.getResources().getDisplayMetrics().widthPixels - UiKit.dp(activity, 60),
   activity.getResources().getDisplayMetrics().heightPixels / 3)));
  LinearLayout.LayoutParams preview = new LinearLayout.LayoutParams(edge, edge);
  preview.gravity = Gravity.CENTER_HORIZONTAL;
  body.addView(crop, preview);

  TextView tip = UiKit.label(activity, "拖动调整位置，双指缩放", 13, UiKit.MUTED, 400);
  tip.setGravity(Gravity.CENTER);
  tip.setPadding(0, UiKit.dp(activity, 12), 0, 0);
  body.addView(tip);

  Dialog dialog = UiKit.prompt(activity, "裁剪头像", body, "保存",
   () -> save.accept(crop.export()), null, null);
  dialog.setOnDismissListener(ignored -> image.recycle());
  dialog.show();
 }

 private AvatarCrop(Activity activity, Bitmap image) {
  super(activity);
  this.image = image;
  setContentDescription("头像裁剪预览");
  zoom = new ScaleGestureDetector(activity, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
   @Override public boolean onScale(ScaleGestureDetector detector) {
    float next = Math.max(minimumScale, Math.min(minimumScale * 5, scale * detector.getScaleFactor()));
    float fx = detector.getFocusX();
    float fy = detector.getFocusY();
    x = fx - (fx - x) * next / scale;
    y = fy - (fy - y) * next / scale;
    scale = next;
    constrain();
    return true;
   }
  });
  zoom.setQuickScaleEnabled(false);
 }

 @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
  minimumScale = Math.max((float) width / image.getWidth(), (float) height / image.getHeight());
  scale = minimumScale;
  x = (width - image.getWidth() * scale) / 2;
  y = (height - image.getHeight() * scale) / 2;
  outsideCircle.reset();
  outsideCircle.setFillType(Path.FillType.EVEN_ODD);
  outsideCircle.addRect(0, 0, width, height, Path.Direction.CW);
  outsideCircle.addCircle(width / 2f, height / 2f, Math.min(width, height) / 2f, Path.Direction.CW);
 }

 private void constrain() {
  x = Math.min(0, Math.max(getWidth() - image.getWidth() * scale, x));
  y = Math.min(0, Math.max(getHeight() - image.getHeight() * scale, y));
  invalidate();
 }

 @Override public boolean onTouchEvent(MotionEvent event) {
  zoom.onTouchEvent(event);
  int action = event.getActionMasked();
  if (action == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
  if (action == MotionEvent.ACTION_MOVE && event.getPointerCount() == 1 && !zoom.isInProgress()) {
   x += event.getX() - lastX;
   y += event.getY() - lastY;
   constrain();
  }
  int index = action == MotionEvent.ACTION_POINTER_UP && event.getActionIndex() == 0 ? 1 : 0;
  lastX = event.getX(index);
  lastY = event.getY(index);
  if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
   getParent().requestDisallowInterceptTouchEvent(false);
  }
  return true;
 }

 private void drawImage(Canvas canvas) {
  paint.setStyle(Paint.Style.FILL);
  paint.setColor(0xffffffff);
  canvas.drawBitmap(image, null,
   new RectF(x, y, x + image.getWidth() * scale, y + image.getHeight() * scale), paint);
 }

 @Override protected void onDraw(Canvas canvas) {
  if (image.isRecycled()) return;
  drawImage(canvas);
  paint.setStyle(Paint.Style.FILL);
  paint.setColor(0x99000000);
  canvas.drawPath(outsideCircle, paint);
  paint.setStyle(Paint.Style.STROKE);
  paint.setStrokeWidth(UiKit.dp(getContext(), 1.5f));
  paint.setColor(0xccffffff);
  float r = Math.min(getWidth(), getHeight()) / 2f - paint.getStrokeWidth() / 2f;
  canvas.drawCircle(getWidth() / 2f, getHeight() / 2f, r, paint);
 }

 private Bitmap export() {
  if (getWidth() == 0 || getHeight() == 0) throw new IllegalArgumentException("裁剪预览尚未就绪");
  int edge = 384;
  Bitmap result = Bitmap.createBitmap(edge, edge, Bitmap.Config.ARGB_8888);
  Canvas canvas = new Canvas(result);
  canvas.scale((float) edge / getWidth(), (float) edge / getHeight());
  drawImage(canvas);
  return result;
 }
}
