package cn.kejian;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

public final class IdleVisual extends View {
 private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Path path = new Path();

 public IdleVisual(Context c) {
  super(c);
  setContentDescription("休息一下");
 }

 @Override protected void onDraw(Canvas c) {
  float size = Math.min(getWidth(), getHeight());
  if (size <= 0) return;
  c.save();
  c.translate((getWidth() - size) / 2f, (getHeight() - size) / 2f);
  c.scale(size / 100f, size / 100f);

  p.setStyle(Paint.Style.FILL);
  p.setColor(UiKit.alpha(UiKit.BRAND, UiKit.dark ? .12f : .08f));
  c.drawCircle(50, 50, 46, p);
  p.setColor(UiKit.tint(UiKit.BRAND));
  c.drawCircle(50, 50, 35, p);

  int accent = UiKit.accentText();
  p.setColor(accent);
  p.setStyle(Paint.Style.STROKE);
  p.setStrokeWidth(2.8f);
  p.setStrokeCap(Paint.Cap.ROUND);
  p.setStrokeJoin(Paint.Join.ROUND);

  // Minimal rounded teacup body and saucer.
  path.reset();
  path.moveTo(31, 44);
  path.lineTo(63, 44);
  path.lineTo(63, 56);
  path.cubicTo(63, 66, 56, 70, 47, 70);
  path.cubicTo(38, 70, 31, 66, 31, 56);
  path.close();
  c.drawPath(path, p);

  c.drawArc(58, 47, 72, 60, -90, 180, false, p);
  c.drawLine(28, 76, 66, 76, p);

  // Twin wavy steam wisps.
  for (int i = 0; i < 2; i++) {
   float sx = 41 + i * 12;
   path.reset();
   path.moveTo(sx, 36);
   path.cubicTo(sx - 4, 30, sx + 4, 26, sx, 20);
   c.drawPath(path, p);
  }

  // Quiet sparkle accent on the upper right.
  p.setStyle(Paint.Style.FILL);
  path.reset();
  path.moveTo(73, 25);
  path.lineTo(74.4f, 28.6f);
  path.lineTo(78, 30);
  path.lineTo(74.4f, 31.4f);
  path.lineTo(73, 35);
  path.lineTo(71.6f, 31.4f);
  path.lineTo(68, 30);
  path.lineTo(71.6f, 28.6f);
  path.close();
  c.drawPath(path, p);

  c.restore();
 }
}
