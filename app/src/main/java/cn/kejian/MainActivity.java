package cn.kejian;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.*;
import android.os.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class MainActivity extends Activity {
 private boolean preview = false, settings = false, notes = false;
 private CoursePalette palette;
 private ScheduleRepository repo;
 private LinearLayout root, content;
 private View idleVisual;
 private ImageView heroBadge;
 private TextView summary, heroName, heroStatus;
 private ProgressBar progress;
 private WeekPager weekPager;
 private float dockFrom = -1;
 private boolean weekly = false;
 private int weekIndex = 0;
 private final Handler timer = new Handler(Looper.getMainLooper());
 private String signature = "";
 private long lastWeekRefreshMinute = Long.MIN_VALUE;
 private int ink = UiKit.INK, muted = UiKit.MUTED, accent = UiKit.accentText();
 private final Runnable tick = new Runnable() {
  public void run() {
   if (weekly && weekPager != null) {
    long minute = System.currentTimeMillis() / 60_000L;
    if (minute != lastWeekRefreshMinute) {
     lastWeekRefreshMinute = minute;
     weekPager.refreshCurrentTime();
    }
   } else if (!weekly && !settings && !notes) {
    String s = currentSignature();
    if (!s.equals(signature)) render();
    else updateHero();
   }
   timer.postDelayed(this, 1000);
  }
 };

 private LocalDateTime now() { return LocalDateTime.now(ScheduleLogic.ZONE); }
 private int dp(float x) { return UiKit.dp(this, x); }
 private GradientDrawable bg(int color, int radius) { return UiKit.shape(this, color, radius); }
 private TextView text(String s, int size, int color) { return UiKit.label(this, s, size, color); }
 private Button button(String title, Runnable action) {
  return UiKit.action(this, title.replace("● ", ""), title.contains("●"), action);
 }
 private LinearLayout column() { return UiKit.col(this); }

 @Override public void onCreate(Bundle state) {
  super.onCreate(state);
  if (state != null) {
   weekly = state.getBoolean("weekly");
   settings = state.getBoolean("settings");
   notes = state.getBoolean("notes");
   weekIndex = state.getInt("weekIndex");
  }
  if (LiveCourseNotification.ACTION.equals(getIntent().getAction())) weekly = settings = notes = false;
  loadRepo();
  if (state == null) findCurrentWeek();
  render();
 }

 private void loadRepo() {
  repo = new ScheduleRepository(this);
  preview = repo.raw == null;
  if (preview) try { repo = ScheduleRepository.parse(LocalTables.blank(School.current(this))); } catch (Exception ignored) {}
 }

 private void findCurrentWeek() {
  LocalDate d = now().toLocalDate();
  for (int i = 0; i < repo.weeks.size(); i++) {
   ScheduleRepository.Week w = repo.weeks.get(i);
   if (!d.isBefore(w.start) && !d.isAfter(w.end)) { weekIndex = i; return; }
  }
  weekIndex = 0;
 }

 @Override protected void onNewIntent(Intent intent) {
  super.onNewIntent(intent);
  if (LiveCourseNotification.ACTION.equals(intent.getAction())) switchTab(0, -1);
 }

 @Override protected void onResume() {
  super.onResume();
  String oldStart = repo.weeks.isEmpty() ? "" : repo.weeks.get(0).start.toString();
  loadRepo();
  Reminders.schedule(this);
  String newStart = repo.weeks.isEmpty() ? "" : repo.weeks.get(0).start.toString();
  if (!oldStart.equals(newStart)) findCurrentWeek();
  render();
  timer.removeCallbacks(tick);
  timer.post(tick);
  updateResumed = true;
  checkAppUpdate(false);
 }

 @Override protected void onPause() {
  updateResumed = false;
  timer.removeCallbacks(tick);
  if (content != null) content.animate().cancel();
  super.onPause();
 }

 @Override protected void onSaveInstanceState(Bundle b) {
  super.onSaveInstanceState(b);
  b.putBoolean("weekly", weekly);
  b.putBoolean("settings", settings);
  b.putBoolean("notes", notes);
  b.putInt("weekIndex", weekIndex);
 }

 private String currentSignature() {
  StringBuilder s = new StringBuilder(now().toLocalDate().toString());
  for (ScheduleLogic.Course c : ScheduleLogic.onDate(repo.courses, now().toLocalDate())) {
   s.append(c.id).append(ScheduleLogic.status(c, now()));
  }
  return s.toString();
 }

 private NotesView currentMemo;
 @Override public void onBackPressed() {
  if (currentMemo == null || !currentMemo.dismissCreateMenu()) super.onBackPressed();
 }

 private void render() {
  currentMemo = null;
  weekPager = null;
  UiKit.apply(this);
  ink = UiKit.INK;
  muted = UiKit.MUTED;
  accent = UiKit.accentText();
  UiKit.systemBars(this);

  List<String> names = new ArrayList<>();
  for (ScheduleLogic.Course c : repo.courses) names.add(c.name);
  palette = new CoursePalette(names);
  signature = currentSignature();

  root = column();
  root.setBackgroundColor(UiKit.BG);
  root.setOnApplyWindowInsetsListener((v, insets) -> {
   v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
   return insets;
  });

  // Top bar.
  boolean wide = UiKit.wide(this), compact = UiKit.compactHeight(this);
  LinearLayout toolbar = UiKit.row(this);
  toolbar.setPadding(dp(wide ? 24 : 20), dp(compact ? 6 : 12), dp(wide ? 20 : 16), dp(compact ? 4 : 8));
  LinearLayout titles = column();
  titles.addView(UiKit.label(this, "课间  ·  " + headerDate(), 12, muted, 500));
  TextView title = UiKit.label(this, settings ? "更多" : (notes ? "备忘" : (weekly ? "课表" : "今日")),
   (weekly && !settings) || compact ? 22 : 28, ink, 700);
  title.setPadding(0, dp(2), 0, 0);
  titles.addView(title);
  toolbar.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));

  int themeMode = getSharedPreferences("appearance", 0).getInt("mode", 0);
  Glyph.Shape themeShape = themeMode == 0 ? Glyph.Shape.AUTO : (UiKit.dark ? Glyph.Shape.MOON : Glyph.Shape.SUN);
  ImageButton theme = UiKit.iconButton(this, themeShape, "切换外观模式", true, this::chooseTheme);
  ImageButton more = UiKit.iconButton(this, Glyph.Shape.MENU, "更多选项", true, this::menu);
  LinearLayout.LayoutParams themeLp = new LinearLayout.LayoutParams(dp(44), dp(44));
  themeLp.setMarginEnd(dp(8));
  toolbar.addView(theme, themeLp);
  toolbar.addView(more, new LinearLayout.LayoutParams(dp(44), dp(44)));
  root.addView(toolbar);

  ScrollView scroll = new ScrollView(this);
  scroll.setFillViewport(true);
  scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
  content = column();
  int side = weekly && !settings ? 8 : 16;
  content.setPadding(dp(side), 0, dp(side), dp(weekly && !settings ? 4 : 20));
  scroll.addView(content);
  if (weekly && !settings) {
   scroll.removeView(content);
   root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
  } else if (notes) {
   FrameLayout overlay = new FrameLayout(this);
   overlay.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
   root.addView(overlay, new LinearLayout.LayoutParams(-1, 0, 1));
  } else {
   root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
  }

  DockView nav = new DockView(this, settings ? 3 : (notes ? 2 : (weekly ? 1 : 0)),
   dockFrom, visibleTabs(), dockPressTime, this::switchDockTab);
  dockFrom = -1;
  dockPressTime = 0;
  LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(
   Math.min(dp(360), getResources().getDisplayMetrics().widthPixels - dp(40)), dp(compact ? 54 : 60));
  int dockPosition = getSharedPreferences("appearance", 0).getInt("dockPosition", 0);
  np.gravity = dockPosition == 2 ? Gravity.LEFT : dockPosition == 3 ? Gravity.RIGHT : Gravity.CENTER_HORIZONTAL;
  np.setMargins(dp(12), dp(compact ? 4 : 6), dp(12), dp(compact ? 6 : 10));
  if (!getSharedPreferences("appearance", 0).getBoolean("dockHidden", false)) {
   if (dockPosition == 1) root.addView(nav, 1, np);
   else root.addView(nav, np);
  }

  setContentView(root);
  summary = null;
  progress = null;
  idleVisual = null;
  heroBadge = null;

  if (settings) {
   renderSettings();
  } else if (notes) {
   NotesView memo = new NotesView(this);
   currentMemo = memo;
   if (wide) {
    LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, -2);
    mp.gravity = Gravity.CENTER_HORIZONTAL;
    content.addView(memo, mp);
   } else {
    content.addView(memo);
   }
   memo.attachCreateMenu((FrameLayout) scroll.getParent());
   content.setPadding(dp(side), 0, dp(side), dp(96));
   content.setOnClickListener(v -> memo.clearSelection());
  } else if (weekly) {
   renderWeek();
  } else {
   renderToday();
  }
 }

 private void showScheduleInfo() {
  LinearLayout body = UiKit.group(this);
  addScheduleMetadataRows(body);
  UiKit.sheet(this, "课表信息", body).show();
 }

 private void addScheduleMetadataRows(LinearLayout group) {
  String term = repo.raw.optString("termLabel", "");
  group.addView(UiKit.row(this, Glyph.Shape.CALENDAR, UiKit.BRAND, "当前学期",
   term.isEmpty() ? "暂无学期信息" : term, null, null));
  group.addView(UiKit.divider(this));
  String saved = preview || repo.updated <= 0 ? "暂无保存记录"
   : Instant.ofEpochMilli(repo.updated).atZone(ScheduleLogic.ZONE)
      .format(DateTimeFormatter.ofPattern("MM-dd HH:mm"));
  group.addView(UiKit.row(this, Glyph.Shape.CLOCK, 0xff408d86, "本地保存", saved, null, null));
  if (!preview && !repo.complete()) {
   group.addView(UiKit.divider(this));
   group.addView(UiKit.row(this, Glyph.Shape.INFO, 0xffb78335, "同步状态", "部分周未获取", null, null));
  }
  if (!preview && !repo.raw.optString("termEnd", "").isEmpty()
      && now().toLocalDate().isAfter(repo.weeks.get(repo.weeks.size() - 1).end)) {
   group.addView(UiKit.divider(this));
   group.addView(UiKit.row(this, Glyph.Shape.REFRESH, UiKit.DANGER, "学期提示",
    "显示的是旧学期课表，请联网导入当前学期。", null, this::importCourses));
  }
 }

 private void addScheduleMetadata(LinearLayout parent) {
  LinearLayout group = UiKit.group(this);
  LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
  lp.topMargin = dp(16);
  addScheduleMetadataRows(group);
  parent.addView(group, lp);
 }

 private String headerDate() {
  LocalDate date = now().toLocalDate();
  String label = date.format(DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA));
  if (!preview) {
   for (ScheduleRepository.Week week : repo.weeks) {
    if (!date.isBefore(week.start) && !date.isAfter(week.end)) return label + " · 第" + week.number + "周";
   }
  }
  return label;
 }

 private LinearLayout capped(int orientation, int maxDp) {
  LinearLayout box = new LinearLayout(this) {
   @Override protected void onMeasure(int widthSpec, int heightSpec) {
    int max = dp(maxDp);
    if (MeasureSpec.getMode(widthSpec) != MeasureSpec.UNSPECIFIED && MeasureSpec.getSize(widthSpec) > max) {
     widthSpec = MeasureSpec.makeMeasureSpec(max, MeasureSpec.getMode(widthSpec));
    }
    super.onMeasure(widthSpec, heightSpec);
   }
  };
  box.setOrientation(orientation);
  return box;
 }

 private void renderToday() {
  LocalDate day = now().toLocalDate();
  boolean twoPane = UiKit.twoPane(this), wide = UiKit.wide(this);
  LinearLayout leftCol = content;
  LinearLayout rightCol = content;
  if (twoPane) {
   LinearLayout split = capped(LinearLayout.HORIZONTAL, 1040);
   split.setGravity(Gravity.TOP);
   LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
   sp.gravity = Gravity.CENTER_HORIZONTAL;
   content.addView(split, sp);
   leftCol = column();
   rightCol = column();
   LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, .44f);
   lp.setMarginEnd(dp(24));
   split.addView(leftCol, lp);
   split.addView(rightCol, new LinearLayout.LayoutParams(0, -2, .56f));
  } else if (wide) {
   LinearLayout frame = capped(LinearLayout.VERTICAL, 640);
   LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, -2);
   fp.gravity = Gravity.CENTER_HORIZONTAL;
   content.addView(frame, fp);
   leftCol = frame;
   rightCol = frame;
  }

  // Hero card.
  LinearLayout hero = column();
  int heroPad = wide && !twoPane ? dp(22) : dp(18);
  hero.setPadding(heroPad, heroPad, heroPad, heroPad);
  hero.setBackground(UiKit.outlined(this, UiKit.SURFACE, 26, UiKit.LINE));
  LinearLayout heading = UiKit.row(this);
  heroName = UiKit.label(this, "", 22, ink, 700);
  heroName.setMaxLines(2);
  heroName.setEllipsize(TextUtils.TruncateAt.END);
  heroStatus = UiKit.pill(this, "", accent, UiKit.tint(UiKit.BRAND));
  LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(0, -2, 1);
  nameLp.setMarginEnd(dp(10));
  heading.addView(heroName, nameLp);
  heading.addView(heroStatus);
  hero.addView(heading);

  progress = new ProgressCircle(this);
  int ringSize = dp(wide && !twoPane ? 160 : 148);
  LinearLayout.LayoutParams ring = new LinearLayout.LayoutParams(ringSize, ringSize);
  ring.gravity = Gravity.CENTER;
  ring.topMargin = dp(14);
  ring.bottomMargin = dp(12);
  hero.addView(progress, ring);

  idleVisual = new IdleVisual(this);
  idleVisual.setVisibility(View.GONE);
  LinearLayout.LayoutParams idleSize = new LinearLayout.LayoutParams(dp(96), dp(96));
  idleSize.gravity = Gravity.CENTER;
  idleSize.topMargin = dp(14);
  idleSize.bottomMargin = dp(12);
  hero.addView(idleVisual, idleSize);

  heroBadge = new ImageView(this);
  heroBadge.setScaleType(ImageView.ScaleType.CENTER);
  heroBadge.setVisibility(View.GONE);
  LinearLayout.LayoutParams badgeSize = new LinearLayout.LayoutParams(dp(56), dp(56));
  badgeSize.gravity = Gravity.CENTER;
  badgeSize.topMargin = dp(14);
  badgeSize.bottomMargin = dp(12);
  hero.addView(heroBadge, badgeSize);

  summary = UiKit.label(this, "", 14, muted, 400);
  summary.setLineSpacing(0, 1.25f);
  hero.addView(summary);
  leftCol.addView(hero);
  updateHero();

  List<ScheduleLogic.Course> today = ScheduleLogic.onDate(repo.courses, day);
  List<ScheduleLogic.Course> conflict = ScheduleLogic.conflicts(today);
  if (!conflict.isEmpty() && today.stream().anyMatch(c -> c.end().isAfter(now()))) {
   LinearLayout banner = UiKit.row(this);
   banner.setPadding(dp(14), dp(12), dp(14), dp(12));
   banner.setBackground(UiKit.outlined(this, UiKit.alpha(UiKit.DANGER, UiKit.dark ? .16f : .09f), 18, UiKit.alpha(UiKit.DANGER, .30f)));
   ImageView warn = UiKit.glyph(this, Glyph.Shape.INFO, UiKit.DANGER, 20);
   LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(dp(20), dp(20));
   wp.setMarginEnd(dp(10));
   banner.addView(warn, wp);
   banner.addView(UiKit.label(this, "有时间重叠的课程，请核对安排", 14, UiKit.DANGER, 600),
    new LinearLayout.LayoutParams(0, -2, 1));
   LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
   bp.topMargin = dp(12);
   leftCol.addView(banner, bp);
  }

  if (preview) {
   LinearLayout hint = UiKit.card(this);
   LinearLayout top = UiKit.row(this);
   ImageView sparkle = UiKit.glyph(this, Glyph.Shape.SPARKLE, accent, 20);
   sparkle.setBackground(bg(UiKit.tint(UiKit.BRAND), 12));
   sparkle.setScaleType(ImageView.ScaleType.CENTER);
   LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(dp(38), dp(38));
   sp.setMarginEnd(dp(12));
   top.addView(sparkle, sp);
   LinearLayout copy = column();
   copy.addView(UiKit.label(this, "连接课表，或先添加本地课程预览", 15, ink, 600));
   copy.addView(UiKit.label(this, "导入后可自动追踪课程进度与提醒", 12.5f, muted, 400));
   top.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
   hint.addView(top);

   LinearLayout actions = UiKit.row(this);
   LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, -2);
   ap.topMargin = dp(14);
   Button connect = UiKit.primary(this, "连接校园课表", this::importCourses);
   LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(46), 1);
   cp.setMarginEnd(dp(10));
   actions.addView(connect, cp);
   actions.addView(UiKit.tonal(this, "添加课程", () -> editCourse(null)),
    new LinearLayout.LayoutParams(0, dp(46), 1));
   hint.addView(actions, ap);

   LinearLayout.LayoutParams hintLayout = new LinearLayout.LayoutParams(-1, -2);
   hintLayout.topMargin = dp(12);
   leftCol.addView(hint, hintLayout);
  }

  LocalDateTime instant = now();
  boolean inClass = today.stream().anyMatch(c -> !c.start().isAfter(instant) && c.end().isAfter(instant));
  ScheduleLogic.Course featured = inClass ? null : ScheduleLogic.next(today, instant);
  ScheduleLogic.Course previous = null;
  List<ScheduleLogic.Course> visibleToday = ScheduleLogic.visibleToday(today, instant);
  for (ScheduleLogic.Course course : visibleToday) {
   if (previous != null && previous.start().toLocalTime().isBefore(LocalTime.NOON)
       && !course.start().toLocalTime().isBefore(LocalTime.NOON)) {
    LinearLayout split = UiKit.row(this);
    split.setPadding(dp(4), dp(14), dp(4), dp(2));
    split.addView(UiKit.label(this, "下午", 11.5f, muted, 500));
    View divider = new View(this);
    divider.setBackgroundColor(UiKit.LINE);
    LinearLayout.LayoutParams line = new LinearLayout.LayoutParams(0, Math.max(1, dp(1)), 1);
    line.setMarginStart(dp(10));
    split.addView(divider, line);
    rightCol.addView(split);
   }
   addCourse(rightCol, course, instant, course == featured, true);
   previous = course;
  }

  if (repo.known(day) && !today.isEmpty() && today.stream().noneMatch(c -> c.end().isAfter(now()))) {
   TextView empty = UiKit.label(this, "今天的课程已结束，放松一下吧。", 14, muted, 500);
   empty.setGravity(Gravity.CENTER);
   empty.setPadding(0, dp(36), 0, dp(24));
   rightCol.addView(empty);
  } else if (twoPane && visibleToday.isEmpty()) {
   LinearLayout card = UiKit.card(this);
   card.addView(UiKit.empty(this, repo.known(day) ? Glyph.Shape.SPARKLE : Glyph.Shape.CALENDAR,
    repo.known(day) ? "今日暂无课程" : "尚未导入课表",
    repo.known(day) ? "留出一点时间整理备忘或休息一下" : "连接校园课表后，这里会显示今日时间轴"));
   rightCol.addView(card);
  }
 }

 private String remaining(LocalDateTime target) {
  long seconds = Math.max(0, java.time.Duration.between(now(), target).getSeconds());
  return (seconds / 3600 > 0 ? seconds / 3600 + "小时" : "")
   + (seconds % 3600 / 60) + "分" + (seconds >= 3600 ? "" : (seconds % 60) + "秒");
 }

 private enum HeroMode { COURSE, IDLE, UNKNOWN, CONFLICT }

 private void setHero(String name, String state, String info, int percent, HeroMode mode, int highlight, Runnable onTap) {
  heroName.setText(CourseText.display(name));
  heroStatus.setText(state);
  heroStatus.setVisibility(state.isEmpty() ? View.GONE : View.VISIBLE);
  if (mode == HeroMode.CONFLICT) {
   heroStatus.setTextColor(UiKit.DANGER);
   heroStatus.setBackground(bg(UiKit.alpha(UiKit.DANGER, .14f), 12));
  } else if (mode == HeroMode.COURSE) {
   int badgeText = todayShows(TodayDisplay.ACCENT) ? accent : UiKit.deep(highlight);
   heroStatus.setTextColor(badgeText);
   heroStatus.setBackground(bg(UiKit.tint(highlight), 12));
  } else {
   heroStatus.setTextColor(accent);
   heroStatus.setBackground(bg(UiKit.tint(UiKit.BRAND), 12));
  }

  ((ProgressCircle) progress).setAccent(highlight);
  progress.setVisibility(percent < 0 ? View.GONE : View.VISIBLE);
  ((ProgressCircle) progress).setCountdown(null);
  if (percent >= 0) progress.setProgress(percent);

  idleVisual.setVisibility(mode == HeroMode.IDLE && percent < 0 ? View.VISIBLE : View.GONE);
  if (mode == HeroMode.UNKNOWN) {
   heroBadge.setVisibility(View.VISIBLE);
   heroBadge.setImageDrawable(new Glyph(this, Glyph.Shape.REFRESH, accent, 26));
   heroBadge.setBackground(bg(UiKit.tint(UiKit.BRAND), 28));
  } else if (mode == HeroMode.CONFLICT) {
   heroBadge.setVisibility(View.VISIBLE);
   heroBadge.setImageDrawable(new Glyph(this, Glyph.Shape.INFO, UiKit.DANGER, 26));
   heroBadge.setBackground(bg(UiKit.alpha(UiKit.DANGER, .14f), 28));
  } else {
   heroBadge.setVisibility(View.GONE);
  }

  LinearLayout hero = (LinearLayout) summary.getParent();
  hero.setOnClickListener(onTap == null ? null : v -> onTap.run());
  hero.setClickable(onTap != null);

  if (mode == HeroMode.CONFLICT) {
   hero.setBackground(UiKit.outlined(this, UiKit.alpha(UiKit.DANGER, UiKit.dark ? .14f : .08f), 26, UiKit.alpha(UiKit.DANGER, .32f)));
  } else if (mode == HeroMode.UNKNOWN) {
   hero.setBackground(UiKit.outlined(this, UiKit.SURFACE, 26, UiKit.LINE));
  } else if (mode == HeroMode.IDLE) {
   GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
    new int[]{UiKit.tint(UiKit.BRAND), UiKit.SURFACE});
   g.setCornerRadius(dp(26));
   g.setStroke(dp(1), UiKit.LINE);
   hero.setBackground(g);
  } else {
   GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
    new int[]{UiKit.alpha(UiKit.tint(highlight), UiKit.dark ? .55f : .72f), UiKit.SURFACE});
   g.setCornerRadius(dp(26));
   g.setStroke(dp(1), UiKit.alpha(highlight, UiKit.dark ? .28f : .16f));
   hero.setBackground(g);
  }

  heroName.setTextColor(ink);
  summary.setTextColor(muted);
  summary.setText(info);
  summary.setVisibility(info.isEmpty() ? View.GONE : View.VISIBLE);
 }

 private void showIdleDetails() {
  LocalDateTime time = now();
  ScheduleLogic.Course next = repo.courses.stream().filter(course -> course.start().isAfter(time))
   .min(Comparator.comparing(ScheduleLogic.Course::start)).orElse(null);
  LinearLayout details = UiKit.group(this);
  if (next == null) {
   details.addView(UiKit.empty(this, Glyph.Shape.CALENDAR, "暂无后续课程", "已保存的课表里暂无后续课程。"));
  } else {
   details.addView(UiKit.row(this, Glyph.Shape.SPARKLE, palette.color(next.name),
    "下一门 · " + CourseText.display(next.name),
    next.date + "  " + next.time() + (room(next).isEmpty() ? "" : " · " + room(next)), null, null));
  }
  UiKit.prompt(this, "休息一下", details, "查看课表", () -> switchTab(1, -1), null, null).show();
 }

 private void updateHero() {
  if (summary == null) return;
  LocalDate day = now().toLocalDate();
  if (!repo.known(day)) {
   setHero("课表尚未获取", "待同步", "点击这里更新课表，或确认当天所在周是否无课", -1,
    HeroMode.UNKNOWN, UiKit.BRAND, this::importCourses);
   return;
  }
  List<ScheduleLogic.Course> today = ScheduleLogic.onDate(repo.courses, day);
  List<ScheduleLogic.Course> active = new ArrayList<>();
  for (ScheduleLogic.Course c : today) {
   if (!now().isBefore(c.start()) && now().isBefore(c.end())) active.add(c);
  }
  if (active.size() > 1) {
   setHero("课程时间冲突", "请核对",
    String.join(" / ", active.stream().map(c -> c.name).toArray(String[]::new)),
    -1, HeroMode.CONFLICT, UiKit.DANGER, null);
   return;
  }
  LocalDateTime time = now();
  ScheduleLogic.Course next = ScheduleLogic.next(today, time);
  if (active.size() == 1) {
   setCourseHero(active.get(0), time, next, false);
   return;
  }
  if (next != null) {
   setCourseHero(next, time, ScheduleLogic.next(today, next.start()), true);
  } else {
   setHero(today.isEmpty() ? "空闲" : "今日课程已结束",
    today.isEmpty() ? "享受当下" : "",
    today.isEmpty() ? "给自己留一点自由的时间。" : "今天辛苦了",
    -1, HeroMode.IDLE, UiKit.BRAND, this::showIdleDetails);
  }
 }

 private String room(ScheduleLogic.Course c) { return c.room == null || c.room.trim().isEmpty() ? "" : c.room; }
 private boolean todayShows(TodayDisplay field) { return field.enabled(TodayDisplay.preferences(this)); }

 private String todayCourseInfo(ScheduleLogic.Course course) {
  List<String> locationAndTime = new ArrayList<>();
  if (todayShows(TodayDisplay.TIME)) locationAndTime.add(course.time());
  if (todayShows(TodayDisplay.ROOM) && !room(course).isEmpty()) locationAndTime.add(room(course));
  String detail = String.join(" · ", locationAndTime);
  if (todayShows(TodayDisplay.TEACHER) && !course.teacher.isEmpty()) {
   detail = detail.isEmpty() ? course.teacher : detail + "\n" + course.teacher;
  }
  return detail;
 }

 private String nextCourseInfo(ScheduleLogic.Course next) {
  if (!todayShows(TodayDisplay.NEXT)) return "";
  if (next == null) return "今日无后续课程";
  String detail = "下一门：" + next.name;
  if (todayShows(TodayDisplay.TIME)) detail += " · " + next.start().toLocalTime();
  if (todayShows(TodayDisplay.ROOM) && !room(next).isEmpty()) detail += " · " + room(next);
  return detail;
 }

 private String joinTodayInfo(String... lines) {
  return String.join("\n", Arrays.stream(lines).filter(line -> !line.isEmpty()).toArray(String[]::new));
 }

 private void setCourseHero(ScheduleLogic.Course course, LocalDateTime time, ScheduleLogic.Course next, boolean featured) {
  boolean upcoming = time.isBefore(course.start());
  String state = upcoming ? "即将上课" : ScheduleLogic.status(course, time);
  boolean resting = "课间休息".equals(state);
  String countdown = "";
  if (todayShows(TodayDisplay.COUNTDOWN)) {
   if (upcoming) countdown = "距上课 " + remaining(course.start());
   else if (resting) countdown = "距恢复上课 " + remaining(ScheduleLogic.resume(course, time));
   else countdown = "距课程结束 " + remaining(course.end());
  }
  boolean showRing = todayShows(TodayDisplay.PROGRESS) && (!upcoming || todayShows(TodayDisplay.COUNTDOWN));
  int percent = showRing ? (upcoming ? 0 : ScheduleLogic.progress(course, time)) : -1;
  String detail = joinTodayInfo(todayCourseInfo(course), upcoming && showRing ? "" : countdown, nextCourseInfo(next));
  int highlight = todayShows(TodayDisplay.ACCENT) ? UiKit.BRAND : palette.color(course.name);
  setHero(course.name, todayShows(TodayDisplay.STATUS) ? state : "", detail, percent,
   HeroMode.COURSE, highlight, featured ? () -> editCourse(course) : () -> showCourses(Collections.singletonList(course), false));
  if (upcoming && showRing) ((ProgressCircle) progress).setCountdown(remaining(course.start()));
 }

 private void addCourse(LinearLayout parent, ScheduleLogic.Course c, LocalDateTime time, boolean upcoming, boolean interactive) {
  boolean ended = !c.end().isAfter(time);
  boolean active = !ended && !c.start().isAfter(time);
  boolean highlighted = active || upcoming;
  int courseColor = palette.color(c.name);
  int highlight = todayShows(TodayDisplay.ACCENT) ? UiKit.BRAND : courseColor;
  int highlightInk = todayShows(TodayDisplay.ACCENT) ? accent : UiKit.deep(courseColor);
  boolean showDetails = !ended || todayShows(TodayDisplay.COMPLETED_DETAILS);

  LinearLayout row = UiKit.row(this);
  View dot = new View(this) {
   private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
   @Override protected void onDraw(Canvas canvas) {
    float x = getWidth() / 2f, y = getHeight() / 2f;
    paint.setColor(highlighted ? UiKit.tint(highlight) : UiKit.LINE);
    paint.setStrokeWidth(dp(2));
    canvas.drawLine(x, 0, x, getHeight(), paint);
    if (highlighted) canvas.drawCircle(x, y, dp(9), paint);
    paint.setColor(highlighted ? highlightInk : ended ? UiKit.alpha(muted, .65f) : courseColor);
    canvas.drawCircle(x, y, dp(ended ? 4 : 5), paint);
   }
  };
  row.addView(dot, new LinearLayout.LayoutParams(dp(26), -1));

  LinearLayout card = column();
  card.setPadding(dp(ended ? 14 : 16), dp(ended ? 10 : 14), dp(ended ? 14 : 16), dp(ended ? 10 : 14));
  GradientDrawable surface;
  if (highlighted) {
   surface = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
    new int[]{UiKit.tint(highlight), UiKit.SURFACE});
   surface.setCornerRadius(dp(20));
   surface.setStroke(dp(1), UiKit.alpha(highlight, UiKit.dark ? .35f : .22f));
  } else {
   surface = UiKit.outlined(this, UiKit.SURFACE, 20, UiKit.LINE);
  }
  card.setBackground(interactive
   ? new RippleDrawable(ColorStateList.valueOf(UiKit.rippleColor()), surface, UiKit.shape(this, 0xffffffff, 20))
   : surface);
  if (interactive) UiKit.pressable(card, .985f);

  LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
  lp.topMargin = dp(10);
  parent.addView(row, lp);
  row.addView(card, new LinearLayout.LayoutParams(0, -2, 1));

  if (highlighted && todayShows(TodayDisplay.STATUS)) {
   LinearLayout statusRow = UiKit.row(this);
   statusRow.setPadding(0, 0, 0, dp(6));
   View pulse = new View(this);
   pulse.setBackground(bg(highlightInk, 4));
   LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(dp(7), dp(7));
   pp.setMarginEnd(dp(6));
   statusRow.addView(pulse, pp);
   statusRow.addView(UiKit.label(this, upcoming ? "即将上课" : ScheduleLogic.status(c, time), 12, highlightInk, 700));
   card.addView(statusRow);
  }

  LinearLayout titleRow = UiKit.row(this);
  if (!highlighted && !ended) {
   View bar = new View(this);
   bar.setBackground(bg(courseColor, 2));
   LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(dp(3.5f), dp(18));
   barLp.setMarginEnd(dp(10));
   titleRow.addView(bar, barLp);
  }
  TextView name = UiKit.label(this, CourseText.display(c.name), ended ? 15 : (highlighted ? 18 : 17),
   ended ? UiKit.INK_2 : ink, ended ? 500 : (highlighted ? 700 : 600));
  name.setMaxLines(3);
  name.setEllipsize(TextUtils.TruncateAt.END);
  LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(0, -2, 1);
  np.setMarginEnd(dp(8));
  titleRow.addView(name, np);

  if (showDetails && todayShows(TodayDisplay.ROOM) && !room(c).isEmpty()) {
   LinearLayout roomPill = UiKit.row(this);
   roomPill.setPadding(dp(8), dp(4), dp(8), dp(4));
   int badgeColor = highlighted ? highlightInk : UiKit.deep(courseColor);
   roomPill.setBackground(bg(UiKit.tint(highlighted ? highlight : courseColor), 10));
   ImageView pin = UiKit.glyph(this, Glyph.Shape.LOCATION, badgeColor, 13);
   LinearLayout.LayoutParams pinLp = new LinearLayout.LayoutParams(dp(13), dp(13));
   pinLp.setMarginEnd(dp(4));
   roomPill.addView(pin, pinLp);
   roomPill.addView(UiKit.label(this, room(c), 12, badgeColor, 600));
   titleRow.addView(roomPill);
  } else if (ended && todayShows(TodayDisplay.STATUS) && !showDetails) {
   titleRow.addView(UiKit.label(this, "已上完", 12, muted, 500));
  }
  card.addView(titleRow);

  if (ended) {
   card.setAlpha(.68f);
   if (todayShows(TodayDisplay.STATUS) && showDetails) {
    TextView done = UiKit.label(this, "已上完", 12, muted, 500);
    done.setPadding(0, dp(4), 0, 0);
    card.addView(done);
   }
  }

  if (showDetails && (todayShows(TodayDisplay.TIME) || (todayShows(TodayDisplay.TEACHER) && !c.teacher.isEmpty()))) {
   LinearLayout meta = UiKit.row(this);
   meta.setPadding(!highlighted && !ended ? dp(13.5f) : 0, dp(6), 0, 0);
   if (todayShows(TodayDisplay.TIME)) {
    ImageView clock = UiKit.glyph(this, Glyph.Shape.CLOCK, muted, 13);
    LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(dp(13), dp(13));
    cp.setMarginEnd(dp(4));
    meta.addView(clock, cp);
    TextView timeView = UiKit.label(this, c.time(), 12.5f, muted, 400);
    timeView.setPadding(0, 0, dp(10), 0);
    meta.addView(timeView);
   }
   if (todayShows(TodayDisplay.TEACHER) && !c.teacher.isEmpty()) {
    ImageView person = UiKit.glyph(this, Glyph.Shape.PERSON, muted, 13);
    LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(dp(13), dp(13));
    pp.setMarginEnd(dp(4));
    meta.addView(person, pp);
    meta.addView(UiKit.label(this, c.teacher, 12.5f, muted, 400));
   }
   card.addView(meta);
  }

  if (interactive) card.setOnClickListener(v -> showCourses(Collections.singletonList(c), false));
 }

 private void renderWeek() {
  if (repo.weeks.isEmpty()) return;
  List<Integer> allowed = LocalTables.visible(repo);
  if (!allowed.contains(weekIndex)) {
   weekIndex = weekIndex > allowed.get(allowed.size() - 1) ? allowed.get(allowed.size() - 1) : allowed.get(0);
  }
  weekIndex = Math.max(0, Math.min(weekIndex, repo.weeks.size() - 1));
  ScheduleRepository.Week week = repo.weeks.get(weekIndex);

  LinearLayout controls = UiKit.row(this);
  controls.setPadding(dp(4), dp(2), dp(4), dp(UiKit.compactHeight(this) ? 4 : 8));
  controls.addView(UiKit.iconButton(this, Glyph.Shape.CHEVRON_LEFT, "上一周", () -> slideWeek(-1)),
   new LinearLayout.LayoutParams(dp(40), dp(40)));

  LinearLayout centerStack = column();
  centerStack.setGravity(Gravity.CENTER_HORIZONTAL);
  centerStack.setPadding(dp(8), dp(2), dp(8), dp(2));
  centerStack.setBackground(UiKit.ripple(this, Color.TRANSPARENT, 14));
  UiKit.pressable(centerStack, .96f);
  centerStack.setOnClickListener(v -> chooseWeek());

  LinearLayout titleRow = UiKit.row(this);
  titleRow.setGravity(Gravity.CENTER);
  TextView weekTitle = UiKit.label(this, "第" + week.number + "周", 16, ink, 700);
  titleRow.addView(weekTitle);
  ImageView chevronDown = UiKit.glyph(this, Glyph.Shape.CHEVRON_DOWN, muted, 15);
  LinearLayout.LayoutParams cd = new LinearLayout.LayoutParams(dp(15), dp(15));
  cd.setMarginStart(dp(3));
  titleRow.addView(chevronDown, cd);
  centerStack.addView(titleRow);

  TextView dates = UiKit.label(this, week.start + " — " + week.end, 11.5f, muted, 400);
  dates.setGravity(Gravity.CENTER);
  centerStack.addView(dates);
  controls.addView(centerStack, new LinearLayout.LayoutParams(0, -2, 1));

  controls.addView(UiKit.iconButton(this, Glyph.Shape.CHEVRON_RIGHT, "下一周", () -> slideWeek(1)),
   new LinearLayout.LayoutParams(dp(40), dp(40)));
  Button todayBtn = UiKit.action(this, "本周", true, () -> { findCurrentWeek(); render(); });
  todayBtn.setMinHeight(dp(36));
  todayBtn.setMinimumHeight(dp(36));
  todayBtn.setTextSize(13);
  todayBtn.setPadding(dp(12), dp(4), dp(12), dp(4));
  LinearLayout.LayoutParams tb = new LinearLayout.LayoutParams(-2, dp(36));
  tb.setMarginStart(dp(4));
  controls.addView(todayBtn, tb);
  content.addView(controls);

  WeekPager grid = new WeekPager(this, repo, weekIndex, courses -> showCourses(courses, true),
   (date, period) -> editCourse(null, date, period, period), this::showScheduleInfo, next -> {
    weekIndex = next;
    ScheduleRepository.Week shown = repo.weeks.get(next);
    weekTitle.setText("第" + shown.number + "周");
    dates.setText(shown.start + " — " + shown.end);
   });
  weekPager = grid;
  content.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
 }

 private void chooseWeek() {
  LinearLayout body = column();
  final Dialog[] holder = new Dialog[1];
  List<Integer> visible = LocalTables.visible(repo);
  boolean hasUnknown = false;
  for (int start = 0; start < visible.size(); start += 4) {
   LinearLayout row = UiKit.row(this);
   for (int j = start; j < Math.min(start + 4, visible.size()); j++) {
    final int at = visible.get(j);
    ScheduleRepository.Week w = repo.weeks.get(at);
    if (!w.known()) hasUnknown = true;
    Button pill = UiKit.action(this, "第" + w.number + "周" + (w.known() ? "" : " ·"), at == weekIndex, () -> {
     weekIndex = at;
     holder[0].dismiss();
     render();
    });
    pill.setTextSize(13.5f);
    pill.setPadding(dp(4), dp(4), dp(4), dp(4));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(42), 1);
    lp.setMargins(dp(3), dp(3), dp(3), dp(3));
    row.addView(pill, lp);
   }
   for (int j = visible.size() - start; j < 4; j++) {
    row.addView(new Space(this), new LinearLayout.LayoutParams(0, dp(42), 1));
   }
   body.addView(row);
  }
  if (hasUnknown) {
   TextView legend = UiKit.label(this, "带「·」的周次尚未同步课表", 12, muted, 400);
   legend.setPadding(dp(6), dp(10), dp(6), 0);
   body.addView(legend);
  }
  ScrollView scroll = new ScrollView(this);
  scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
  scroll.addView(body);
  holder[0] = UiKit.sheet(this, "选择教学周", scroll);
  holder[0].show();
 }

 private long dockPressTime;
 private void switchDockTab(int target, float sliderPosition, long pressTime) {
  dockPressTime = pressTime;
  switchTab(target, sliderPosition);
 }

 private void switchTab(int target, float sliderPosition) {
  int current = settings ? 3 : (notes ? 2 : (weekly ? 1 : 0));
  if (target == current) return;
  dockFrom = sliderPosition;
  settings = target == 3;
  notes = target == 2;
  weekly = target == 1;
  render();
  content.setAlpha(0);
  content.setTranslationX(dp(18) * (target > current ? 1 : -1));
  content.animate().alpha(1).translationX(0).setDuration(240).setInterpolator(UiKit.ENTER).start();
 }

 private void slideWeek(int direction) {
  List<Integer> visible = LocalTables.visible(repo);
  int at = visible.indexOf(weekIndex);
  if (at >= 0 && at + direction >= 0 && at + direction < visible.size() && weekPager != null) {
   weekPager.step(direction);
  }
 }

 private void chooseTheme() { cycleTheme(); }
 private void importCourses() { startActivity(new Intent(this, School.current(this).importActivity())); }

 private void chooseSchool() {
  LinearLayout body = UiKit.group(this);
  Dialog panel = UiKit.sheet(this, "选择学校", body);
  School current = School.current(this);
  School[] values = School.values();
  for (int i = 0; i < values.length; i++) {
   if (i > 0) body.addView(UiKit.divider(this));
   School school = values[i];
   body.addView(UiKit.option(this, school.label, school == current, () -> {
    panel.dismiss();
    school.select(this);
    loadRepo();
    findCurrentWeek();
    Reminders.schedule(this);
    render();
   }));
  }
  panel.show();
 }

 private void showCourses(List<ScheduleLogic.Course> courses, boolean allowAdd) {
  if (courses.isEmpty()) return;
  LinearLayout body = column();
  for (int i = 0; i < courses.size(); i++) {
   ScheduleLogic.Course c = courses.get(i);
   LinearLayout card = UiKit.card(this);
   card.setBackground(UiKit.outlined(this, UiKit.SURFACE_2, 20, UiKit.LINE));
   int color = palette.color(c.name);
   LinearLayout titleRow = UiKit.row(this);
   View bar = new View(this);
   bar.setBackground(bg(color, 2));
   LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(4), dp(22));
   bp.setMarginEnd(dp(10));
   titleRow.addView(bar, bp);
   titleRow.addView(UiKit.label(this, CourseText.display(c.name), 19, ink, 700),
    new LinearLayout.LayoutParams(0, -2, 1));
   card.addView(titleRow);

   LinearLayout details = column();
   details.setPadding(0, dp(10), 0, 0);
   details.addView(detailLine(Glyph.Shape.CLOCK, c.date + "  " + c.time()));
   if (!room(c).isEmpty()) details.addView(detailLine(Glyph.Shape.LOCATION, room(c)));
   if (!c.teacher.isEmpty()) details.addView(detailLine(Glyph.Shape.PERSON, c.teacher));
   card.addView(details);

   LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
   if (i > 0) lp.topMargin = dp(10);
   body.addView(card, lp);
  }
  UiKit.prompt(this, "课程详情", body, "编辑", () -> editCourse(courses.get(0)),
   allowAdd ? "添加课程" : null, () -> editCourse(null)).show();
 }

 private LinearLayout detailLine(Glyph.Shape shape, String value) {
  LinearLayout r = UiKit.row(this);
  r.setPadding(0, dp(3), 0, dp(3));
  ImageView icon = UiKit.glyph(this, shape, muted, 16);
  LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(16), dp(16));
  ip.setMarginEnd(dp(8));
  r.addView(icon, ip);
  r.addView(UiKit.label(this, value, 14, UiKit.INK_2, 400));
  return r;
 }

 private void menu() {
  LinearLayout body = column();
  body.setPadding(dp(18), dp(24), dp(18), dp(20));
  GradientDrawable surface = bg(UiKit.SURFACE, 28);
  surface.setCornerRadii(new float[]{dp(28), dp(28), 0, 0, 0, 0, dp(28), dp(28)});
  body.setBackground(surface);
  body.setOnApplyWindowInsetsListener((v, in) -> {
   body.setPadding(dp(18), dp(20) + in.getSystemWindowInsetTop(),
    dp(18), dp(20) + in.getSystemWindowInsetBottom());
   return in;
  });
  ScrollView scroll = new ScrollView(this);
  scroll.setFillViewport(true);
  scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
  scroll.addView(body);
  SideDrawer panel = new SideDrawer(this, scroll);

  String nickname = profileName();
  String encoded = getSharedPreferences("appearance", 0).getString("customAvatar", "");
  Bitmap bitmap = AccountAvatar.decode(encoded);
  View avatar;
  if (bitmap == null) {
   ImageView placeholder = UiKit.glyph(this, Glyph.Shape.PERSON, accent, 32);
   placeholder.setScaleType(ImageView.ScaleType.CENTER);
   avatar = placeholder;
  } else {
   ImageView image = new ImageView(this);
   image.setImageBitmap(bitmap);
   image.setScaleType(ImageView.ScaleType.CENTER_CROP);
   avatar = image;
  }
  avatar.setBackground(bg(UiKit.tint(UiKit.BRAND), 38));
  avatar.setClipToOutline(true);
  LinearLayout.LayoutParams avatarLayout = new LinearLayout.LayoutParams(dp(76), dp(76));
  avatarLayout.gravity = Gravity.CENTER;
  avatarLayout.topMargin = dp(12);
  avatarLayout.bottomMargin = dp(10);
  body.addView(avatar, avatarLayout);
  avatar.setContentDescription(bitmap == null ? "点击设置头像" : "编辑个人资料");
  avatar.setOnClickListener(v -> { panel.dismiss(); showAvatarOptions(); });

  TextView name = UiKit.label(this, nickname.isEmpty() ? "校园账号" : nickname, 20, ink, 700);
  name.setGravity(Gravity.CENTER);
  body.addView(name);

  if (bitmap == null) {
   TextView tapTip = UiKit.label(this, "点击头像设置个人资料", 12, muted, 400);
   tapTip.setGravity(Gravity.CENTER);
   tapTip.setPadding(0, dp(2), 0, 0);
   body.addView(tapTip);
  }

  TextView schoolPill = UiKit.pill(this, School.current(this).name, accent, UiKit.tint(UiKit.BRAND));
  LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-2, -2);
  sp.gravity = Gravity.CENTER_HORIZONTAL;
  sp.topMargin = dp(8);
  body.addView(schoolPill, sp);

  Button login = preview
   ? UiKit.primary(this, "登录教务", () -> { panel.dismiss(); importCourses(); })
   : UiKit.tonal(this, "登录 / 更新课表", () -> { panel.dismiss(); importCourses(); });
  LinearLayout.LayoutParams loginLayout = new LinearLayout.LayoutParams(-1, dp(46));
  loginLayout.setMargins(0, dp(14), 0, dp(6));
  body.addView(login, loginLayout);

  View divider = new View(this);
  divider.setBackgroundColor(UiKit.LINE);
  LinearLayout.LayoutParams dividerLayout = new LinearLayout.LayoutParams(-1, Math.max(1, dp(.75f)));
  dividerLayout.setMargins(0, dp(12), 0, dp(8));
  body.addView(divider, dividerLayout);

  LinearLayout entries = column();
  for (int tab : dockOrder()) {
   if (!getSharedPreferences("appearance", 0).getBoolean("dockHidden", false) && (dockMask() & (1 << tab)) != 0) continue;
   final int target = tab;
   String[] names = {"今日", "课表", "备忘", "更多"};
   entries.addView(drawerRow(Glyph.Shape.CHEVRON_RIGHT, UiKit.BRAND, names[tab], () -> {
    panel.dismiss();
    switchTab(target, -1);
   }));
  }
  entries.addView(drawerRow(Glyph.Shape.DOCK, 0xff8b71cb, "导航条设置", () -> { panel.dismiss(); configureDock(); }));
  entries.addView(drawerRow(Glyph.Shape.PALETTE, 0xffc2669a, "主题颜色", () -> { panel.dismiss(); chooseAccent(); }));
  entries.addView(drawerRow(Glyph.Shape.TABLE, 0xff408d86, "课表管理", () -> { panel.dismiss(); manageTables(); }));
  entries.addView(drawerRow(Glyph.Shape.PLUS, 0xff5384b1, "添加课程", () -> { panel.dismiss(); editCourse(null); }));
  entries.addView(drawerRow(Glyph.Shape.SCHOOL, 0xff557be0, "切换学校", () -> { panel.dismiss(); chooseSchool(); }));
  entries.addView(drawerRow(Glyph.Shape.MEGAPHONE, 0xffce784c, "通知公告", () -> { panel.dismiss(); openAnnouncements(); }));
  entries.addView(drawerRow(Glyph.Shape.INFO, 0xff6585a2, "关于·更新", () -> { panel.dismiss(); showAbout(); }));

  LinearLayout clearRow = UiKit.row(this, Glyph.Shape.TRASH, UiKit.DANGER, "清除本地课表", null, null, () -> {
   panel.dismiss();
   UiKit.prompt(this, "清除本地课表？", UiKit.label(this, "清除本校课表并退出应用内登录。", 15, muted), "清除", () -> {
    ScheduleRepository.clear(this);
    CampusData.clear(this);
    android.webkit.CookieManager.getInstance().removeAllCookies(null);
    android.webkit.CookieManager.getInstance().flush();
    android.webkit.WebStorage.getInstance().deleteAllData();
    getSharedPreferences("account", 0).edit().clear().apply();
    loadRepo();
    render();
   }, null, null).show();
  });
  TextView clearLabel = (TextView) ((LinearLayout) clearRow.getChildAt(1)).getChildAt(0);
  clearLabel.setTextColor(UiKit.DANGER);
  clearRow.setMinimumHeight(dp(50));
  entries.addView(clearRow);
  body.addView(entries);

  body.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1));
  TextView footer = UiKit.label(this, "课间 · TuYun", 12, muted, 400);
  footer.setGravity(Gravity.CENTER);
  footer.setPadding(0, dp(14), 0, 0);
  body.addView(footer);
  panel.show();
 }

 private LinearLayout drawerRow(Glyph.Shape icon, int tone, String title, Runnable action) {
  LinearLayout r = UiKit.row(this, icon, tone, title, null, null, action);
  r.setMinimumHeight(dp(50));
  return r;
 }

 private void cycleTheme() {
  int next = (getSharedPreferences("appearance", 0).getInt("mode", 0) + 1) % 3;
  getSharedPreferences("appearance", 0).edit().putInt("mode", next).apply();
  render();
  content.setAlpha(.35f);
  content.animate().alpha(1).setDuration(220).setInterpolator(UiKit.ENTER).start();
 }

 private void persist(org.json.JSONObject data) {
  try {
   data.put("localEdits", true);
   ScheduleRepository.parse(data).save(this);
   loadRepo();
   Reminders.schedule(this);
   render();
  } catch (Exception e) {
   Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
  }
 }

 private void editCourse(ScheduleLogic.Course original) {
  if (original == null) editCourse(null, now().toLocalDate(), 1, 2);
  else editCourse(original, original.date, original.first, original.last);
 }

 private void editCourse(ScheduleLogic.Course original, LocalDate initialDate, int initialFirst, int initialLast) {
  if (repo.starts.length == 0) {
   Toast.makeText(this, "请先导入含作息时间的课表", Toast.LENGTH_SHORT).show();
   return;
  }
  LinearLayout fields = column();
  EditText date = UiKit.input(this, "2026-12-01", initialDate.toString(), 20);
  EditText name = UiKit.input(this, "课程名称", original == null ? "" : original.name, 1);
  EditText room = UiKit.input(this, "地点（可空）", original == null ? "" : original.room, 1);
  EditText teacher = UiKit.input(this, "教师（可空）", original == null ? "" : original.teacher, 1);
  EditText first = UiKit.input(this, "开始节次", String.valueOf(initialFirst), 2);
  EditText last = UiKit.input(this, "结束节次", String.valueOf(initialLast), 2);

  fields.addView(UiKit.fieldLabel(this, "日期（年-月-日）"));
  fields.addView(date);
  fields.addView(UiKit.fieldLabel(this, "课程名称"));
  fields.addView(name);
  fields.addView(UiKit.fieldLabel(this, "地点与教师"));
  fields.addView(room);
  fields.addView(teacher);

  LinearLayout periods = UiKit.row(this);
  for (EditText period : new EditText[]{first, last}) {
   LinearLayout cell = column();
   cell.addView(UiKit.fieldLabel(this, period == first ? "开始节次" : "结束节次"));
   cell.addView(period);
   LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
   if (period == last) lp.setMarginStart(dp(10));
   periods.addView(cell, lp);
  }
  fields.addView(periods);

  UiKit.prompt(this, original == null ? "添加课程" : "编辑此日课程", fields, "保存", () -> {
   try {
    persist(LocalTables.edit(repo.raw, original, LocalDate.parse(date.getText().toString().trim()),
     name.getText().toString().trim(), room.getText().toString().trim(), teacher.getText().toString().trim(),
     Integer.parseInt(first.getText().toString()), Integer.parseInt(last.getText().toString()), false));
   } catch (java.time.format.DateTimeParseException e) {
    throw new IllegalArgumentException("请输入有效日期，格式为 年-月-日");
   } catch (NumberFormatException e) {
    throw new IllegalArgumentException("请输入有效节次");
   } catch (Exception e) {
    throw new IllegalArgumentException(e.getMessage() == null ? "保存失败" : e.getMessage());
   }
  }, original == null ? null : "删除此日课程", () -> {
   try {
    persist(LocalTables.edit(repo.raw, original, original.date, original.name, original.room, original.teacher,
     original.first, original.last, true));
   } catch (Exception e) {
    Toast.makeText(this, "删除课程失败", Toast.LENGTH_SHORT).show();
   }
  }).show();
 }

 // ---- Settings page, preference panels and info sheets live below this line. ----

 private void renderSettings() {
  boolean twoPane = UiKit.twoPane(this), wide = UiKit.wide(this);
  LinearLayout leftCol = content;
  LinearLayout rightCol = content;
  if (twoPane) {
   LinearLayout split = capped(LinearLayout.HORIZONTAL, 960);
   split.setGravity(Gravity.TOP);
   LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
   sp.gravity = Gravity.CENTER_HORIZONTAL;
   content.addView(split, sp);
   leftCol = column();
   rightCol = column();
   LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, .40f);
   lp.setMarginEnd(dp(24));
   split.addView(leftCol, lp);
   split.addView(rightCol, new LinearLayout.LayoutParams(0, -2, .60f));
  } else if (wide) {
   LinearLayout frame = capped(LinearLayout.VERTICAL, 640);
   LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, -2);
   fp.gravity = Gravity.CENTER_HORIZONTAL;
   content.addView(frame, fp);
   leftCol = frame;
   rightCol = frame;
  }

  // Horizontal profile card.
  LinearLayout user = UiKit.card(this);
  user.setBackground(UiKit.ripple(this, UiKit.SURFACE, 24));
  UiKit.pressable(user, .985f);
  user.setOnClickListener(v -> showAvatarOptions());
  LinearLayout userRow = UiKit.row(this);
  String nick = profileName();
  Bitmap bitmap = AccountAvatar.decode(getSharedPreferences("appearance", 0).getString("customAvatar", ""));
  View avatar;
  if (bitmap != null) {
   ImageView image = new ImageView(this);
   image.setImageBitmap(bitmap);
   image.setScaleType(ImageView.ScaleType.CENTER_CROP);
   avatar = image;
  } else {
   ImageView placeholder = UiKit.glyph(this, Glyph.Shape.PERSON, accent, 28);
   placeholder.setScaleType(ImageView.ScaleType.CENTER);
   avatar = placeholder;
  }
  avatar.setBackground(bg(UiKit.tint(UiKit.BRAND), 32));
  avatar.setClipToOutline(true);
  avatar.setContentDescription(bitmap == null ? "点击设置头像" : "编辑个人资料");
  LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(64), dp(64));
  ap.setMarginEnd(dp(16));
  userRow.addView(avatar, ap);

  LinearLayout profileText = column();
  profileText.addView(UiKit.label(this, nick.isEmpty() ? "未设置昵称" : nick, 19, ink, 700));
  TextView sub = UiKit.label(this,
   School.current(this).name + (bitmap == null ? " · 点击设置头像" : " · 编辑个人资料"), 13, muted, 400);
  sub.setPadding(0, dp(3), 0, 0);
  profileText.addView(sub);
  userRow.addView(profileText, new LinearLayout.LayoutParams(0, -2, 1));
  userRow.addView(UiKit.chevron(this));
  user.addView(userRow);
  leftCol.addView(user);

  // Toolbox card.
  LinearLayout toolbox = UiKit.group(this);
  toolbox.addView(UiKit.row(this, Glyph.Shape.TOOLBOX, 0xff588d71, "百宝箱", "倒计时、秒表等小工具",
   UiKit.chevron(this), this::showToolbox));
  LinearLayout.LayoutParams toolboxLayout = new LinearLayout.LayoutParams(-1, -2);
  toolboxLayout.topMargin = dp(12);
  leftCol.addView(toolbox, toolboxLayout);

  // Display & Appearance.
  TextView firstSection = UiKit.sectionTitle(this, "显示与外观");
  if (twoPane) firstSection.setPadding(dp(6), dp(4), dp(6), dp(8));
  rightCol.addView(firstSection);
  LinearLayout appearanceGroup = UiKit.group(this);
  appearanceGroup.addView(UiKit.row(this, Glyph.Shape.SPARKLE, 0xffc2669a, "今日课程显示",
   "自定义首页卡片内容", UiKit.chevron(this), this::showTodayDisplaySettings));
  appearanceGroup.addView(UiKit.divider(this));
  appearanceGroup.addView(UiKit.row(this, Glyph.Shape.DOCK, 0xff8b71cb, "导航条",
   "显示与位置", UiKit.chevron(this), this::configureDock));
  appearanceGroup.addView(UiKit.divider(this));
  String accentName = UiKit.customAccent(this) ? "自定义" : UiKit.ACCENT_NAMES[UiKit.accentIndex(this)];
  LinearLayout accentTrailing = UiKit.row(this);
  View dot = UiKit.swatch(this, UiKit.accentColor(this), 20, false);
  accentTrailing.addView(dot);
  LinearLayout val = UiKit.value(this, accentName);
  val.setPadding(dp(8), 0, 0, 0);
  accentTrailing.addView(val);
  appearanceGroup.addView(UiKit.row(this, Glyph.Shape.PALETTE, UiKit.accentColor(this), "主题颜色",
   null, accentTrailing, this::chooseAccent));
  rightCol.addView(appearanceGroup);

  // Schedule.
  rightCol.addView(UiKit.sectionTitle(this, "课表"));
  LinearLayout tableGroup = UiKit.group(this);
  tableGroup.addView(UiKit.row(this, Glyph.Shape.TABLE, 0xff408d86, "课表管理",
   "保存、切换、导入导出", UiKit.chevron(this), this::manageTables));
  tableGroup.addView(UiKit.divider(this));
  tableGroup.addView(UiKit.row(this, Glyph.Shape.EDIT, 0xff5384b1, "添加 / 修改课程",
   null, UiKit.chevron(this), () -> editCourse(null)));
  rightCol.addView(tableGroup);

  // Reminders.
  rightCol.addView(UiKit.sectionTitle(this, "提醒"));
  LinearLayout remindGroup = UiKit.group(this);
  int minutes = Reminders.prefs(this).getInt("minutes", 15);
  Switch reminder = UiKit.toggle(this, Reminders.prefs(this).getBoolean("enabled", false), "课程提醒");
  reminder.setOnCheckedChangeListener((b, on) -> Reminders.enable(this, on));
  LinearLayout reminderRow = UiKit.row(this, Glyph.Shape.BELL, 0xffb78335, "课程提醒",
   "提前 " + minutes + " 分钟（长按调整时间）", reminder, reminder::toggle);
  reminderRow.setOnLongClickListener(v -> { editReminder(minutes); return true; });
  reminder.setOnLongClickListener(v -> { editReminder(minutes); return true; });
  remindGroup.addView(reminderRow);
  remindGroup.addView(UiKit.divider(this));
  remindGroup.addView(UiKit.row(this, Glyph.Shape.MEGAPHONE, 0xffce784c, "通知栏上课状态",
   null, UiKit.value(this, LiveCourseNotification.option(this, "enabled", false) ? "已开启" : "已关闭"),
   this::showLiveCourseSettings));
  rightCol.addView(remindGroup);

  // Other.
  rightCol.addView(UiKit.sectionTitle(this, "其他"));
  LinearLayout otherGroup = UiKit.group(this);
  otherGroup.addView(UiKit.row(this, Glyph.Shape.INFO, 0xff6585a2, "关于·更新",
   "版本 " + installedVersion(), UiKit.chevron(this), this::showAbout));
  rightCol.addView(otherGroup);

  if (!preview) {
   addScheduleMetadata(twoPane ? leftCol : rightCol);
  }
 }

 private void showTodayDisplaySettings() {
  LinearLayout body = column();
  LinearLayout example = column();
  body.addView(example);
  LocalDate day = now().toLocalDate();
  ScheduleLogic.Course sample = new ScheduleLogic.Course("preview", "高等数学", "教学楼 301", "授课教师", day, 1, 2);
  ScheduleLogic.Course next = new ScheduleLogic.Course("preview-next", "大学英语", "教学楼 402", "", day, 3, 4);
  LocalDateTime sampleTime = sample.start().plusMinutes(36);

  Runnable update = () -> {
   example.removeAllViews();
   int highlight = todayShows(TodayDisplay.ACCENT) ? UiKit.BRAND : palette.color(sample.name);
   LinearLayout card = column();
   card.setPadding(dp(16), dp(14), dp(16), dp(14));
   GradientDrawable surface = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
    new int[]{UiKit.alpha(UiKit.tint(highlight), UiKit.dark ? .55f : .72f), UiKit.SURFACE});
   surface.setCornerRadius(dp(22));
   surface.setStroke(dp(1), UiKit.alpha(highlight, UiKit.dark ? .28f : .16f));
   card.setBackground(surface);

   LinearLayout head = UiKit.row(this);
   TextView title = UiKit.label(this, sample.name, 19, ink, 700);
   head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
   if (todayShows(TodayDisplay.STATUS)) {
    head.addView(UiKit.pill(this, "正在上课",
     todayShows(TodayDisplay.ACCENT) ? accent : UiKit.deep(highlight), UiKit.tint(highlight)));
   }
   card.addView(head);

   if (todayShows(TodayDisplay.PROGRESS)) {
    ProgressCircle ring = new ProgressCircle(this);
    ring.setAccent(highlight);
    ring.setProgress(ScheduleLogic.progress(sample, sampleTime));
    LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(92), dp(92));
    size.gravity = Gravity.CENTER;
    size.topMargin = dp(10);
    size.bottomMargin = dp(8);
    card.addView(ring, size);
   }
   String info = joinTodayInfo(todayCourseInfo(sample),
    todayShows(TodayDisplay.COUNTDOWN) ? "距课程结束 1小时14分" : "", nextCourseInfo(next));
   if (!info.isEmpty()) {
    TextView detail = UiKit.label(this, info, 13, muted, 400);
    detail.setLineSpacing(0, 1.25f);
    detail.setPadding(0, dp(4), 0, 0);
    card.addView(detail);
   }
   example.addView(card);
   addCourse(example, sample, sample.end(), false, false);
  };
  update.run();

  body.addView(UiKit.sectionTitle(this, "显示内容"));
  LinearLayout toggles = UiKit.group(this);
  toggles.setBackground(UiKit.outlined(this, UiKit.SURFACE_2, 22, UiKit.LINE));
  SharedPreferences preferences = TodayDisplay.preferences(this);
  TodayDisplay[] fields = TodayDisplay.values();
  for (int i = 0; i < fields.length; i++) {
   if (i > 0) toggles.addView(UiKit.divider(this));
   TodayDisplay field = fields[i];
   Switch toggle = UiKit.toggle(this, field.enabled(preferences), field.label);
   toggle.setOnCheckedChangeListener((view, on) -> {
    preferences.edit().putBoolean(field.name(), on).apply();
    update.run();
   });
   toggles.addView(UiKit.settingRow(this, field.label, toggle, toggle::toggle));
  }
  body.addView(toggles);
  ScrollView scroll = new ScrollView(this);
  scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
  scroll.addView(body);
  UiKit.sheet(this, "今日课程显示", scroll).show();
 }

 private void showLiveCourseSettings() {
  LinearLayout body = column();
  LinearLayout previewCard = column();
  previewCard.setPadding(dp(16), dp(14), dp(16), dp(14));
  previewCard.setBackground(UiKit.outlined(this, UiKit.tint(UiKit.BRAND), 20, UiKit.alpha(UiKit.BRAND, .20f)));
  LinearLayout headerRow = UiKit.row(this);
  ImageView appIcon = UiKit.glyph(this, Glyph.Shape.BELL, accent, 15);
  LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(15), dp(15));
  ip.setMarginEnd(dp(6));
  headerRow.addView(appIcon, ip);
  headerRow.addView(UiKit.label(this, "课间 · 通知栏预览", 12, muted, 500));
  previewCard.addView(headerRow);

  TextView previewTitle = UiKit.label(this, "高等数学", 17, ink, 700);
  previewTitle.setPadding(0, dp(6), 0, dp(2));
  previewCard.addView(previewTitle);
  TextView previewDetails = UiKit.label(this, "", 13.5f, UiKit.INK_2, 400);
  previewDetails.setLineSpacing(0, 1.25f);
  previewCard.addView(previewDetails);
  LinearLayout.LayoutParams previewLayout = new LinearLayout.LayoutParams(-1, -2);
  previewLayout.bottomMargin = dp(14);
  body.addView(previewCard, previewLayout);

  Runnable previewUpdate = () -> {
   List<String> fields = new ArrayList<>();
   fields.add("正在上课");
   if (LiveCourseNotification.option(this, "room", true)) fields.add("教学楼 301");
   if (LiveCourseNotification.option(this, "time", true)) fields.add("08:00—09:50");
   if (LiveCourseNotification.option(this, "teacher", false)) fields.add("授课教师");
   String value = String.join(" · ", fields);
   if (LiveCourseNotification.option(this, "countdown", true)) value += "\n距课程结束 · 24:10";
   if (LiveCourseNotification.option(this, "next", false)) value += "\n下一门 · 10:10  大学英语";
   previewDetails.setText(value);
   previewTitle.setTextColor(LiveCourseNotification.option(this, "accent", true) ? accent : ink);
  };

  LinearLayout toggles = UiKit.group(this);
  toggles.setBackground(UiKit.outlined(this, UiKit.SURFACE_2, 22, UiKit.LINE));
  addLiveOption(toggles, "启用通知栏上课状态", "enabled", false, previewUpdate, true);
  addLiveOption(toggles, "课间继续显示", "break", true, previewUpdate, false);
  addLiveOption(toggles, "显示教室", "room", true, previewUpdate, false);
  addLiveOption(toggles, "显示上课时间", "time", true, previewUpdate, false);
  addLiveOption(toggles, "显示教师", "teacher", false, previewUpdate, false);
  addLiveOption(toggles, "显示倒计时", "countdown", true, previewUpdate, false);
  addLiveOption(toggles, "展开后显示下一门课", "next", false, previewUpdate, false);
  addLiveOption(toggles, "使用应用主题色", "accent", true, previewUpdate, false);
  addLiveOption(toggles, "锁屏隐藏课程详情", "private", true, previewUpdate, false);
  body.addView(toggles);

  AlarmManager alarms = getSystemService(AlarmManager.class);
  if (Build.VERSION.SDK_INT >= 31 && !alarms.canScheduleExactAlarms()) {
   TextView hint = UiKit.label(this, "后台切换可能延迟，可开启准时提醒权限。", 13, muted, 400);
   hint.setPadding(dp(4), dp(14), dp(4), dp(8));
   body.addView(hint);
   body.addView(UiKit.tonal(this, "开启准时提醒权限", () -> {
    Intent intent = new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
     android.net.Uri.parse("package:" + getPackageName()));
    try { startActivity(intent); } catch (ActivityNotFoundException ignored) {}
   }));
  }
  previewUpdate.run();
  ScrollView scroll = new ScrollView(this);
  scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
  scroll.addView(body);
  Dialog panel = UiKit.sheet(this, "通知栏上课状态", scroll);
  panel.setOnDismissListener(dialog -> render());
  panel.show();
 }

 private void addLiveOption(LinearLayout group, String label, String key, boolean fallback, Runnable update, boolean first) {
  if (!first) group.addView(UiKit.divider(this));
  Switch toggle = UiKit.toggle(this, LiveCourseNotification.option(this, key, fallback), label);
  toggle.setOnCheckedChangeListener((button, on) -> {
   LiveCourseNotification.prefs(this).edit().putBoolean(key, on).apply();
   update.run();
   if ("enabled".equals(key) && on) {
    if (Build.VERSION.SDK_INT >= 33
        && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
     requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 23);
     return;
    }
    if (!getSystemService(NotificationManager.class).areNotificationsEnabled()) {
     startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
      .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName()));
    }
   }
   Reminders.schedule(this);
  });
  group.addView(UiKit.settingRow(this, label, toggle, toggle::toggle));
 }

 private int dockMask() {
  int mask = getSharedPreferences("appearance", 0).getInt("dockTabs", 15) & 15;
  return mask == 0 ? 15 : mask;
 }

 private int[] dockOrder() {
  String order = getSharedPreferences("appearance", 0).getString("dockOrder", "0123");
  if (order.length() != 4 || !order.contains("0") || !order.contains("1") || !order.contains("2") || !order.contains("3")) {
   return new int[]{0, 1, 2, 3};
  }
  return order.chars().map(ch -> ch - '0').toArray();
 }

 private int[] visibleTabs() {
  int mask = dockMask();
  return Arrays.stream(dockOrder()).filter(tab -> (mask & (1 << tab)) != 0).toArray();
 }

 private void configureDockTabs() {
  SharedPreferences appearance = getSharedPreferences("appearance", 0);
  LinearLayout body = UiKit.group(this);
  body.setBackground(UiKit.outlined(this, UiKit.SURFACE_2, 22, UiKit.LINE));
  String[] names = {"今日", "课表", "备忘", "更多"};
  CheckBox[] boxes = new CheckBox[4];
  LinearLayout[] rows = new LinearLayout[4];
  ImageButton[] up = new ImageButton[4], down = new ImageButton[4];
  List<Integer> order = new ArrayList<>();
  for (int tab : dockOrder()) order.add(tab);

  Runnable layout = () -> {
   body.removeAllViews();
   for (int i = 0; i < order.size(); i++) {
    if (i > 0) body.addView(UiKit.divider(this));
    int tab = order.get(i);
    boolean canUp = i > 0, canDown = i < order.size() - 1;
    up[tab].setEnabled(canUp);
    up[tab].setAlpha(canUp ? 1f : .28f);
    down[tab].setEnabled(canDown);
    down[tab].setAlpha(canDown ? 1f : .28f);
    body.addView(rows[tab]);
   }
  };
  for (int tab : order) {
   LinearLayout row = UiKit.row(this);
   row.setPadding(dp(8), dp(4), dp(4), dp(4));
   rows[tab] = row;
   CheckBox box = UiKit.check(new CheckBox(this));
   box.setText(names[tab]);
   box.setChecked((dockMask() & (1 << tab)) != 0);
   boxes[tab] = box;
   row.addView(box, new LinearLayout.LayoutParams(0, dp(48), 1));
   up[tab] = UiKit.iconButton(this, Glyph.Shape.CHEVRON_UP, "上移" + names[tab], () -> {
    Collections.swap(order, order.indexOf(tab), order.indexOf(tab) - 1);
    layout.run();
   });
   down[tab] = UiKit.iconButton(this, Glyph.Shape.CHEVRON_DOWN, "下移" + names[tab], () -> {
    Collections.swap(order, order.indexOf(tab), order.indexOf(tab) + 1);
    layout.run();
   });
   row.addView(up[tab], new LinearLayout.LayoutParams(dp(44), dp(44)));
   row.addView(down[tab], new LinearLayout.LayoutParams(dp(44), dp(44)));
  }
  layout.run();
  UiKit.prompt(this, "导航条项目与顺序", body, "保存", () -> {
   int mask = 0;
   StringBuilder savedOrder = new StringBuilder();
   for (int tab : order) {
    if (boxes[tab].isChecked()) mask |= 1 << tab;
    savedOrder.append(tab);
   }
   if (mask == 0) throw new IllegalArgumentException("至少保留一项，或选择隐藏整条导航条");
   appearance.edit().putInt("dockTabs", mask).putString("dockOrder", savedOrder.toString()).apply();
   render();
  }, null, null).show();
 }

 private void configureDock() {
  LinearLayout body = column();
  Dialog panel = UiKit.sheet(this, "导航条", body);
  SharedPreferences appearance = getSharedPreferences("appearance", 0);
  boolean hidden = appearance.getBoolean("dockHidden", false);

  LinearLayout actions = UiKit.group(this);
  actions.setBackground(UiKit.outlined(this, UiKit.SURFACE_2, 22, UiKit.LINE));
  actions.addView(UiKit.row(this, Glyph.Shape.DOCK, UiKit.BRAND,
   hidden ? "显示导航条" : "隐藏导航条", null, UiKit.chevron(this), () -> {
    appearance.edit().putBoolean("dockHidden", !hidden).apply();
    panel.dismiss();
    render();
   }));
  actions.addView(UiKit.divider(this));
  actions.addView(UiKit.row(this, Glyph.Shape.LAYERS, 0xff8b71cb,
   "调整项目与顺序", null, UiKit.chevron(this), () -> {
    panel.dismiss();
    configureDockTabs();
   }));
  body.addView(actions);

  body.addView(UiKit.sectionTitle(this, "显示位置"));
  LinearLayout posGroup = UiKit.group(this);
  posGroup.setBackground(UiKit.outlined(this, UiKit.SURFACE_2, 22, UiKit.LINE));
  String[] names = {"底部居中", "顶部居中", "底部靠左", "底部靠右"};
  int currentPos = appearance.getInt("dockPosition", 0);
  for (int i = 0; i < names.length; i++) {
   if (i > 0) posGroup.addView(UiKit.divider(this));
   final int position = i;
   posGroup.addView(UiKit.option(this, names[i], i == currentPos, () -> {
    appearance.edit().putInt("dockPosition", position).putBoolean("dockHidden", false).apply();
    panel.dismiss();
    render();
   }));
  }
  body.addView(posGroup);

  TextView hint = UiKit.label(this, "隐藏后可从右上角菜单切换页面或恢复导航条。", 12.5f, muted, 400);
  hint.setPadding(dp(6), dp(12), dp(6), 0);
  body.addView(hint);
  panel.show();
 }

 private void chooseAccent() {
  LinearLayout body = column();
  Dialog panel = UiKit.sheet(this, "主题颜色", body);
  boolean isCustom = UiKit.customAccent(this);
  int currentIdx = UiKit.accentIndex(this);

  for (int start = 0; start < UiKit.ACCENTS.length; start += 2) {
   LinearLayout row = UiKit.row(this);
   for (int i = start; i < Math.min(start + 2, UiKit.ACCENTS.length); i++) {
    final int index = i;
    boolean selected = !isCustom && i == currentIdx;
    LinearLayout cell = UiKit.row(this);
    cell.setPadding(dp(12), dp(10), dp(12), dp(10));
    cell.setBackground(UiKit.ripple(this, selected ? UiKit.tint(UiKit.ACCENTS[i]) : UiKit.SURFACE_2, 16));
    UiKit.pressable(cell, .97f);
    cell.addView(UiKit.swatch(this, UiKit.ACCENTS[i], 24, selected));
    TextView label = UiKit.label(this, UiKit.ACCENT_NAMES[i], 14.5f,
     selected ? accent : ink, selected ? 700 : 500);
    label.setPadding(dp(10), 0, 0, 0);
    cell.addView(label);
    cell.setOnClickListener(v -> {
     getSharedPreferences("appearance", 0).edit().putInt("accent", index).remove("customAccent").apply();
     panel.dismiss();
     render();
    });
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1);
    lp.setMargins(dp(4), dp(4), dp(4), dp(4));
    row.addView(cell, lp);
   }
   body.addView(row);
  }

  LinearLayout customGroup = UiKit.group(this);
  customGroup.setBackground(UiKit.outlined(this, UiKit.SURFACE_2, 20, UiKit.LINE));
  LinearLayout.LayoutParams cgp = new LinearLayout.LayoutParams(-1, -2);
  cgp.topMargin = dp(10);
  LinearLayout customTrailing = UiKit.row(this);
  customTrailing.addView(UiKit.swatch(this, UiKit.accentColor(this), 22, isCustom));
  LinearLayout chevronBox = new LinearLayout(this);
  chevronBox.setPadding(dp(6), 0, 0, 0);
  chevronBox.addView(UiKit.chevron(this));
  customTrailing.addView(chevronBox);
  customGroup.addView(UiKit.row(this, Glyph.Shape.PALETTE, UiKit.accentColor(this),
   "自定义 RGB", isCustom ? "已启用自定义颜色" : "自由调节红绿蓝或色相", customTrailing, () -> {
    panel.dismiss();
    RgbPicker.show(this, UiKit.accentColor(this), color -> {
     getSharedPreferences("appearance", 0).edit().putInt("customAccent", color).apply();
     Reminders.schedule(this);
     render();
    });
   }));
  body.addView(customGroup, cgp);
  panel.show();
 }

 private void openAnnouncements() {
  openBrowser(School.current(this) == School.AUST ? "https://jwc.aust.edu.cn/"
   : "https://e.wfu.edu.cn/h5/#/pages/information-delivery/information-delivery");
 }

 private void openBrowser(String url) {
  try { startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))); }
  catch (ActivityNotFoundException e) { Toast.makeText(this, "找不到浏览器", Toast.LENGTH_SHORT).show(); }
 }

 private String profileName() {
  School school = School.current(this);
  return getSharedPreferences("appearance", 0).getString("customNickname." + school.name(), "");
 }

 private void editNickname() {
  School school = School.current(this);
  LinearLayout fields = column();
  fields.addView(UiKit.fieldLabel(this, "显示昵称"));
  EditText input = UiKit.input(this, "昵称", profileName(), 1);
  input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)});
  fields.addView(input);
  UiKit.prompt(this, "修改昵称", fields, "保存", () -> {
   String name = input.getText().toString().trim();
   SharedPreferences.Editor editor = getSharedPreferences("appearance", 0).edit();
   String key = "customNickname." + school.name();
   if (name.isEmpty()) editor.remove(key);
   else editor.putString(key, name);
   editor.apply();
   render();
  }, null, null).show();
 }

 private void showAvatarOptions() {
  LinearLayout body = UiKit.group(this);
  body.setBackground(UiKit.outlined(this, UiKit.SURFACE_2, 22, UiKit.LINE));
  Dialog dialog = UiKit.sheet(this, "个人资料", body);
  body.addView(UiKit.row(this, Glyph.Shape.EDIT, UiKit.BRAND, "修改昵称", null, UiKit.chevron(this), () -> {
   dialog.dismiss();
   editNickname();
  }));
  body.addView(UiKit.divider(this));
  body.addView(UiKit.row(this, Glyph.Shape.IMAGE, 0xff408d86, "自定义头像", null, UiKit.chevron(this), () -> {
   dialog.dismiss();
   startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*")
    .addCategory(Intent.CATEGORY_OPENABLE), 33);
  }));
  if (getSharedPreferences("appearance", 0).contains("customAvatar")) {
   body.addView(UiKit.divider(this));
   LinearLayout removeRow = UiKit.row(this, Glyph.Shape.TRASH, UiKit.DANGER, "移除自定义头像", null, null, () -> {
    getSharedPreferences("appearance", 0).edit().remove("customAvatar").apply();
    dialog.dismiss();
    render();
   });
   ((TextView) ((LinearLayout) removeRow.getChildAt(1)).getChildAt(0)).setTextColor(UiKit.DANGER);
   body.addView(removeRow);
  }
  dialog.show();
 }

 private void saveCustomAvatar(android.net.Uri uri) {
  try {
   Bitmap bitmap = android.graphics.ImageDecoder.decodeBitmap(
    android.graphics.ImageDecoder.createSource(getContentResolver(), uri), (decoder, info, source) -> {
     int width = info.getSize().getWidth(), height = info.getSize().getHeight();
     double scale = Math.min(1.0, 2048.0 / Math.max(width, height));
     decoder.setTargetSize(Math.max(1, (int) (width * scale)), Math.max(1, (int) (height * scale)));
     decoder.setAllocator(android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE);
    });
   AvatarCrop.show(this, bitmap, this::storeCroppedAvatar);
  } catch (Exception e) {
   Toast.makeText(this, "无法使用这张图片，请换一张", Toast.LENGTH_SHORT).show();
  }
 }

 private void storeCroppedAvatar(Bitmap bitmap) {
  try {
   java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
   if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, bytes)) throw new IllegalArgumentException("无法保存头像");
   String encoded = android.util.Base64.encodeToString(bytes.toByteArray(), android.util.Base64.NO_WRAP);
   Bitmap valid = AccountAvatar.decode(encoded);
   if (valid == null) throw new IllegalArgumentException("裁剪区域内没有可见图像");
   valid.recycle();
   getSharedPreferences("appearance", 0).edit().putString("customAvatar", encoded).apply();
   render();
  } finally {
   bitmap.recycle();
  }
 }

 private void editReminder(int minutes) {
  LinearLayout fields = column();
  fields.addView(UiKit.fieldLabel(this, "提前分钟数（0—180）"));
  EditText input = UiKit.input(this, "提前分钟数", String.valueOf(minutes), 2);
  fields.addView(input);
  UiKit.prompt(this, "课程提前提醒", fields, "保存", () -> {
   int n;
   try { n = Integer.parseInt(input.getText().toString()); }
   catch (NumberFormatException e) { throw new IllegalArgumentException("请输入 0—180 分钟"); }
   if (n < 0 || n > 180) throw new IllegalArgumentException("请输入 0—180 分钟");
   Reminders.prefs(this).edit().putInt("minutes", n).apply();
   Reminders.schedule(this);
   render();
  }, null, null).show();
 }

 private void showToolbox() { Toolbox.show(this); }

 private void showAbout() {
  LinearLayout body = column();
  LinearLayout hero = UiKit.row(this);
  hero.setPadding(dp(14), dp(12), dp(14), dp(12));
  hero.setBackground(UiKit.outlined(this, UiKit.SURFACE_2, 20, UiKit.LINE));
  ImageView badge = UiKit.glyph(this, Glyph.Shape.CALENDAR, accent, 24);
  badge.setBackground(bg(UiKit.tint(UiKit.BRAND), 14));
  badge.setScaleType(ImageView.ScaleType.CENTER);
  LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(46), dp(46));
  bp.setMarginEnd(dp(12));
  hero.addView(badge, bp);
  LinearLayout meta = column();
  meta.addView(UiKit.label(this, "课间 · v" + installedVersion(), 17, ink, 700));
  meta.addView(UiKit.label(this, "开发者：TuYun", 13, muted, 400));
  hero.addView(meta, new LinearLayout.LayoutParams(0, -2, 1));
  body.addView(hero);

  body.addView(UiKit.sectionTitle(this, "联系与交流"));
  LinearLayout contact = UiKit.group(this);
  contact.setBackground(UiKit.outlined(this, UiKit.SURFACE_2, 22, UiKit.LINE));
  addCopyRow(contact, "QQ", "1937747879", "（潍坊学院）", true);
  addCopyRow(contact, "QQ", "1514547038", "（安徽理工大学）", false);
  addCopyRow(contact, "QQ群", "976368889", "", false);
  body.addView(contact);

  body.addView(UiKit.sectionTitle(this, "使用小贴士"));
  LinearLayout tips = UiKit.group(this);
  tips.setBackground(UiKit.outlined(this, UiKit.SURFACE_2, 22, UiKit.LINE));
  tips.addView(UiKit.row(this, Glyph.Shape.TABLE, 0xff408d86, "查看课表信息",
   "长按课表网格可查看学期和本地保存时间。", null, null));
  tips.addView(UiKit.divider(this));
  tips.addView(UiKit.row(this, Glyph.Shape.BELL, 0xffb78335, "调整提醒时间",
   "长按课程提醒可修改提前提醒的分钟数。", null, null));
  body.addView(tips);

  ScrollView scroll = new ScrollView(this);
  scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
  scroll.addView(body);
  Dialog panel = UiKit.sheet(this, "关于·更新", scroll);
  Button checkBtn = UiKit.primary(this, "检查更新", () -> { panel.dismiss(); checkAppUpdate(true); });
  LinearLayout.LayoutParams cbp = new LinearLayout.LayoutParams(-1, dp(48));
  cbp.topMargin = dp(16);
  body.addView(checkBtn, cbp);
  TextView support = UiKit.label(this,
   "若无法访问 GitHub 或无法获取更新信息，请加入群聊获取最新版本。如发现 bug 或有改进建议，也欢迎加入群聊交流。",
   12.5f, muted, 400);
  support.setPadding(dp(4), dp(12), dp(4), 0);
  body.addView(support);
  panel.show();
 }

 private boolean updateResumed, updateRunning, updateRequested;
 private AppUpdates.Release pendingUpdate;

 private String installedVersion() {
  try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
  catch (android.content.pm.PackageManager.NameNotFoundException e) { throw new IllegalStateException(e); }
 }

 private void checkAppUpdate(boolean manual) {
  if (pendingUpdate != null) { showPendingUpdate(); return; }
  if (updateRunning) {
   if (manual) { updateRequested = true; updateMessage("正在检查更新…"); }
   return;
  }
  SharedPreferences preferences = getSharedPreferences("app_updates", MODE_PRIVATE);
  long now = System.currentTimeMillis();
  long previous = preferences.getLong("last_check", 0);
  if (!manual && now >= previous && now - previous < 86_400_000L) return;
  String repository = AppUpdates.repository(this);
  if (repository.isEmpty()) {
   if (manual) updateMessage("更新源尚未配置");
   return;
  }
  preferences.edit().putLong("last_check", now).apply();
  updateRunning = true;
  updateRequested = manual;
  if (manual) updateMessage("正在检查更新…");
  String installed = installedVersion();
  new Thread(() -> {
   try {
    AppUpdates.Release release = AppUpdates.latest(repository, installed);
    runOnUiThread(() -> finishUpdateCheck(release, false));
   } catch (Exception e) {
    runOnUiThread(() -> finishUpdateCheck(null, true));
   }
  }, "app-update-check").start();
 }

 private void finishUpdateCheck(AppUpdates.Release release, boolean failed) {
  updateRunning = false;
  if (isFinishing() || isDestroyed()) return;
  if (release != null) {
   pendingUpdate = release;
   showPendingUpdate();
  } else if (updateRequested && updateResumed) {
   updateMessage(failed ? "暂时无法检查更新，请稍后重试" : "已是最新版本");
  }
 }

 private void showPendingUpdate() {
  if (!updateResumed || pendingUpdate == null) return;
  AppUpdates.Release release = pendingUpdate;
  pendingUpdate = null;
  LinearLayout body = column();
  TextView badge = UiKit.pill(this, "当前版本 " + installedVersion() + "  →  " + release.tag(),
   accent, UiKit.tint(UiKit.BRAND));
  LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-2, -2);
  bp.bottomMargin = dp(10);
  body.addView(badge, bp);
  if (!release.notes().trim().isEmpty()) {
   ScrollView scroll = new ScrollView(this);
   scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
   scroll.setBackground(UiKit.outlined(this, UiKit.SURFACE_2, 18, UiKit.LINE));
   scroll.setPadding(dp(14), dp(12), dp(14), dp(12));
   TextView notes = UiKit.label(this, release.notes(), 14, ink, 400);
   notes.setLineSpacing(0, 1.3f);
   scroll.addView(notes);
   // Let the notes viewport shrink first so the two actions remain visible.
   body.addView(scroll, new LinearLayout.LayoutParams(-1, -2, 1));
  }
  Dialog panel = UiKit.sheet(this, "发现新版本", body);
  LinearLayout actions = UiKit.row(this);
  LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, -2);
  ap.topMargin = dp(14);
  actions.addView(UiKit.action(this, "稍后", false, panel::dismiss),
   new LinearLayout.LayoutParams(0, dp(48), 1));
  Button download = UiKit.primary(this, "前往下载", () -> {
   try {
    startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(release.downloadUrl())));
    panel.dismiss();
   } catch (ActivityNotFoundException e) {
    updateMessage("未找到可以打开下载链接的浏览器");
   }
  });
  LinearLayout.LayoutParams dpLp = new LinearLayout.LayoutParams(0, dp(48), 1.4f);
  dpLp.setMarginStart(dp(10));
  actions.addView(download, dpLp);
  body.addView(actions, ap);
  panel.show();
 }

 private void updateMessage(String message) { Toast.makeText(this, message, Toast.LENGTH_SHORT).show(); }

 private void addCopyRow(LinearLayout group, String label, String number, String suffix, boolean first) {
  if (!first) group.addView(UiKit.divider(this));
  ImageButton copyBtn = UiKit.iconButton(this, Glyph.Shape.COPY, "复制" + label, () -> {
   ClipboardManager clipboard = getSystemService(ClipboardManager.class);
   clipboard.setPrimaryClip(ClipData.newPlainText(label, number));
   if (Build.VERSION.SDK_INT < 33) Toast.makeText(this, "已复制" + label, Toast.LENGTH_SHORT).show();
  });
  group.addView(UiKit.row(this, null, 0, label + "：" + number, suffix.isEmpty() ? null : suffix, copyBtn,
   copyBtn::performClick));
 }

 private void manageTables() {
  LinearLayout body = column();
  LinearLayout savedRows = column();
  final Dialog[] panel = new Dialog[1];

  LinearLayout actions = UiKit.group(this);
  actions.setBackground(UiKit.outlined(this, UiKit.SURFACE_2, 22, UiKit.LINE));
  actions.addView(UiKit.row(this, Glyph.Shape.BOOKMARK, UiKit.BRAND, "保存当前课表",
   "存档到本地课表库", UiKit.chevron(this), () -> {
    LinearLayout fields = column();
    fields.addView(UiKit.fieldLabel(this, "课表名称"));
    EditText input = UiKit.input(this, "例如：大二上学期", "", 1);
    fields.addView(input);
    UiKit.prompt(this, "保存到课表库", fields, "保存", () -> {
     String title = input.getText().toString().trim();
     try { LocalTables.saveNamed(this, title.isEmpty() ? "我的课表" : title, repo.raw); }
     catch (Exception e) { throw new IllegalArgumentException("保存失败"); }
     populateSavedTables(savedRows, panel[0]);
    }, null, null).show();
   }));
  actions.addView(UiKit.divider(this));
  actions.addView(UiKit.row(this, Glyph.Shape.PLUS, 0xff408d86, "新建空白课表",
   "保留当前作息时间", UiKit.chevron(this), () -> {
    try {
     if (!preview) LocalTables.saveNamed(this, "新建前备份 " + System.currentTimeMillis(), repo.raw);
     org.json.JSONObject empty = LocalTables.blank(School.current(this));
     if (repo.raw.has("periods")) empty.put("periods", repo.raw.getJSONArray("periods"));
     ScheduleRepository.parse(empty).save(this);
     loadRepo();
     findCurrentWeek();
     panel[0].dismiss();
     render();
    } catch (Exception e) {
     Toast.makeText(this, "新建失败", Toast.LENGTH_SHORT).show();
    }
   }));
  actions.addView(UiKit.divider(this));
  actions.addView(UiKit.row(this, Glyph.Shape.EXPORT, 0xff5384b1, "导出当前课表",
   "保存为 JSON 文件", UiKit.chevron(this), () -> {
    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json")
     .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "课间课表.json");
    startActivityForResult(i, 31);
   }));
  actions.addView(UiKit.divider(this));
  actions.addView(UiKit.row(this, Glyph.Shape.IMPORT, 0xff8b71cb, "导入课表文件",
   "从 JSON 文件恢复", UiKit.chevron(this), () ->
    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/json")
     .addCategory(Intent.CATEGORY_OPENABLE), 32)));
  body.addView(actions);

  body.addView(UiKit.sectionTitle(this, "已保存的课表"));
  body.addView(savedRows);
  ScrollView scroll = new ScrollView(this);
  scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
  scroll.addView(body);
  panel[0] = UiKit.sheet(this, "课表管理", scroll);
  populateSavedTables(savedRows, panel[0]);
  panel[0].show();
 }

 private void populateSavedTables(LinearLayout rows, Dialog panel) {
  rows.removeAllViews();
  LinearLayout group = UiKit.group(this);
  group.setBackground(UiKit.outlined(this, UiKit.SURFACE_2, 22, UiKit.LINE));
  int count = 0;
  for (Map.Entry<String, ?> entry : getSharedPreferences("tables", 0).getAll().entrySet()) {
   try {
    org.json.JSONObject saved = new org.json.JSONObject(String.valueOf(entry.getValue()));
    String title = saved.getString("name");
    String schoolName = School.from(saved.getJSONObject("data")).name;
    String fullName = title + "(" + schoolName + ")";
    if (count++ > 0) group.addView(UiKit.divider(this));
    LinearLayout actions = UiKit.row(this);
    Button switchBtn = UiKit.action(this, "切换", true, () -> {
     try {
      ScheduleRepository incoming = ScheduleRepository.parse(saved.getJSONObject("data"));
      if (!preview) LocalTables.saveNamed(this, "切换前备份 " + System.currentTimeMillis(), repo.raw);
      incoming.save(this);
      incoming.school.select(this);
      loadRepo();
      findCurrentWeek();
      panel.dismiss();
      render();
     } catch (Exception e) {
      Toast.makeText(this, "课表无法读取", Toast.LENGTH_SHORT).show();
     }
    });
    switchBtn.setMinHeight(dp(36));
    switchBtn.setMinimumHeight(dp(36));
    switchBtn.setTextSize(13);
    switchBtn.setPadding(dp(12), dp(4), dp(12), dp(4));
    actions.addView(switchBtn);

    ImageButton deleteBtn = UiKit.iconButton(this, Glyph.Shape.TRASH, "删除" + fullName, () ->
     UiKit.prompt(this, "删除已保存的课表？",
      UiKit.label(this, "删除「" + fullName + "」的保存副本。当前使用的课表会保留。", 15, muted), "删除", () -> {
       LocalTables.deleteNamed(this, entry.getKey());
       populateSavedTables(rows, panel);
      }, null, null).show());
    actions.addView(deleteBtn, new LinearLayout.LayoutParams(dp(40), dp(40)));
    group.addView(UiKit.row(this, Glyph.Shape.TABLE, 0xff408d86, title, schoolName, actions, switchBtn::performClick));
   } catch (Exception ignored) {}
  }
  if (count == 0) {
   rows.addView(UiKit.empty(this, Glyph.Shape.TABLE, "暂无保存的课表", "点击上方「保存当前课表」即可备份"));
  } else {
   rows.addView(group);
  }
 }

 @Override protected void onActivityResult(int request, int result, Intent intent) {
  super.onActivityResult(request, result, intent);
  if (result != RESULT_OK || intent == null || intent.getData() == null) return;
  if (request == 33) { saveCustomAvatar(intent.getData()); return; }
  try {
   if (request == 31) {
    org.json.JSONObject copy = new org.json.JSONObject(repo.raw.toString());
    copy.remove("profile");
    try (java.io.OutputStream out = getContentResolver().openOutputStream(intent.getData())) {
     if (out == null) throw new Exception();
     out.write(copy.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    Toast.makeText(this, "已导出", Toast.LENGTH_SHORT).show();
   } else if (request == 32) {
    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
    try (java.io.InputStream in = getContentResolver().openInputStream(intent.getData())) {
     if (in == null) throw new Exception();
     byte[] bytes = new byte[8192];
     int n;
     while ((n = in.read(bytes)) != -1) {
      out.write(bytes, 0, n);
      if (out.size() > 5_000_000) throw new Exception();
     }
    }
    ScheduleRepository incoming = ScheduleRepository.parse(new org.json.JSONObject(out.toString("UTF-8")));
    if (!preview) LocalTables.saveNamed(this, "文件导入前备份 " + System.currentTimeMillis(), repo.raw);
    incoming.save(this);
    incoming.school.select(this);
    loadRepo();
    findCurrentWeek();
    Reminders.schedule(this);
    render();
   }
  } catch (Exception e) {
   Toast.makeText(this, "文件无效或保存失败，原课表已保留", Toast.LENGTH_LONG).show();
  }
 }

 @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
  super.onRequestPermissionsResult(request, permissions, results);
  if (request == 23) Reminders.schedule(this);
  if (request == 22) {
   boolean granted = results.length > 0 && results[0] == android.content.pm.PackageManager.PERMISSION_GRANTED;
   if (granted) Reminders.enable(this, true);
   else {
    Reminders.prefs(this).edit().putBoolean("enabled", false).apply();
    Reminders.schedule(this);
    Toast.makeText(this, "未开启通知权限，课程提醒保持关闭", Toast.LENGTH_SHORT).show();
   }
   render();
  }
 }
}
