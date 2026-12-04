package cn.kejian;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.text.*;
import android.view.*;
import android.view.animation.PathInterpolator;
import android.widget.*;
import org.json.*;
import java.io.File;
import java.util.*;

final class NotesView extends LinearLayout {
 private final Activity activity;
 private final SharedPreferences prefs;
 private final LinearLayout cards, filterChips;
 private final EditText search;
 private final ImageButton clearSearch, layoutButton;
 private boolean grid;
 private boolean dragTargetSeen;
 private final Set<String> selected = new HashSet<>();
 private LinearLayout selectionBar;
 private final Map<String, View> cardViews = new HashMap<>();
 private String section = "备忘", labelFilter = "", typeFilter = "全部";
 private int colorFilter = -1;
 private static final int[] COLORS = {0, 0xfffd8263, 0xffffc93e, 0xff04bb9d, 0xff07aefc, 0xffa25bff, 0xfff673a9};
 private static final String[] COLOR_NAMES = {"默认", "橙色", "黄色", "绿色", "青色", "紫色", "粉色"};

 NotesView(Activity activity) {
  super(activity);
  setOnClickListener(v -> clearSelection());
  this.activity = activity;
  setOrientation(VERTICAL);
  prefs = activity.getSharedPreferences("notes", 0);
  grid = prefs.getBoolean("grid", true);

  // Floating Keep-style search pill.
  LinearLayout toolbar = UiKit.row(activity);
  toolbar.setPadding(dp(6), dp(2), dp(6), dp(2));
  toolbar.setMinimumHeight(dp(52));
  toolbar.setBackground(UiKit.outlined(activity, UiKit.SURFACE, 26, UiKit.LINE));
  toolbar.addView(UiKit.iconButton(activity, Glyph.Shape.MENU, "备忘分类", this::sections),
   new LayoutParams(dp(44), dp(44)));

  search = new EditText(activity);
  search.setBackground(null);
  search.setHint("搜索备忘、清单或标签");
  search.setTextColor(UiKit.INK);
  search.setHintTextColor(UiKit.MUTED);
  search.setTextSize(15.5f);
  search.setSingleLine(true);
  search.setIncludeFontPadding(false);
  search.setPadding(dp(4), 0, dp(4), 0);
  GradientDrawable cursor = UiKit.shape(activity, UiKit.accentText(), 1);
  cursor.setSize(dp(2), dp(20));
  search.setTextCursorDrawable(cursor);
  toolbar.addView(search, new LayoutParams(0, dp(44), 1));

  clearSearch = UiKit.iconButton(activity, Glyph.Shape.CLOSE, "清除搜索", () -> search.setText(""));
  clearSearch.setVisibility(View.GONE);
  toolbar.addView(clearSearch, new LayoutParams(dp(40), dp(40)));

  layoutButton = UiKit.iconButton(activity, grid ? Glyph.Shape.ROWS : Glyph.Shape.GRID, "切换单列和双列", () -> {});
  layoutButton.setOnClickListener(v -> {
   grid = !grid;
   prefs.edit().putBoolean("grid", grid).apply();
   layoutButton.setImageDrawable(new Glyph(activity, grid ? Glyph.Shape.ROWS : Glyph.Shape.GRID, UiKit.INK, 22));
   refresh();
  });
  toolbar.addView(layoutButton, new LayoutParams(dp(44), dp(44)));
  addView(toolbar);

  // Horizontal scrollable filter chip strip.
  HorizontalScrollView chipScroll = new HorizontalScrollView(activity);
  chipScroll.setHorizontalScrollBarEnabled(false);
  chipScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
  filterChips = UiKit.row(activity);
  filterChips.setPadding(0, dp(10), 0, dp(6));
  chipScroll.addView(filterChips);
  addView(chipScroll);

  selectionBar = UiKit.row(activity);
  selectionBar.setPadding(dp(8), dp(4), dp(8), dp(4));
  LayoutParams sbp = new LayoutParams(-1, -2);
  sbp.topMargin = dp(4);
  sbp.bottomMargin = dp(4);
  addView(selectionBar, sbp);

  cards = UiKit.col(activity);
  addView(cards, new LayoutParams(-1, -2));

  search.addTextChangedListener(new TextWatcher() {
   public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
   public void onTextChanged(CharSequence s, int start, int before, int count) {
    clearSearch.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE);
    refresh();
   }
   public void afterTextChanged(Editable e) {}
  });
  setFocusableInTouchMode(true);
  requestFocus();
  rebuildChips();
  refresh();
 }

 @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
  int max = dp(1080);
  if (UiKit.wide(getContext()) && MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED
      && MeasureSpec.getSize(widthMeasureSpec) > max) {
   widthMeasureSpec = MeasureSpec.makeMeasureSpec(max, MeasureSpec.getMode(widthMeasureSpec));
  }
  super.onMeasure(widthMeasureSpec, heightMeasureSpec);
 }

 private int dp(float n) { return UiKit.dp(activity, n); }

 private void rebuildChips() {
  filterChips.removeAllViews();
  if (!"备忘".equals(section) || !labelFilter.isEmpty()) {
   String active = !labelFilter.isEmpty() ? labelFilter + " ×" : section + " ×";
   addFilterChip(UiKit.chip(activity, active, true, () -> {
    section = "备忘";
    labelFilter = "";
    rebuildChips();
    refresh();
   }));
  }
  for (String type : new String[]{"全部", "文字", "清单", "图片", "绘图"}) {
   addFilterChip(UiKit.chip(activity, type, type.equals(typeFilter), () -> {
    typeFilter = type;
    rebuildChips();
    refresh();
   }));
  }
  String colorLabel = colorFilter < 0 ? "颜色筛选" : COLOR_NAMES[colorFilter];
  addFilterChip(UiKit.chip(activity, colorLabel, colorFilter >= 0, this::filters));
 }

 private void addFilterChip(View chip) {
  LayoutParams lp = new LayoutParams(-2, -2);
  lp.setMarginEnd(dp(8));
  filterChips.addView(chip, lp);
 }

 private boolean createOpen;
 private ValueAnimator createMotion;
 private Runnable closeCreate;

 boolean dismissCreateMenu() {
  if (!createOpen) return false;
  closeCreate.run();
  return true;
 }

 void attachCreateMenu(FrameLayout overlay) {
  int size = dp(58), margin = dp(16);
  LinearLayout menu = UiKit.group(activity);
  menu.setBackground(UiKit.outlined(activity, UiKit.SURFACE, 22, UiKit.LINE));
  UiKit.lift(menu, 10);
  menu.setVisibility(View.GONE);
  FrameLayout.LayoutParams panel = new FrameLayout.LayoutParams(dp(188), -2, Gravity.BOTTOM | Gravity.END);
  panel.setMargins(margin, 0, margin, margin + size + dp(10));
  overlay.addView(menu, panel);

  FrameLayout button = new FrameLayout(activity);
  ImageView symbol = new ImageView(activity);
  Glyph plusGlyph = new Glyph(activity, Glyph.Shape.PLUS, UiKit.ON_BRAND, 26);
  symbol.setImageDrawable(plusGlyph);
  symbol.setScaleType(ImageView.ScaleType.CENTER);
  symbol.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
  button.addView(symbol, new FrameLayout.LayoutParams(-1, -1));
  button.setContentDescription("新建备忘");
  FrameLayout.LayoutParams anchor = new FrameLayout.LayoutParams(size, size, Gravity.BOTTOM | Gravity.END);
  anchor.setMargins(margin, 0, margin, margin);
  overlay.addView(button, anchor);

  int closedFill = UiKit.BRAND_FILL;
  int openFill = UiKit.SURFACE_2;
  int closedInk = UiKit.ON_BRAND;
  int openInk = UiKit.INK;
  GradientDrawable tile = UiKit.shape(activity, closedFill, 18);
  button.setBackground(tile);
  UiKit.lift(button, UiKit.dark ? 4 : 8);
  UiKit.pressable(button, .93f);

  ArgbEvaluator colors = new ArgbEvaluator();
  final float[] position = {0};
  java.util.function.Consumer<Boolean> toggle = open -> {
   createOpen = open;
   if (createMotion != null) createMotion.cancel();
   if (open) menu.setVisibility(View.VISIBLE);
   button.setContentDescription(open ? "关闭新建菜单" : "新建备忘");
   createMotion = ValueAnimator.ofFloat(position[0], open ? 1 : 0);
   createMotion.setDuration(260);
   createMotion.setInterpolator(new PathInterpolator(.22f, .72f, .25f, 1f));
   createMotion.addUpdateListener(frame -> {
    float t = (Float) frame.getAnimatedValue();
    position[0] = t;
    float outer = 1 - .12f * t;
    button.setScaleX(outer);
    button.setScaleY(outer);
    tile.setColor((Integer) colors.evaluate(t, closedFill, openFill));
    plusGlyph.color((Integer) colors.evaluate(t, closedInk, openInk));
    symbol.setRotation(45f * t);
    menu.setAlpha(t);
    menu.setTranslationY(dp(12) * (1 - t));
    if (t == 0 && !createOpen) menu.setVisibility(View.GONE);
   });
   createMotion.start();
  };
  closeCreate = () -> toggle.accept(false);
  button.setOnClickListener(v -> toggle.accept(!createOpen));

  String[] types = {"文字", "清单", "绘图", "图片", "拍照"};
  String[] labels = {"新建备忘", "新建清单", "绘图", "选择图片", "拍照"};
  Glyph.Shape[] icons = {Glyph.Shape.TEXT, Glyph.Shape.CHECKLIST, Glyph.Shape.DRAW, Glyph.Shape.IMAGE, Glyph.Shape.CAMERA};
  int[] tones = {UiKit.BRAND, 0xff408d86, 0xffa25bff, 0xfffd8263, 0xff07aefc};
  for (int i = 0; i < types.length; i++) {
   if (i > 0) menu.addView(UiKit.divider(activity));
   String type = types[i];
   LinearLayout row = UiKit.row(activity, icons[i], tones[i], labels[i], null, null, () -> {
    closeCreate.run();
    activity.startActivity(new Intent(activity, NoteEditorActivity.class).putExtra("create", type));
   });
   row.setMinimumHeight(dp(48));
   menu.addView(row);
  }
 }

 private void sections() {
  LinearLayout body = UiKit.col(activity);
  LinearLayout mainGroup = UiKit.group(activity);
  mainGroup.setBackground(UiKit.outlined(activity, UiKit.SURFACE_2, 22, UiKit.LINE));
  ScrollView list = new ScrollView(activity);
  list.setOverScrollMode(View.OVER_SCROLL_NEVER);
  list.addView(body);
  Dialog dialog = UiKit.sheet(activity, "备忘分类", list);

  String[] keys = {"备忘", "归档", "回收站"};
  Glyph.Shape[] keyIcons = {Glyph.Shape.TEXT, Glyph.Shape.ARCHIVE, Glyph.Shape.TRASH};
  for (int i = 0; i < keys.length; i++) {
   if (i > 0) mainGroup.addView(UiKit.divider(activity));
   String key = keys[i];
   boolean active = key.equals(section) && labelFilter.isEmpty();
   mainGroup.addView(UiKit.row(activity, keyIcons[i], UiKit.BRAND, key, null,
    active ? UiKit.glyph(activity, Glyph.Shape.CHECK, UiKit.accentText(), 18) : null, () -> {
     section = key;
     labelFilter = "";
     dialog.dismiss();
     rebuildChips();
     refresh();
    }));
  }
  body.addView(mainGroup);

  Set<String> labels = new TreeSet<>(prefs.getStringSet("labels", Collections.emptySet()));
  if (!labels.isEmpty()) {
   body.addView(UiKit.sectionTitle(activity, "标签"));
   LinearLayout labelGroup = UiKit.group(activity);
   labelGroup.setBackground(UiKit.outlined(activity, UiKit.SURFACE_2, 22, UiKit.LINE));
   int idx = 0;
   for (String label : labels) {
    if (idx++ > 0) labelGroup.addView(UiKit.divider(activity));
    labelGroup.addView(UiKit.option(activity, label, label.equals(labelFilter), () -> {
     section = "备忘";
     labelFilter = label;
     dialog.dismiss();
     rebuildChips();
     refresh();
    }));
   }
   body.addView(labelGroup);
  }

  Button addLabel = UiKit.tonal(activity, "创建新标签", () -> {
   LinearLayout fields = UiKit.col(activity);
   fields.addView(UiKit.fieldLabel(activity, "标签名称"));
   EditText input = UiKit.input(activity, "输入标签名称", "", 1);
   fields.addView(input);
   UiKit.prompt(activity, "创建标签", fields, "创建", () -> {
    String value = input.getText().toString().trim();
    if (value.isEmpty()) throw new IllegalArgumentException("请输入标签名称");
    Set<String> updated = new HashSet<>(prefs.getStringSet("labels", Collections.emptySet()));
    updated.add(value);
    prefs.edit().putStringSet("labels", updated).apply();
    dialog.dismiss();
   }, null, null).show();
  });
  LayoutParams lp = new LayoutParams(-1, dp(48));
  lp.topMargin = dp(14);
  body.addView(addLabel, lp);
  dialog.show();
 }

 private void filters() {
  LinearLayout body = UiKit.col(activity);
  ScrollView list = new ScrollView(activity);
  list.setOverScrollMode(View.OVER_SCROLL_NEVER);
  list.addView(body);
  Dialog dialog = UiKit.sheet(activity, "筛选备忘", list);

  body.addView(UiKit.sectionTitle(activity, "类型"));
  LinearLayout typeGroup = UiKit.group(activity);
  typeGroup.setBackground(UiKit.outlined(activity, UiKit.SURFACE_2, 22, UiKit.LINE));
  String[] types = {"全部", "文字", "清单", "图片", "绘图"};
  for (int i = 0; i < types.length; i++) {
   if (i > 0) typeGroup.addView(UiKit.divider(activity));
   String type = types[i];
   typeGroup.addView(UiKit.option(activity, type, type.equals(typeFilter), () -> {
    typeFilter = type;
    dialog.dismiss();
    rebuildChips();
    refresh();
   }));
  }
  body.addView(typeGroup);

  body.addView(UiKit.sectionTitle(activity, "颜色"));
  LinearLayout colorGroup = UiKit.group(activity);
  colorGroup.setBackground(UiKit.outlined(activity, UiKit.SURFACE_2, 22, UiKit.LINE));
  colorGroup.addView(UiKit.option(activity, "所有颜色", colorFilter < 0, () -> {
   colorFilter = -1;
   dialog.dismiss();
   rebuildChips();
   refresh();
  }));
  for (int i = 0; i < COLORS.length; i++) {
   final int value = i;
   colorGroup.addView(UiKit.divider(activity));
   int fill = i == 0 ? UiKit.SURFACE : COLORS[i];
   LinearLayout row = UiKit.row(activity);
   row.setMinimumHeight(dp(50));
   row.setPadding(dp(12), dp(6), dp(12), dp(6));
   row.setBackground(UiKit.ripple(activity, value == colorFilter ? UiKit.tint(UiKit.BRAND) : Color.TRANSPARENT, 16));
   row.addView(UiKit.swatch(activity, fill, 24, value == colorFilter));
   TextView name = UiKit.label(activity, COLOR_NAMES[i], 15.5f,
    value == colorFilter ? UiKit.accentText() : UiKit.INK, value == colorFilter ? 700 : 500);
   name.setPadding(dp(12), 0, 0, 0);
   row.addView(name, new LayoutParams(0, -2, 1));
   row.setOnClickListener(v -> {
    colorFilter = value;
    dialog.dismiss();
    rebuildChips();
    refresh();
   });
   colorGroup.addView(row);
  }
  body.addView(colorGroup);

  Button clearBtn = UiKit.action(activity, "清除所有筛选", false, () -> {
   typeFilter = "全部";
   colorFilter = -1;
   labelFilter = "";
   dialog.dismiss();
   rebuildChips();
   refresh();
  });
  LayoutParams cp = new LayoutParams(-1, dp(46));
  cp.topMargin = dp(10);
  body.addView(clearBtn, cp);
  dialog.show();
 }

 private List<JSONObject> read() {
  List<JSONObject> notes = new ArrayList<>();
  for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
   if (!entry.getKey().startsWith("note.") || !(entry.getValue() instanceof String)) continue;
   try { notes.add(new JSONObject((String) entry.getValue())); } catch (JSONException ignored) {}
  }
  notes.sort(Comparator.comparingLong((JSONObject n) -> n.optLong("order", Long.MIN_VALUE))
   .thenComparing(Comparator.comparingLong((JSONObject n) -> n.optLong("updated")).reversed()));
  return notes;
 }

 private void refresh() {
  cards.removeAllViews();
  cardViews.clear();
  updateSelection();
  String query = search.getText().toString().trim().toLowerCase(Locale.ROOT);
  List<JSONObject> pinned = new ArrayList<>(), other = new ArrayList<>();
  for (JSONObject note : read()) {
   if (!section.equals(note.optString("section", "备忘"))) continue;
   if (colorFilter >= 0 && colorFilter != note.optInt("color")) continue;
   if (!labelFilter.isEmpty() && !Arrays.asList(note.optString("labels").split("、")).contains(labelFilter)) continue;
   JSONArray media = note.optJSONArray("images");
   boolean images = media != null && media.length() > 0;
   if (typeFilter.equals("清单") && !note.optBoolean("checklist")) continue;
   if (typeFilter.equals("图片") && !images) continue;
   if (typeFilter.equals("绘图") && !note.optBoolean("drawing")) continue;
   if (typeFilter.equals("文字") && (note.optBoolean("checklist") || images)) continue;
   if (!(note.optString("title") + " " + preview(note) + " " + note.optString("labels"))
       .toLowerCase(Locale.ROOT).contains(query)) continue;
   (section.equals("备忘") && note.optBoolean("pinned") ? pinned : other).add(note);
  }
  if (!section.equals("备忘")) heading(section);
  if (!pinned.isEmpty()) { heading("已置顶"); group(pinned); }
  if (!other.isEmpty()) { if (!pinned.isEmpty()) heading("其他"); group(other); }
  if (pinned.isEmpty() && other.isEmpty()) {
   String emptyTitle = query.isEmpty() ? "暂无" + section : "没有找到匹配的备忘";
   String emptyHint = query.isEmpty() && "备忘".equals(section) ? "点右下角的加号新建一条" : null;
   cards.addView(UiKit.empty(activity, Glyph.Shape.TEXT, emptyTitle, emptyHint));
  }
 }

 private void heading(String title) {
  TextView line = UiKit.label(activity, title, 12.5f, UiKit.MUTED, 600);
  line.setPadding(dp(4), dp(14), dp(4), dp(6));
  cards.addView(line);
 }

 private String preview(JSONObject note) {
  if (!note.optBoolean("checklist")) return note.optString("body");
  StringJoiner text = new StringJoiner("\n");
  JSONArray list = note.optJSONArray("items");
  if (list != null) {
   for (int i = 0; i < list.length(); i++) {
    JSONObject item = list.optJSONObject(i);
    if (item != null) text.add((item.optBoolean("done") ? "☑ " : "☐ ") + item.optString("text"));
   }
  }
  return text.toString();
 }

 private void group(List<JSONObject> notes) {
  int widthDp = activity.getResources().getConfiguration().screenWidthDp;
  int cols = !grid ? 1 : (widthDp >= 960 ? 4 : (widthDp >= 640 ? 3 : 2));
  LinearLayout row = new LinearLayout(activity);
  LinearLayout[] columns = new LinearLayout[cols];
  for (int c = 0; c < cols; c++) {
   columns[c] = UiKit.col(activity);
   row.addView(columns[c], new LayoutParams(0, -2, 1));
  }
  cards.addView(row);

  for (int i = 0; i < notes.size(); i++) {
   JSONObject note = notes.get(i);
   LinearLayout card = UiKit.col(activity);
   card.setPadding(dp(14), dp(14), dp(14), dp(14));
   int colorIdx = note.optInt("color");
   card.setBackground(UiKit.outlined(activity, color(colorIdx), 20, cardStroke(colorIdx, false)));
   LayoutParams lp = new LayoutParams(-1, -2);
   int gap = dp(5);
   lp.setMargins(gap, gap, gap, gap);
   columns[i % cols].addView(card, lp);

   JSONArray images = note.optJSONArray("images");
   if (images != null && images.length() > 0) {
    ImageView image = new ImageView(activity);
    image.setAdjustViewBounds(true);
    image.setScaleType(ImageView.ScaleType.CENTER_CROP);
    image.setMaxHeight(dp(180));
    image.setOutlineProvider(new ViewOutlineProvider() {
     @Override public void getOutline(View view, Outline outline) {
      outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(14));
     }
    });
    image.setClipToOutline(true);
    try {
     File file = new File(activity.getFilesDir(), "note-media/" + images.optString(0));
     BitmapFactory.Options options = new BitmapFactory.Options();
     options.inSampleSize = 4;
     image.setImageBitmap(BitmapFactory.decodeFile(file.getPath(), options));
    } catch (RuntimeException ignored) {}
    LayoutParams imgLp = new LayoutParams(-1, -2);
    imgLp.bottomMargin = dp(8);
    card.addView(image, imgLp);
   }

   String title = note.optString("title");
   boolean isPinned = note.optBoolean("pinned");
   if (!title.isEmpty() || isPinned) {
    LinearLayout headRow = UiKit.row(activity);
    if (!title.isEmpty()) {
     TextView name = UiKit.label(activity, title, 16, UiKit.INK, 700);
     name.setMaxLines(6);
     name.setEllipsize(TextUtils.TruncateAt.END);
     headRow.addView(name, new LayoutParams(0, -2, 1));
    } else {
     headRow.addView(new View(activity), new LayoutParams(0, 1, 1));
    }
    if (isPinned) {
     ImageView pin = UiKit.glyph(activity, Glyph.Shape.PIN_FILLED, UiKit.MUTED, 14);
     LayoutParams pp = new LayoutParams(dp(14), dp(14));
     pp.setMarginStart(dp(6));
     headRow.addView(pin, pp);
    }
    LayoutParams hp = new LayoutParams(-1, -2);
    hp.bottomMargin = dp(4);
    card.addView(headRow, hp);
   }

   if (note.optBoolean("checklist")) {
    JSONArray list = note.optJSONArray("items");
    if (list != null) {
     int shown = Math.min(6, list.length());
     for (int j = 0; j < shown; j++) {
      JSONObject item = list.optJSONObject(j);
      if (item == null) continue;
      boolean done = item.optBoolean("done");
      LinearLayout itemRow = UiKit.row(activity);
      itemRow.setPadding(0, dp(2), 0, dp(2));
      ImageView check = UiKit.glyph(activity, done ? Glyph.Shape.CHECK_ON : Glyph.Shape.CHECK_OFF,
       done ? UiKit.accentText() : UiKit.MUTED, 14);
      LayoutParams cp = new LayoutParams(dp(14), dp(14));
      cp.setMarginEnd(dp(6));
      itemRow.addView(check, cp);
      TextView itemText = UiKit.label(activity, item.optString("text"), 13.5f,
       done ? UiKit.MUTED : UiKit.INK_2, 400);
      itemText.setMaxLines(2);
      itemText.setEllipsize(TextUtils.TruncateAt.END);
      if (done) itemText.setPaintFlags(itemText.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
      itemRow.addView(itemText, new LayoutParams(0, -2, 1));
      card.addView(itemRow);
     }
     if (list.length() > shown) {
      TextView more = UiKit.label(activity, "+ " + (list.length() - shown) + " 项", 12, UiKit.MUTED, 500);
      more.setPadding(0, dp(3), 0, 0);
      card.addView(more);
     }
    }
   } else {
    String bodyText = note.optString("body");
    if (!bodyText.isEmpty()) {
     TextView body = UiKit.label(activity, bodyText, 13.5f, UiKit.INK_2, 400);
     body.setLineSpacing(0, 1.3f);
     body.setMaxLines(16);
     body.setEllipsize(TextUtils.TruncateAt.END);
     card.addView(body);
    }
   }

   String labelsRaw = note.optString("labels");
   if (!labelsRaw.isEmpty()) {
    LinearLayout labelRow = UiKit.row(activity);
    labelRow.setPadding(0, dp(8), 0, 0);
    int pillCount = 0;
    String[] parts = labelsRaw.split("、");
    for (String part : parts) {
     if (part.isEmpty()) continue;
     if (pillCount >= 3) {
      labelRow.addView(UiKit.label(activity, "+" + (parts.length - pillCount), 11, UiKit.MUTED, 500));
      break;
     }
     TextView tag = UiKit.label(activity, part, 11, UiKit.INK_2, 500);
     tag.setPadding(dp(8), dp(2), dp(8), dp(2));
     tag.setBackground(UiKit.shape(activity, UiKit.alpha(UiKit.INK, UiKit.dark ? .12f : .06f), 8));
     LayoutParams tp = new LayoutParams(-2, -2);
     tp.setMarginEnd(dp(4));
     labelRow.addView(tag, tp);
     pillCount++;
    }
    if (pillCount > 0) card.addView(labelRow);
   }

   String id = note.optString("id");
   card.setTag(colorIdx);
   cardViews.put(id, card);
   card.setOnLongClickListener(v -> {
    if (section.equals("回收站")) { trashActions(note); return true; }
    selected.clear();
    selected.add(id);
    updateSelection();
    markCards();
    card.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    dragTargetSeen = false;
    if (!card.startDragAndDrop(ClipData.newPlainText("note", id), new View.DragShadowBuilder(card), id, 0)) {
     swapFeedback(card, "未能开始拖动");
    }
    return true;
   });
   card.setOnDragListener((v, event) -> {
    if (!(event.getLocalState() instanceof String)) return false;
    String dragged = (String) event.getLocalState();
    if (event.getAction() == DragEvent.ACTION_DRAG_ENTERED && !dragged.equals(id)) {
     dragTargetSeen = true;
     card.animate().scaleX(1.025f).scaleY(1.025f).setDuration(100).start();
    }
    if (event.getAction() == DragEvent.ACTION_DRAG_EXITED || event.getAction() == DragEvent.ACTION_DRAG_ENDED) {
     card.animate().scaleX(1).scaleY(1).setDuration(120).start();
    }
    if (event.getAction() == DragEvent.ACTION_DROP) {
     if (dragged.equals(id)) return false;
     if (!reorder(dragged, id)) swapFeedback(card, "只能交换同一分组的备忘");
     return true;
    }
    if (event.getAction() == DragEvent.ACTION_DRAG_ENDED && dragged.equals(id) && dragTargetSeen && !event.getResult()) {
     swapFeedback(card, "未交换位置");
    }
    return true;
   });
   card.setOnClickListener(v -> {
    if (!selected.isEmpty()) {
     boolean same = selected.contains(id);
     selected.clear();
     if (!same) selected.add(id);
     updateSelection();
     markCards();
    } else if (section.equals("回收站")) {
     trashActions(note);
    } else {
     edit(note, note.optBoolean("checklist"));
    }
   });
   markCards();
  }
 }

 void clearSelection() {
  if (selected.isEmpty()) return;
  selected.clear();
  updateSelection();
  markCards();
 }

 private void swapFeedback(View card, String message) {
  card.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
  Toast.makeText(activity, message, Toast.LENGTH_SHORT).show();
 }

 private boolean reorder(String moved, String target) {
  List<JSONObject> all = read();
  int from = -1, to = -1;
  for (int i = 0; i < all.size(); i++) {
   String id = all.get(i).optString("id");
   if (moved.equals(id)) from = i;
   if (target.equals(id)) to = i;
  }
  if (from < 0 || to < 0 || all.get(from).optBoolean("pinned") != all.get(to).optBoolean("pinned")) return false;
  Collections.swap(all, from, to);
  SharedPreferences.Editor editor = prefs.edit();
  for (int i = 0; i < all.size(); i++) {
   JSONObject note = all.get(i);
   try {
    note.put("order", i);
    editor.putString("note." + note.optString("id"), note.toString());
   } catch (JSONException ignored) {}
  }
  editor.apply();
  post(this::refresh);
  return true;
 }

 private int cardStroke(int colorIdx, boolean isSelected) {
  if (isSelected) return UiKit.accentText();
  if (colorIdx > 0 && colorIdx < COLORS.length) return UiKit.alpha(COLORS[colorIdx], .32f);
  return UiKit.LINE;
 }

 private void markCards() {
  for (Map.Entry<String, View> entry : cardViews.entrySet()) {
   View card = entry.getValue();
   if (card.getBackground() instanceof GradientDrawable) {
    GradientDrawable background = (GradientDrawable) card.getBackground();
    boolean isSelected = selected.contains(entry.getKey());
    int colorIdx = card.getTag() instanceof Integer ? (Integer) card.getTag() : 0;
    background.setStroke(dp(isSelected ? 2.5f : 1), cardStroke(colorIdx, isSelected));
   }
  }
 }

 private void batch(java.util.function.Consumer<JSONObject> edit) {
  for (JSONObject note : read()) {
   if (selected.contains(note.optString("id"))) {
    edit.accept(note);
    try { save(note); } catch (JSONException ignored) {}
   }
  }
  selected.clear();
  refresh();
 }

 private void updateSelection() {
  selectionBar.removeAllViews();
  selectionBar.setVisibility(selected.isEmpty() ? View.GONE : View.VISIBLE);
  if (selected.isEmpty()) return;
  selectionBar.setBackground(UiKit.shape(activity, UiKit.tint(UiKit.BRAND), 20));
  selectionBar.addView(UiKit.iconButton(activity, Glyph.Shape.CLOSE, "取消选择", () -> {
   selected.clear();
   refresh();
  }), new LayoutParams(dp(40), dp(40)));
  TextView count = UiKit.label(activity, selected.size() + " 已选", 14.5f, UiKit.accentText(), 700);
  count.setPadding(dp(4), 0, 0, 0);
  selectionBar.addView(count, new LayoutParams(0, -2, 1));

  selectionBar.addView(UiKit.iconButton(activity, Glyph.Shape.PIN, "置顶或取消置顶", () -> {
   boolean all = true;
   for (JSONObject note : read()) {
    if (selected.contains(note.optString("id")) && !note.optBoolean("pinned")) all = false;
   }
   final boolean pin = !all;
   batch(note -> { try { note.put("pinned", pin); } catch (JSONException ignored) {} });
  }), new LayoutParams(dp(40), dp(40)));

  selectionBar.addView(UiKit.iconButton(activity, Glyph.Shape.PALETTE, "修改卡片颜色", () -> {
   LinearLayout list = UiKit.group(activity);
   list.setBackground(UiKit.outlined(activity, UiKit.SURFACE_2, 22, UiKit.LINE));
   Dialog dialog = UiKit.sheet(activity, "卡片颜色", list);
   for (int i = 0; i < COLORS.length; i++) {
    if (i > 0) list.addView(UiKit.divider(activity));
    final int at = i;
    LinearLayout chip = UiKit.row(activity);
    chip.setMinimumHeight(dp(50));
    chip.setPadding(dp(12), dp(6), dp(12), dp(6));
    chip.setBackground(UiKit.ripple(activity, Color.TRANSPARENT, 16));
    chip.addView(UiKit.swatch(activity, i == 0 ? UiKit.SURFACE : COLORS[i], 26, false));
    TextView label = UiKit.label(activity, COLOR_NAMES[i], 15.5f, UiKit.INK, 500);
    label.setPadding(dp(12), 0, 0, 0);
    chip.addView(label, new LayoutParams(0, -2, 1));
    chip.setOnClickListener(v -> {
     dialog.dismiss();
     batch(note -> { try { note.put("color", at); } catch (JSONException ignored) {} });
    });
    list.addView(chip);
   }
   dialog.show();
  }), new LayoutParams(dp(40), dp(40)));

  selectionBar.addView(UiKit.iconButton(activity, Glyph.Shape.LABEL, "添加标签", () -> {
   Set<String> names = new TreeSet<>(prefs.getStringSet("labels", Collections.emptySet()));
   Set<String> chosen = new TreeSet<>();
   LinearLayout body = UiKit.col(activity);
   if (!names.isEmpty()) {
    LinearLayout group = UiKit.group(activity);
    group.setBackground(UiKit.outlined(activity, UiKit.SURFACE_2, 22, UiKit.LINE));
    int idx = 0;
    for (String name : names) {
     if (idx++ > 0) group.addView(UiKit.divider(activity));
     CheckBox box = UiKit.check(new CheckBox(activity));
     box.setText(name);
     box.setOnCheckedChangeListener((v, on) -> { if (on) chosen.add(name); else chosen.remove(name); });
     group.addView(box);
    }
    body.addView(group);
   }
   body.addView(UiKit.fieldLabel(activity, "新标签"));
   EditText input = UiKit.input(activity, "输入新标签名称", "", 1);
   body.addView(input);
   UiKit.prompt(activity, "添加标签", body, "完成", () -> {
    String fresh = input.getText().toString().trim();
    if (!fresh.isEmpty()) { chosen.add(fresh); names.add(fresh); prefs.edit().putStringSet("labels", names).apply(); }
    batch(note -> {
     Set<String> combined = new TreeSet<>(Arrays.asList(note.optString("labels").split("、")));
     combined.remove("");
     combined.addAll(chosen);
     try { note.put("labels", String.join("、", combined)); } catch (JSONException ignored) {}
    });
   }, null, null).show();
  }), new LayoutParams(dp(40), dp(40)));

  selectionBar.addView(UiKit.iconButton(activity, Glyph.Shape.MORE_V, "更多操作", () -> {
   LinearLayout list = UiKit.group(activity);
   list.setBackground(UiKit.outlined(activity, UiKit.SURFACE_2, 22, UiKit.LINE));
   Dialog dialog = UiKit.sheet(activity, "笔记操作", list);
   boolean isArchived = section.equals("归档");
   list.addView(UiKit.row(activity, isArchived ? Glyph.Shape.UNARCHIVE : Glyph.Shape.ARCHIVE, UiKit.BRAND,
    isArchived ? "取消归档" : "归档", null, null, () -> {
     dialog.dismiss();
     batch(note -> { try { note.put("section", isArchived ? "备忘" : "归档"); } catch (JSONException ignored) {} });
    }));
   list.addView(UiKit.divider(activity));
   LinearLayout trashRow = UiKit.row(activity, Glyph.Shape.TRASH, UiKit.DANGER, "移到回收站", null, null, () -> {
    dialog.dismiss();
    batch(note -> {
     try { note.put("previousSection", note.optString("section", "备忘")).put("section", "回收站"); }
     catch (JSONException ignored) {}
    });
   });
   ((TextView) ((LinearLayout) trashRow.getChildAt(1)).getChildAt(0)).setTextColor(UiKit.DANGER);
   list.addView(trashRow);
   dialog.show();
  }), new LayoutParams(dp(40), dp(40)));
 }

 private int color(int index) {
  return index > 0 && index < COLORS.length ? UiKit.tint(COLORS[index]) : UiKit.SURFACE;
 }

 private void trashActions(JSONObject note) {
  LinearLayout body = UiKit.card(activity);
  body.setBackground(UiKit.outlined(activity, UiKit.SURFACE_2, 18, UiKit.LINE));
  String text = preview(note);
  body.addView(UiKit.label(activity, text.isEmpty() ? note.optString("title", "无内容") : text, 15, UiKit.INK, 400));
  UiKit.prompt(activity, "回收站", body, "恢复", () -> {
   updateSection(note, note.optString("previousSection", "备忘"));
  }, "永久删除", () -> UiKit.prompt(activity, "永久删除这条备忘？",
   UiKit.label(activity, "删除后无法恢复。", 15, UiKit.MUTED), "删除", () -> {
    prefs.edit().remove("note." + note.optString("id")).apply();
    refresh();
   }, null, null).show()).show();
 }

 private void updateSection(JSONObject note, String next) {
  try { note.put("previousSection", note.optString("section", "备忘")).put("section", next); save(note); refresh(); }
  catch (JSONException e) { throw new IllegalArgumentException("无法更新备忘"); }
 }

 private void save(JSONObject note) throws JSONException {
  if (!note.has("id")) note.put("id", UUID.randomUUID().toString());
  note.put("updated", System.currentTimeMillis());
  prefs.edit().putString("note." + note.getString("id"), note.toString()).apply();
 }

 private void edit(JSONObject original, boolean checklist) {
  activity.startActivity(new Intent(activity, NoteEditorActivity.class)
   .putExtra("id", original.optString("id")).putExtra("checklist", checklist));
 }
}
