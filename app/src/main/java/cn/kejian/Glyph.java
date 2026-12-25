package cn.kejian;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.widget.ImageView;

/** Line icons drawn on a 24-unit grid with rounded 1.8-unit strokes, tinted with one colour. */
final class Glyph extends Drawable {
 enum Shape {
  BACK, CHEVRON_RIGHT, CHEVRON_LEFT, CHEVRON_DOWN, CHEVRON_UP, CLOSE, PLUS, CHECK, MORE_V, MORE_H,
  MENU, SEARCH, GRID, ROWS, FILTER, DRAG, UNDO, ERASER, TRASH, RESTORE, REFRESH, ARCHIVE, UNARCHIVE,
  PIN, PIN_FILLED, PALETTE, LABEL, IMAGE, CAMERA, DRAW, EDIT, CHECKLIST, TEXT, CHECK_OFF, CHECK_ON,
  COPY, EXTERNAL, LOCATION, CLOCK, PERSON, CALENDAR, SCHOOL, BELL, INFO, SWAP, DOCK, TABLE, SUN, MOON,
  AUTO, PLAY, PAUSE, STOP, IMPORT, EXPORT, BOOKMARK, LOCK, TOOLBOX, HOURGLASS, STOPWATCH, ID_CARD,
  MEGAPHONE, PHONE, SPARKLE, LAYERS
 }

 private final Shape shape;
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Path path=new Path();
 private final RectF oval=new RectF();
 private final int intrinsic;
 private int color;

 Glyph(Context context,Shape shape,int color){this(context,shape,color,24);}

 Glyph(Context context,Shape shape,int color,int sizeDp){
  this.shape=shape;this.color=color;
  intrinsic=UiKit.dp(context,sizeDp);
  paint.setStrokeCap(Paint.Cap.ROUND);
  paint.setStrokeJoin(Paint.Join.ROUND);
 }

 static ImageView view(Context context,Shape shape,int color,int sizeDp){
  ImageView image=new ImageView(context);
  image.setImageDrawable(new Glyph(context,shape,color));
  image.setScaleType(ImageView.ScaleType.FIT_CENTER);
  image.setImportantForAccessibility(ImageView.IMPORTANT_FOR_ACCESSIBILITY_NO);
  image.setMinimumWidth(UiKit.dp(context,sizeDp));
  image.setMinimumHeight(UiKit.dp(context,sizeDp));
  return image;
 }

 Glyph color(int value){color=value;invalidateSelf();return this;}
 Shape shape(){return shape;}

 @Override public int getIntrinsicWidth(){return intrinsic;}
 @Override public int getIntrinsicHeight(){return intrinsic;}
 @Override public void setAlpha(int alpha){paint.setAlpha(alpha);invalidateSelf();}
 @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);invalidateSelf();}
 @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}

 @Override public void draw(Canvas c){
  Rect b=getBounds();
  float side=Math.min(b.width(),b.height());
  if(side<=0)return;
  int alpha=paint.getAlpha();
  c.save();
  c.translate(b.exactCenterX()-side/2,b.exactCenterY()-side/2);
  c.scale(side/24f,side/24f);
  paint.setColor(color);
  paint.setAlpha(Math.round(alpha*(color>>>24)/255f));
  paint.setStrokeWidth(1.8f);
  stroke();
  shape(c);
  c.restore();
  paint.setAlpha(alpha);
 }

 private void stroke(){paint.setStyle(Paint.Style.STROKE);}
 private void fill(){paint.setStyle(Paint.Style.FILL);}
 private void line(Canvas c,float x1,float y1,float x2,float y2){c.drawLine(x1,y1,x2,y2,paint);}
 private void circle(Canvas c,float x,float y,float r){c.drawCircle(x,y,r,paint);}
 private void dot(Canvas c,float x,float y,float r){fill();c.drawCircle(x,y,r,paint);stroke();}
 private void rect(Canvas c,float l,float t,float r,float bottom,float radius){c.drawRoundRect(l,t,r,bottom,radius,radius,paint);}
 private void poly(Canvas c,boolean closed,float... p){
  path.reset();path.moveTo(p[0],p[1]);
  for(int i=2;i<p.length;i+=2)path.lineTo(p[i],p[i+1]);
  if(closed)path.close();
  c.drawPath(path,paint);
 }
 private void arc(Canvas c,float cx,float cy,float r,float start,float sweep){
  oval.set(cx-r,cy-r,cx+r,cy+r);c.drawArc(oval,start,sweep,false,paint);
 }

 private void shape(Canvas c){
  switch(shape){
   case BACK:line(c,19,12,5.5f,12);poly(c,false,11,6,5,12,11,18);break;
   case CHEVRON_RIGHT:poly(c,false,9.5f,5.5f,16,12,9.5f,18.5f);break;
   case CHEVRON_LEFT:poly(c,false,14.5f,5.5f,8,12,14.5f,18.5f);break;
   case CHEVRON_DOWN:poly(c,false,6,9.5f,12,15.5f,18,9.5f);break;
   case CHEVRON_UP:poly(c,false,6,14.5f,12,8.5f,18,14.5f);break;
   case CLOSE:line(c,6.5f,6.5f,17.5f,17.5f);line(c,17.5f,6.5f,6.5f,17.5f);break;
   case PLUS:line(c,12,5,12,19);line(c,5,12,19,12);break;
   case CHECK:poly(c,false,5,12.5f,9.8f,17.2f,19,7.5f);break;
   case MORE_V:dot(c,12,5.5f,1.7f);dot(c,12,12,1.7f);dot(c,12,18.5f,1.7f);break;
   case MORE_H:dot(c,5.5f,12,1.7f);dot(c,12,12,1.7f);dot(c,18.5f,12,1.7f);break;
   case MENU:line(c,4,7,20,7);line(c,4,12,20,12);line(c,4,17,20,17);break;
   case SEARCH:circle(c,10.8f,10.8f,6.3f);line(c,15.5f,15.5f,20,20);break;
   case GRID:rect(c,4,4,10.8f,10.8f,2);rect(c,13.2f,4,20,10.8f,2);rect(c,4,13.2f,10.8f,20,2);rect(c,13.2f,13.2f,20,20,2);break;
   case ROWS:rect(c,4,4.5f,20,10.8f,2);rect(c,4,13.2f,20,19.5f,2);break;
   case FILTER:line(c,4,7.5f,10.5f,7.5f);line(c,15.5f,7.5f,20,7.5f);circle(c,13,7.5f,2.3f);
    line(c,4,16.5f,6.5f,16.5f);line(c,11.5f,16.5f,20,16.5f);circle(c,9,16.5f,2.3f);break;
   case DRAG:for(int row=0;row<3;row++){dot(c,9,6.5f+row*5.5f,1.5f);dot(c,15,6.5f+row*5.5f,1.5f);}break;
   case UNDO:poly(c,false,8.5f,5.8f,4.5f,9.8f,8.5f,13.8f);
    path.reset();path.moveTo(4.8f,9.8f);path.lineTo(14,9.8f);oval.set(9.6f,9.8f,18.4f,18.6f);
    path.arcTo(oval,-90,180);path.lineTo(10,18.6f);c.drawPath(path,paint);break;
   case ERASER:c.save();c.rotate(-45,12,12);rect(c,5.2f,8.6f,18.8f,15.4f,2.4f);line(c,10.4f,8.6f,10.4f,15.4f);c.restore();
    line(c,13.5f,20.2f,19.5f,20.2f);break;
   case TRASH:line(c,4.5f,7,19.5f,7);poly(c,false,9.5f,7,9.5f,4.6f,14.5f,4.6f,14.5f,7);
    path.reset();path.moveTo(6.5f,7);path.lineTo(7.4f,18.5f);path.quadTo(7.6f,20,9,20);path.lineTo(15,20);
    path.quadTo(16.4f,20,16.6f,18.5f);path.lineTo(17.5f,7);c.drawPath(path,paint);
    line(c,10.2f,10.8f,10.2f,16.2f);line(c,13.8f,10.8f,13.8f,16.2f);break;
   case REFRESH:refresh(c);break;
   case RESTORE:c.save();c.scale(-1,1,12,12);refresh(c);c.restore();break;
   case ARCHIVE:rect(c,3.5f,4.5f,20.5f,8.5f,1.6f);path.reset();path.moveTo(5,8.5f);path.lineTo(5,17.5f);
    path.quadTo(5,19.5f,7,19.5f);path.lineTo(17,19.5f);path.quadTo(19,19.5f,19,17.5f);path.lineTo(19,8.5f);c.drawPath(path,paint);
    line(c,10,12.5f,14,12.5f);break;
   case UNARCHIVE:rect(c,3.5f,4.5f,20.5f,8.5f,1.6f);path.reset();path.moveTo(5,8.5f);path.lineTo(5,17.5f);
    path.quadTo(5,19.5f,7,19.5f);path.lineTo(17,19.5f);path.quadTo(19,19.5f,19,17.5f);path.lineTo(19,8.5f);c.drawPath(path,paint);
    line(c,12,16.8f,12,11.6f);poly(c,false,9.8f,13.8f,12,11.6f,14.2f,13.8f);break;
   case PIN:pin(c,false);break;
   case PIN_FILLED:pin(c,true);break;
   case PALETTE:palette(c);break;
   case LABEL:poly(c,true,4.5f,6.5f,14.6f,6.5f,20,12,14.6f,17.5f,4.5f,17.5f);break;
   case IMAGE:rect(c,3.5f,4.5f,20.5f,19.5f,2.6f);circle(c,9,9.6f,1.6f);
    poly(c,false,3.8f,17.2f,9,12.2f,12.6f,15.6f,15.2f,13.2f,20.2f,17.8f);break;
   case CAMERA:rect(c,3,7,21,19,2.6f);poly(c,false,8,7,9.4f,4.8f,14.6f,4.8f,16,7);circle(c,12,12.8f,3.5f);break;
   case DRAW:path.reset();path.moveTo(4,16.6f);path.cubicTo(6,12.4f,8.1f,10.4f,9.6f,11.8f);path.cubicTo(11.1f,13.2f,8.6f,16.4f,10.3f,17.4f);
    path.cubicTo(12.2f,18.5f,14.4f,13.3f,16.3f,13.6f);path.cubicTo(17.6f,13.8f,17.3f,16,18.5f,16.4f);path.cubicTo(19.2f,16.6f,19.8f,16.1f,20.3f,15.4f);
    c.drawPath(path,paint);line(c,13.2f,9.2f,18.6f,3.8f);break;
   case EDIT:path.reset();path.moveTo(4.6f,19.4f);path.lineTo(5.4f,15.6f);path.lineTo(15.2f,5.8f);
    path.cubicTo(16,5,17.2f,5,18,5.8f);path.cubicTo(18.8f,6.6f,18.8f,7.8f,18,8.6f);path.lineTo(8.2f,18.4f);path.close();
    c.drawPath(path,paint);line(c,13.6f,7.4f,16.4f,10.2f);break;
   case CHECKLIST:poly(c,false,4,7.3f,5.7f,9,8.8f,5.8f);line(c,11.8f,7.4f,20,7.4f);
    poly(c,false,4,16.3f,5.7f,18,8.8f,14.8f);line(c,11.8f,16.4f,20,16.4f);break;
   case TEXT:line(c,5,6.5f,19,6.5f);line(c,5,11,19,11);line(c,5,15.5f,19,15.5f);line(c,5,20,13,20);break;
   case CHECK_OFF:rect(c,4.5f,4.5f,19.5f,19.5f,3.6f);break;
   case CHECK_ON:checked(c);break;
   case COPY:rect(c,8.5f,8.5f,20,20,2.6f);path.reset();path.moveTo(15.5f,8.5f);path.lineTo(15.5f,6.2f);
    path.quadTo(15.5f,4,13.3f,4);path.lineTo(6.2f,4);path.quadTo(4,4,4,6.2f);path.lineTo(4,13.3f);path.quadTo(4,15.5f,6.2f,15.5f);
    path.lineTo(8.5f,15.5f);c.drawPath(path,paint);break;
   case EXTERNAL:poly(c,false,13.5f,4.5f,19.5f,4.5f,19.5f,10.5f);line(c,19.5f,4.5f,11.5f,12.5f);
    path.reset();path.moveTo(17.5f,13.5f);path.lineTo(17.5f,17.8f);path.quadTo(17.5f,20,15.3f,20);path.lineTo(6.2f,20);
    path.quadTo(4,20,4,17.8f);path.lineTo(4,8.7f);path.quadTo(4,6.5f,6.2f,6.5f);path.lineTo(10.5f,6.5f);c.drawPath(path,paint);break;
   case LOCATION:path.reset();path.moveTo(12,20.8f);path.cubicTo(12,20.8f,18.5f,15.2f,18.5f,10);
    path.cubicTo(18.5f,6.4f,15.6f,3.5f,12,3.5f);path.cubicTo(8.4f,3.5f,5.5f,6.4f,5.5f,10);path.cubicTo(5.5f,15.2f,12,20.8f,12,20.8f);
    path.close();c.drawPath(path,paint);circle(c,12,10,2.4f);break;
   case CLOCK:circle(c,12,12,8.5f);poly(c,false,12,7.6f,12,12,15,13.9f);break;
   case PERSON:circle(c,12,8,3.6f);path.reset();path.moveTo(5,20);path.cubicTo(5,16.4f,8.1f,14,12,14);
    path.cubicTo(15.9f,14,19,16.4f,19,20);c.drawPath(path,paint);break;
   case CALENDAR:rect(c,4,5.5f,20,20,2.6f);line(c,4,10,20,10);line(c,8.5f,3.5f,8.5f,7);line(c,15.5f,3.5f,15.5f,7);
    dot(c,8.5f,14,1.1f);dot(c,12,14,1.1f);dot(c,15.5f,14,1.1f);break;
   case SCHOOL:poly(c,true,2.6f,9.5f,12,5,21.4f,9.5f,12,14);path.reset();path.moveTo(6.5f,11.7f);path.lineTo(6.5f,15.4f);
    path.cubicTo(6.5f,15.4f,8.6f,18,12,18);path.cubicTo(15.4f,18,17.5f,15.4f,17.5f,15.4f);path.lineTo(17.5f,11.7f);
    c.drawPath(path,paint);line(c,21.4f,9.5f,21.4f,14);break;
   case BELL:path.reset();path.moveTo(6.5f,16.5f);path.lineTo(6.5f,11);path.cubicTo(6.5f,7.7f,8.9f,5,12,5);
    path.cubicTo(15.1f,5,17.5f,7.7f,17.5f,11);path.lineTo(17.5f,16.5f);c.drawPath(path,paint);line(c,4.8f,16.5f,19.2f,16.5f);
    path.reset();path.moveTo(10.2f,19.3f);path.cubicTo(10.6f,20,11.2f,20.4f,12,20.4f);path.cubicTo(12.8f,20.4f,13.4f,20,13.8f,19.3f);
    c.drawPath(path,paint);line(c,12,3.3f,12,5);break;
   case INFO:circle(c,12,12,8.5f);line(c,12,11,12,16.2f);dot(c,12,7.9f,1.15f);break;
   case SWAP:poly(c,false,7.5f,4.5f,4.5f,7.5f,7.5f,10.5f);line(c,4.5f,7.5f,17.5f,7.5f);
    poly(c,false,16.5f,13.5f,19.5f,16.5f,16.5f,19.5f);line(c,19.5f,16.5f,6.5f,16.5f);break;
   case DOCK:rect(c,3,7.5f,21,16.5f,4.5f);dot(c,8,12,1.15f);dot(c,12,12,1.15f);dot(c,16,12,1.15f);break;
   case TABLE:rect(c,4,4.5f,20,19.5f,2.6f);line(c,4,9.5f,20,9.5f);line(c,9.4f,9.5f,9.4f,19.5f);line(c,14.6f,9.5f,14.6f,19.5f);
    line(c,4,14.5f,20,14.5f);break;
   case SUN:circle(c,12,12,3.8f);for(int i=0;i<8;i++){double a=i*Math.PI/4;
    line(c,12+(float)Math.cos(a)*6.6f,12+(float)Math.sin(a)*6.6f,12+(float)Math.cos(a)*8.6f,12+(float)Math.sin(a)*8.6f);}break;
   case MOON:path.reset();path.moveTo(19.6f,14.6f);path.cubicTo(18.6f,15,17.5f,15.2f,16.3f,15.2f);
    path.cubicTo(11.9f,15.2f,8.3f,11.6f,8.3f,7.2f);path.cubicTo(8.3f,6,8.6f,4.9f,9,3.9f);
    path.cubicTo(5.9f,5.1f,3.8f,8.1f,3.8f,11.6f);path.cubicTo(3.8f,16.2f,7.5f,19.9f,12.1f,19.9f);
    path.cubicTo(15.6f,19.9f,18.5f,17.7f,19.6f,14.6f);path.close();c.drawPath(path,paint);break;
   case AUTO:circle(c,12,12,8.2f);fill();oval.set(3.8f,3.8f,20.2f,20.2f);c.drawArc(oval,90,180,true,paint);stroke();break;
   case PLAY:fill();paint.setStyle(Paint.Style.FILL_AND_STROKE);poly(c,true,8.2f,5.6f,18.4f,12,8.2f,18.4f);stroke();break;
   case PAUSE:fill();rect(c,6.6f,5.4f,10.2f,18.6f,1.3f);rect(c,13.8f,5.4f,17.4f,18.6f,1.3f);stroke();break;
   case STOP:fill();rect(c,6.4f,6.4f,17.6f,17.6f,2.6f);stroke();break;
   case IMPORT:line(c,12,4,12,14.6f);poly(c,false,7.6f,10.4f,12,14.8f,16.4f,10.4f);tray(c);break;
   case EXPORT:line(c,12,15,12,4.4f);poly(c,false,7.6f,8.8f,12,4.4f,16.4f,8.8f);tray(c);break;
   case BOOKMARK:poly(c,true,6.5f,4.5f,17.5f,4.5f,17.5f,20,12,16.2f,6.5f,20);break;
   case LOCK:rect(c,5,10.5f,19,20,2.6f);path.reset();path.moveTo(8,10.5f);path.lineTo(8,8);
    path.cubicTo(8,5.8f,9.8f,4,12,4);path.cubicTo(14.2f,4,16,5.8f,16,8);path.lineTo(16,10.5f);c.drawPath(path,paint);
    line(c,12,14.2f,12,16.4f);break;
   case TOOLBOX:rect(c,3.5f,7.5f,20.5f,19,2.6f);path.reset();path.moveTo(9,7.5f);path.lineTo(9,5.9f);
    path.quadTo(9,4.5f,10.4f,4.5f);path.lineTo(13.6f,4.5f);path.quadTo(15,4.5f,15,5.9f);path.lineTo(15,7.5f);
    c.drawPath(path,paint);line(c,3.5f,12.6f,20.5f,12.6f);line(c,12,11.2f,12,14);break;
   case HOURGLASS:line(c,6.5f,3.5f,17.5f,3.5f);line(c,6.5f,20.5f,17.5f,20.5f);path.reset();path.moveTo(7.6f,3.5f);
    path.lineTo(7.6f,6);path.cubicTo(7.6f,8.6f,9.4f,10.4f,12,12);path.cubicTo(14.6f,10.4f,16.4f,8.6f,16.4f,6);path.lineTo(16.4f,3.5f);
    path.moveTo(7.6f,20.5f);path.lineTo(7.6f,18);path.cubicTo(7.6f,15.4f,9.4f,13.6f,12,12);path.cubicTo(14.6f,13.6f,16.4f,15.4f,16.4f,18);
    path.lineTo(16.4f,20.5f);c.drawPath(path,paint);break;
   case STOPWATCH:circle(c,12,13.5f,7.2f);line(c,10,3.5f,14,3.5f);line(c,12,3.5f,12,6.3f);poly(c,false,12,10,12,13.5f,14.4f,15);
    line(c,18,7.4f,19.4f,6);break;
   case ID_CARD:rect(c,3.5f,5.5f,20.5f,18.5f,2.6f);circle(c,8.8f,10.9f,1.9f);path.reset();path.moveTo(6,15.6f);
    path.cubicTo(6.4f,14.3f,7.5f,13.6f,8.8f,13.6f);path.cubicTo(10.1f,13.6f,11.2f,14.3f,11.6f,15.6f);c.drawPath(path,paint);
    line(c,14.2f,10,17.6f,10);line(c,14.2f,13.6f,16.6f,13.6f);break;
   case MEGAPHONE:path.reset();path.moveTo(4,10.2f);path.lineTo(4,13.8f);path.quadTo(4,15,5.2f,15);path.lineTo(7.2f,15);
    path.lineTo(13.5f,18.6f);path.lineTo(13.5f,5.4f);path.lineTo(7.2f,9);path.lineTo(5.2f,9);path.quadTo(4,9,4,10.2f);path.close();
    c.drawPath(path,paint);path.reset();path.moveTo(16.6f,8.8f);path.cubicTo(17.6f,9.6f,18.2f,10.7f,18.2f,12);
    path.cubicTo(18.2f,13.3f,17.6f,14.4f,16.6f,15.2f);c.drawPath(path,paint);line(c,7.6f,15.2f,8.8f,19.6f);break;
   case PHONE:rect(c,6.5f,3,17.5f,21,2.8f);line(c,10.5f,18,13.5f,18);break;
   case SPARKLE:path.reset();path.moveTo(12,3.5f);path.cubicTo(12.6f,8.4f,14.6f,10.6f,19.5f,11.5f);
    path.cubicTo(14.6f,12.4f,12.6f,14.6f,12,19.5f);path.cubicTo(11.4f,14.6f,9.4f,12.4f,4.5f,11.5f);
    path.cubicTo(9.4f,10.6f,11.4f,8.4f,12,3.5f);path.close();c.drawPath(path,paint);dot(c,18.6f,4.8f,1.1f);break;
   case LAYERS:poly(c,true,12,4,20.5f,8.6f,12,13.2f,3.5f,8.6f);poly(c,false,3.5f,12.4f,12,17,20.5f,12.4f);
    poly(c,false,3.5f,16.2f,12,20.8f,20.5f,16.2f);break;
  }
 }

 private void tray(Canvas c){
  path.reset();path.moveTo(4.5f,15);path.lineTo(4.5f,17.8f);path.quadTo(4.5f,20,6.7f,20);path.lineTo(17.3f,20);
  path.quadTo(19.5f,20,19.5f,17.8f);path.lineTo(19.5f,15);c.drawPath(path,paint);
 }

 private void refresh(Canvas c){
  arc(c,12,12,7.4f,0,300);
  poly(c,false,19.6f,3.8f,19.6f,8.2f,15.2f,8.2f);
 }

 private void pin(Canvas c,boolean solid){
  path.reset();
  path.moveTo(9.4f,4.2f);path.lineTo(14.6f,4.2f);path.lineTo(14.6f,9.6f);path.lineTo(17.6f,13.6f);
  path.lineTo(6.4f,13.6f);path.lineTo(9.4f,9.6f);path.close();
  if(solid){paint.setStyle(Paint.Style.FILL_AND_STROKE);c.drawPath(path,paint);stroke();}
  else c.drawPath(path,paint);
  line(c,12,13.6f,12,20.2f);
 }

 private void palette(Canvas c){
  path.reset();
  path.moveTo(12,3.6f);
  oval.set(3.6f,3.6f,20.4f,20.4f);path.arcTo(oval,270,-180);
  path.cubicTo(13.1f,20.4f,13.7f,19.6f,13.7f,18.7f);path.cubicTo(13.7f,18.2f,13.5f,17.8f,13.2f,17.5f);
  path.cubicTo(12.9f,17.1f,12.7f,16.7f,12.7f,16.2f);path.cubicTo(12.7f,15.3f,13.4f,14.6f,14.3f,14.6f);
  path.lineTo(16.3f,14.6f);path.cubicTo(18.6f,14.6f,20.4f,12.8f,20.4f,10.5f);path.cubicTo(20.4f,6.7f,16.6f,3.6f,12,3.6f);
  path.close();c.drawPath(path,paint);
  dot(c,7.9f,11.6f,1.2f);dot(c,9.6f,7.9f,1.2f);dot(c,13.9f,7.4f,1.2f);dot(c,17,10.2f,1.2f);
 }

 private void checked(Canvas c){
  int layer=c.saveLayer(0,0,24,24,null);
  fill();rect(c,4,4,20,20,4);
  paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
  stroke();paint.setStrokeWidth(2);poly(c,false,7.9f,12.3f,10.8f,15.2f,16.3f,9.2f);
  paint.setXfermode(null);paint.setStrokeWidth(1.8f);
  c.restoreToCount(layer);
 }
}
