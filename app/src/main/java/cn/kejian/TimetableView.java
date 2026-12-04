package cn.kejian;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.SpannableString;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.MotionEvent;
import android.view.View;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

public final class TimetableView extends View {
 public interface Selected { void show(List<ScheduleLogic.Course> courses); }
 public interface EmptySlot { void add(LocalDate date, int period); }

 private final EmptySlot emptySlot;
 private float touchX = -1, touchY = -1;
 private java.util.function.IntConsumer swipe;
 public void setSwipe(java.util.function.IntConsumer s) { swipe = s; }

 private final CoursePalette palette;
 private final ScheduleRepository repo;
 private final ScheduleRepository.Week week;
 private final Selected selected;
 private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
 private final List<RectF> bounds = new ArrayList<>();
 private final List<ScheduleLogic.Course> entries = new ArrayList<>();

 public TimetableView(Context c, ScheduleRepository r, ScheduleRepository.Week w, Selected s, EmptySlot emptySlot) {
  super(c);
  repo = r;
  week = w;
  selected = s;
  this.emptySlot = emptySlot;
  List<String> names = new ArrayList<>();
  for (ScheduleLogic.Course course : r.courses) names.add(course.name);
  palette = new CoursePalette(names);
  setBackground(UiKit.outlined(c, UiKit.SURFACE, 22, UiKit.LINE));
  setClipToOutline(true);
  setOnClickListener(v -> openCourse());
  setContentDescription("周一至周日完整课表，点击课程查看详情，点击空白节次添加课程");
 }

 private float d(float x) { return x * getResources().getDisplayMetrics().density; }
 private float gutter() { return d(UiKit.wide(getContext()) ? 34 : 30); }
 private float head() { return d(42); }

 private void centered(Canvas c, String value, float x, float y, float size, int color, int weight) {
  p.setTextSize(size);
  p.setColor(color);
  p.setTypeface(UiKit.font(weight));
  p.setFontFeatureSettings("tnum");
  Paint.FontMetrics fm = p.getFontMetrics();
  c.drawText(value, x, y - (fm.ascent + fm.descent) / 2f, p);
 }

 @Override protected void onDraw(Canvas c) {
  super.onDraw(c);
  bounds.clear();
  entries.clear();

  float gutter = gutter();
  float head = head();
  float cw = (getWidth() - gutter) / 7f;
  int count = 0;
  for (String start : repo.starts) if (!start.isEmpty()) count++;
  float rh = Math.max(0, getHeight() - head) / Math.max(1, count);
  float[] lines = new float[repo.starts.length + 1];
  lines[0] = head;
  for (int i = 0; i < repo.starts.length; i++) lines[i + 1] = lines[i] + (repo.starts[i].isEmpty() ? 0 : rh);

  LocalDate today = LocalDate.now(ScheduleLogic.ZONE);
  String[] ds = {"一", "二", "三", "四", "五", "六", "日"};

  // Today column subtle full-height wash.
  for (int day = 0; day < 7; day++) {
   LocalDate date = week.start.plusDays(day);
   float x = gutter + day * cw;
   if (date.equals(today)) {
    p.setStyle(Paint.Style.FILL);
    p.setColor(UiKit.alpha(UiKit.BRAND, UiKit.dark ? .05f : .03f));
    c.drawRect(x, head, x + cw, getHeight(), p);
   }
  }

  // Header & gutter hairlines.
  p.setStyle(Paint.Style.STROKE);
  p.setStrokeWidth(d(.6f));
  p.setColor(UiKit.LINE);
  c.drawLine(0, head, getWidth(), head, p);
  c.drawLine(gutter, 0, gutter, getHeight(), p);

  // Day headers.
  p.setStyle(Paint.Style.FILL);
  for (int day = 0; day < 7; day++) {
   LocalDate date = week.start.plusDays(day);
   float x = gutter + day * cw;
   boolean isToday = date.equals(today);
   if (isToday) {
    p.setColor(UiKit.tint(UiKit.BRAND));
    c.drawRoundRect(new RectF(x + d(2.5f), d(4), x + cw - d(2.5f), head - d(4)), d(12), d(12), p);
   }
   p.setTextAlign(Paint.Align.CENTER);
   int titleColor = isToday ? UiKit.accentText() : UiKit.INK_2;
   int subColor = isToday ? UiKit.accentText() : UiKit.MUTED;
   centered(c, "周" + ds[day], x + cw / 2f, head * .34f, Math.min(d(12), cw / 3f), titleColor, isToday ? 700 : 600);
   centered(c, date.getMonthValue() + "/" + date.getDayOfMonth(), x + cw / 2f, head * .72f, Math.min(d(10), cw / 3.2f), subColor, isToday ? 500 : 400);
   p.setTextAlign(Paint.Align.LEFT);
  }

  // Horizontal grid lines and time gutter labels.
  LocalTime prevEnd = null;
  for (int i = 0; i < repo.starts.length; i++) {
   if (repo.starts[i].isEmpty()) continue;
   LocalTime periodStart = LocalTime.parse(repo.starts[i]);
   boolean breakGap = prevEnd != null && Duration.between(prevEnd, periodStart).toMinutes() >= 50;
   if (i > 0) {
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(d(breakGap ? 1f : .6f));
    p.setColor(breakGap ? UiKit.LINE : UiKit.alpha(UiKit.LINE, UiKit.dark ? .65f : .70f));
    c.drawLine(gutter, lines[i], getWidth(), lines[i], p);
   }
   prevEnd = i < repo.ends.length && !repo.ends[i].isEmpty() ? LocalTime.parse(repo.ends[i]) : periodStart;

   p.setStyle(Paint.Style.FILL);
   p.setTextAlign(Paint.Align.CENTER);
   if (rh >= d(22)) {
    centered(c, repo.starts[i], gutter / 2f, lines[i] + d(7.5f), Math.min(d(7.5f), rh * .24f), UiKit.MUTED, 400);
    centered(c, "" + (i + 1), gutter / 2f, lines[i] + rh * .58f, Math.min(d(10.5f), rh * .36f), UiKit.INK_2, 600);
   } else if (rh >= d(12)) {
    centered(c, "" + (i + 1), gutter / 2f, lines[i] + rh / 2f, Math.min(d(9.5f), rh * .45f), UiKit.INK_2, 600);
   } else if (rh >= d(9)) {
    centered(c, "" + (i + 1), gutter / 2f, lines[i] + rh / 2f, d(8), UiKit.INK_2, 600);
   }
   p.setTextAlign(Paint.Align.LEFT);
  }

  // Course blocks.
  float blockInset = d(UiKit.wide(getContext()) ? 2 : 1.5f);
  float blockRadius = d(UiKit.wide(getContext()) ? 12 : 10);
  float stripWidth = d(2.5f);
  for (int day = 0; day < 7; day++) {
   List<ScheduleLogic.Course> list = ScheduleLogic.onDate(repo.courses, week.start.plusDays(day));
   for (ScheduleLogic.Course course : list) {
    List<ScheduleLogic.Course> overlaps = new ArrayList<>();
    for (ScheduleLogic.Course other : list) {
     if (course.start().isBefore(other.end()) && other.start().isBefore(course.end())) overlaps.add(other);
    }
    int lane = overlaps.indexOf(course), lanes = Math.max(1, overlaps.size());
    float x = gutter + day * cw + lane * cw / lanes;
    RectF r = new RectF(x + blockInset, lines[course.first - 1] + blockInset,
     x + cw / lanes - blockInset, lines[course.last] - blockInset);

    int color = palette.color(course.name);
    int fill = UiKit.dark ? UiKit.blend(UiKit.SURFACE, color, .26f) : UiKit.tint(color);
    p.setStyle(Paint.Style.FILL);
    p.setColor(fill);
    c.drawRoundRect(r, blockRadius, blockRadius, p);

    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(d(.8f));
    p.setColor(UiKit.alpha(color, UiKit.dark ? .35f : .22f));
    c.drawRoundRect(r, blockRadius, blockRadius, p);

    p.setStyle(Paint.Style.FILL);
    p.setColor(color);
    float stripPadY = Math.min(d(6), r.height() * .18f);
    c.drawRoundRect(new RectF(r.left, r.top + stripPadY, r.left + stripWidth, r.bottom - stripPadY), d(1.5f), d(1.5f), p);

    bounds.add(r);
    entries.add(course);
    drawCourseText(c, r, course, color);
   }
  }

  // Current-time indicator line across today's column.
  if (!today.isBefore(week.start) && !today.isAfter(week.end)) {
   int todayIndex = (int) ChronoUnit.DAYS.between(week.start, today);
   float timeY = currentTimeY(lines, rh);
   if (timeY >= head && timeY <= getHeight()) {
    float tx = gutter + todayIndex * cw;
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(d(1.5f));
    p.setColor(UiKit.BRAND);
    c.drawLine(tx + d(2), timeY, tx + cw - d(2), timeY, p);
    p.setStyle(Paint.Style.FILL);
    c.drawCircle(tx + d(3), timeY, d(3), p);
   }
  }
 }

 private float currentTimeY(float[] lines, float rh) {
  LocalTime now = LocalTime.now(ScheduleLogic.ZONE);
  int firstIdx = -1, lastIdx = -1;
  for (int i = 0; i < repo.starts.length; i++) {
   if (repo.starts[i].isEmpty() || i >= repo.ends.length || repo.ends[i].isEmpty()) continue;
   if (firstIdx < 0) firstIdx = i;
   lastIdx = i;
  }
  if (firstIdx < 0) return -1;
  if (now.isBefore(LocalTime.parse(repo.starts[firstIdx])) || now.isAfter(LocalTime.parse(repo.ends[lastIdx]))) return -1;
  for (int i = 0; i < repo.starts.length; i++) {
   if (repo.starts[i].isEmpty() || i >= repo.ends.length || repo.ends[i].isEmpty()) continue;
   LocalTime s = LocalTime.parse(repo.starts[i]);
   LocalTime e = LocalTime.parse(repo.ends[i]);
   if (!now.isAfter(s)) return lines[i];
   if (!now.isAfter(e)) {
    long total = Math.max(1, Duration.between(s, e).toSeconds());
    float frac = (float) Duration.between(s, now).toSeconds() / total;
    return lines[i] + rh * frac;
   }
  }
  return -1;
 }

 private void drawCourseText(Canvas canvas, RectF rect, ScheduleLogic.Course course, int color) {
  if (rect.width() < d(7) || rect.height() < d(8)) return;
  float leftPad = d(5.5f);
  float rightPad = d(3f);
  int width = Math.max(1, (int) (rect.width() - leftPad - rightPad));
  float height = rect.height() - d(4);
  String title = course.name.trim();
  String value = title + (course.room.isEmpty() ? "" : "\n" + course.room);
  int ink = UiKit.deep(color);
  SpannableString styled = new SpannableString(value);
  if (!course.room.isEmpty()) {
   styled.setSpan(new RelativeSizeSpan(.86f), title.length(), value.length(), 33);
   styled.setSpan(new ForegroundColorSpan(UiKit.alpha(ink, .78f)), title.length(), value.length(), 33);
  }
  TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
  paint.setColor(ink);
  paint.setTypeface(UiKit.font(600));
  float preferred = Math.min(d(14), Math.max(d(8), width / 3.7f));
  StaticLayout layout = null;
  for (float size = preferred; size >= d(7); size -= d(.5f)) {
   paint.setTextSize(size);
   StaticLayout candidate = layout(styled, paint, width, Integer.MAX_VALUE);
   if (candidate.getHeight() <= height) {
    layout = candidate;
    break;
   }
  }
  if (layout == null) {
   paint.setTextSize(d(7));
   int max = Math.max(1, (int) (height / paint.getFontSpacing()));
   layout = layout(title, paint, width, max);
  }
  canvas.save();
  canvas.clipRect(rect);
  canvas.translate(rect.left + leftPad, rect.centerY() - layout.getHeight() / 2f);
  layout.draw(canvas);
  canvas.restore();
 }

 private StaticLayout layout(CharSequence value, TextPaint paint, int width, int maxLines) {
  return StaticLayout.Builder.obtain(value, 0, value.length(), paint, width)
   .setAlignment(android.text.Layout.Alignment.ALIGN_CENTER).setIncludePad(false)
   .setMaxLines(maxLines).setEllipsize(TextUtils.TruncateAt.END).build();
 }

 @Override public boolean onTouchEvent(MotionEvent event) {
  if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
   touchX = event.getX();
   touchY = event.getY();
  }
  return super.onTouchEvent(event);
 }

 private void openCourse() {
  List<ScheduleLogic.Course> hit = new ArrayList<>();
  for (int i = 0; i < bounds.size(); i++) {
   if (bounds.get(i).contains(touchX, touchY)) hit.add(entries.get(i));
  }
  if (!hit.isEmpty()) {
   selected.show(hit);
   return;
  }
  float gutter = gutter(), head = head(), width = getWidth() - gutter;
  if (width <= 0 || touchX < gutter || touchX >= getWidth() || touchY < head || touchY >= getHeight()) return;
  int count = 0;
  for (String start : repo.starts) if (!start.isEmpty()) count++;
  if (count == 0) return;
  int day = Math.min(6, (int) ((touchX - gutter) / (width / 7f)));
  int row = Math.min(count - 1, (int) ((touchY - head) / ((getHeight() - head) / count)));
  for (int i = 0; i < repo.starts.length; i++) {
   if (repo.starts[i].isEmpty() || row-- != 0) continue;
   int period = i + 1;
   LocalDate date = week.start.plusDays(day);
   // The insets around a drawn course are still part of its occupied slot.
   for (ScheduleLogic.Course course : entries) {
    if (course.date.equals(date) && course.first <= period && period <= course.last) return;
   }
   emptySlot.add(date, period);
   return;
  }
 }
}
