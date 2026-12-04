package cn.kejian;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.*;

public final class NoteEditorActivity extends Activity {
 private JSONObject note;
 private EditText title, body;
 private LinearLayout root, items, media, labelsBar;
 private TextView updatedView;
 private String id, cameraFile;
 private boolean ready;
 private static final int[] COLORS = {0, 0xfffd8263, 0xffffc93e, 0xff04bb9d, 0xff07aefc, 0xffa25bff, 0xfff673a9};
 private static final String[] COLOR_NAMES = {"默认", "橙色", "黄色", "绿色", "青色", "紫色", "粉色"};

 @Override public void onCreate(Bundle state) {
  super.onCreate(state);
  UiKit.apply(this);
  UiKit.systemBars(this);
  id = state == null ? getIntent().getStringExtra("id") : state.getString("id");
  if (id == null || id.isEmpty()) id = UUID.randomUUID().toString();
  try {
   note = new JSONObject(getSharedPreferences("notes", 0).getString("note." + id, "{}"));
   note.put("id", id);
  } catch (JSONException e) {
   finish();
   return;
  }
  if (state != null) cameraFile = state.getString("camera");
  String create = getIntent().getStringExtra("create");
  if (!note.has("checklist")) put("checklist", getIntent().getBooleanExtra("checklist", false) || "清单".equals(create));

  root = UiKit.col(this);
  root.setBackgroundColor(UiKit.BG);
  root.setOnApplyWindowInsetsListener((v, in) -> {
   int pad = dp(16);
   v.setPadding(pad, in.getSystemWindowInsetTop() + dp(8), pad, in.getSystemWindowInsetBottom() + dp(8));
   return in;
  });

  // Top action bar.
  LinearLayout actions = UiKit.row(this);
  actions.setPadding(0, 0, 0, dp(6));
  actions.addView(UiKit.iconButton(this, Glyph.Shape.BACK, "返回", this::finish),
   new LinearLayout.LayoutParams(dp(44), dp(44)));
  actions.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
  boolean isPinned = note.optBoolean("pinned");
  ImageButton pinBtn = UiKit.iconButton(this, isPinned ? Glyph.Shape.PIN_FILLED : Glyph.Shape.PIN,
   isPinned ? "取消固定" : "固定", () -> {
    put("pinned", !note.optBoolean("pinned"));
    save();
    recreate();
   });
  if (isPinned) pinBtn.setImageDrawable(new Glyph(this, Glyph.Shape.PIN_FILLED, UiKit.accentText(), 22));
  actions.addView(pinBtn, new LinearLayout.LayoutParams(dp(44), dp(44)));

  boolean isArchived = "归档".equals(note.optString("section"));
  actions.addView(UiKit.iconButton(this, isArchived ? Glyph.Shape.UNARCHIVE : Glyph.Shape.ARCHIVE,
   isArchived ? "取消归档" : "归档", () -> {
    put("section", isArchived ? "备忘" : "归档");
    save();
    finish();
   }), new LinearLayout.LayoutParams(dp(44), dp(44)));
  actions.addView(UiKit.iconButton(this, Glyph.Shape.MORE_V, "笔记选项", this::more),
   new LinearLayout.LayoutParams(dp(44), dp(44)));
  root.addView(actions);

  ScrollView scroll = new ScrollView(this);
  scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
  LinearLayout fields = UiKit.col(this);
  fields.setPadding(dp(4), dp(6), dp(4), dp(16));
  scroll.addView(fields);
  root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

  title = borderlessInput("标题", note.optString("title"), 22, 700);
  title.setPadding(0, dp(4), 0, dp(8));
  fields.addView(title, new LinearLayout.LayoutParams(-1, -2));

  labelsBar = UiKit.row(this);
  labelsBar.setPadding(0, 0, 0, dp(8));
  labelsBar.setOnClickListener(v -> labels());
  fields.addView(labelsBar);

  media = UiKit.col(this);
  fields.addView(media);
  items = UiKit.col(this);
  fields.addView(items);

  body = borderlessInput("记笔记…", note.optString("body"), 16, 400);
  body.setMinLines(8);
  body.setLineSpacing(0, 1.4f);
  body.setGravity(Gravity.TOP | Gravity.START);
  body.setPadding(0, dp(4), 0, dp(12));
  fields.addView(body, new LinearLayout.LayoutParams(-1, -2));

  if (note.optBoolean("checklist")) {
   body.setVisibility(View.GONE);
   JSONArray saved = note.optJSONArray("items");
   if (saved != null) {
    for (int i = 0; i < saved.length(); i++) {
     JSONObject item = saved.optJSONObject(i);
     if (item != null) addItem(item.optString("text"), item.optBoolean("done"));
    }
   }
   if (items.getChildCount() == 0) addItem("", false);
   Button addBtn = UiKit.tonal(this, "＋ 新增项目", () -> addItem("", false).requestFocus());
   addBtn.setMinHeight(dp(42));
   addBtn.setMinimumHeight(dp(42));
   LinearLayout.LayoutParams abp = new LinearLayout.LayoutParams(-2, dp(42));
   abp.topMargin = dp(8);
   fields.addView(addBtn, abp);
  }

  View divider = new View(this);
  divider.setBackgroundColor(UiKit.LINE);
  root.addView(divider, new LinearLayout.LayoutParams(-1, Math.max(1, dp(.75f))));

  LinearLayout tools = UiKit.row(this);
  tools.setPadding(0, dp(4), 0, 0);
  tools.addView(UiKit.iconButton(this, Glyph.Shape.PLUS, "添加附件", this::attachments),
   new LinearLayout.LayoutParams(dp(44), dp(44)));
  tools.addView(UiKit.iconButton(this, Glyph.Shape.PALETTE, "笔记颜色", this::palette),
   new LinearLayout.LayoutParams(dp(44), dp(44)));
  tools.addView(UiKit.iconButton(this, Glyph.Shape.LABEL, "标签", this::labels),
   new LinearLayout.LayoutParams(dp(44), dp(44)));
  tools.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
  updatedView = UiKit.label(this, "", 12, UiKit.MUTED, 400);
  updatedView.setPadding(0, 0, dp(6), 0);
  tools.addView(updatedView);
  root.addView(tools);

  setContentView(root);
  ready = true;
  refreshLabelsBar();
  refreshUpdated();
  showMedia();
  shade();
  if (state == null && !note.has("updated")) {
   root.post(() -> {
    if ("图片".equals(create)) pick();
    else if ("拍照".equals(create)) camera();
    else if ("绘图".equals(create)) draw();
   });
  }
 }

 private int dp(float n) { return UiKit.dp(this, n); }

 private EditText borderlessInput(String hint, String value, float sizeSp, int weight) {
  EditText input = new EditText(this);
  input.setBackground(null);
  input.setHint(hint);
  input.setText(value);
  input.setTextSize(sizeSp);
  input.setTypeface(UiKit.font(weight));
  input.setTextColor(UiKit.INK);
  input.setHintTextColor(UiKit.MUTED);
  input.setInputType(131073);
  input.setSingleLine(false);
  GradientDrawable cursor = UiKit.shape(this, UiKit.accentText(), 1);
  cursor.setSize(dp(2), dp(sizeSp + 4));
  input.setTextCursorDrawable(cursor);
  input.setHighlightColor(UiKit.alpha(UiKit.accentText(), .25f));
  return input;
 }

 private void refreshLabelsBar() {
  labelsBar.removeAllViews();
  String raw = note.optString("labels");
  if (raw.isEmpty()) {
   labelsBar.setVisibility(View.GONE);
   return;
  }
  boolean any = false;
  for (String part : raw.split("、")) {
   if (part.isEmpty()) continue;
   any = true;
   TextView chip = UiKit.label(this, part, 12, UiKit.INK_2, 500);
   chip.setPadding(dp(10), dp(4), dp(10), dp(4));
   chip.setBackground(UiKit.shape(this, UiKit.alpha(UiKit.INK, UiKit.dark ? .12f : .06f), 10));
   LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
   lp.setMarginEnd(dp(6));
   labelsBar.addView(chip, lp);
  }
  labelsBar.setVisibility(any ? View.VISIBLE : View.GONE);
 }

 private void refreshUpdated() {
  long ts = note.optLong("updated", 0);
  if (ts <= 0) {
   updatedView.setText("新建");
  } else {
   String time = Instant.ofEpochMilli(ts).atZone(ScheduleLogic.ZONE)
    .format(DateTimeFormatter.ofPattern("M月d日 HH:mm"));
   updatedView.setText("已编辑 " + time);
  }
 }

 private void put(String key, Object value) { try { note.put(key, value); } catch (JSONException ignored) {} }

 private void save() {
  if (!ready) return;
  put("title", title.getText().toString());
  put("body", body.getText().toString());
  JSONArray entries = new JSONArray();
  for (int i = 0; i < items.getChildCount(); i++) {
   LinearLayout row = (LinearLayout) items.getChildAt(i);
   String text = ((EditText) row.getChildAt(1)).getText().toString();
   if (!text.trim().isEmpty()) {
    try { entries.put(new JSONObject().put("text", text).put("done", ((CheckBox) row.getChildAt(0)).isChecked())); }
    catch (JSONException ignored) {}
   }
  }
  put("items", entries);
  boolean empty = note.optString("title").trim().isEmpty() && note.optString("body").trim().isEmpty()
   && entries.length() == 0 && note.optJSONArray("images") == null;
  if (empty && !note.has("updated")) return;
  put("updated", System.currentTimeMillis());
  getSharedPreferences("notes", 0).edit().putString("note." + id, note.toString()).apply();
  refreshUpdated();
 }

 @Override public void onPause() { save(); super.onPause(); }
 @Override public void onSaveInstanceState(Bundle out) {
  save();
  out.putString("id", id);
  out.putString("camera", cameraFile);
  super.onSaveInstanceState(out);
 }

 private EditText addItem(String value, boolean checked) {
  LinearLayout row = UiKit.row(this);
  row.setPadding(0, dp(2), 0, dp(2));
  CheckBox check = UiKit.check(new CheckBox(this));
  check.setChecked(checked);
  row.addView(check);

  EditText text = borderlessInput("待办事项", value, 15.5f, 400);
  text.setSingleLine(true);
  text.setInputType(1);
  text.setPadding(dp(4), dp(8), dp(4), dp(8));
  Runnable applyStyle = () -> {
   boolean done = check.isChecked();
   text.setTextColor(done ? UiKit.MUTED : UiKit.INK);
   text.setPaintFlags(done ? (text.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG)
    : (text.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG));
  };
  applyStyle.run();
  check.setOnCheckedChangeListener((b, on) -> applyStyle.run());
  row.addView(text, new LinearLayout.LayoutParams(0, -2, 1));

  ImageButton handle = UiKit.iconButton(this, Glyph.Shape.DRAG, "长按拖动排序", () -> {});
  handle.setOnLongClickListener(v -> row.startDragAndDrop(ClipData.newPlainText("item", ""), new View.DragShadowBuilder(row), row, 0));
  row.addView(handle, new LinearLayout.LayoutParams(dp(40), dp(40)));

  row.setOnDragListener((v, event) -> {
   if (!(event.getLocalState() instanceof LinearLayout)) return false;
   if (event.getAction() == DragEvent.ACTION_DROP) {
    LinearLayout dragged = (LinearLayout) event.getLocalState();
    if (dragged != row && dragged.getParent() == items) {
     int index = items.indexOfChild(row);
     items.removeView(dragged);
     items.addView(dragged, index);
    }
   }
   return true;
  });
  row.addView(UiKit.iconButton(this, Glyph.Shape.CLOSE, "删除项目", () -> items.removeView(row)),
   new LinearLayout.LayoutParams(dp(40), dp(40)));
  items.addView(row);
  return text;
 }

 private void more() {
  LinearLayout list = UiKit.group(this);
  list.setBackground(UiKit.outlined(this, UiKit.SURFACE_2, 22, UiKit.LINE));
  Dialog dialog = UiKit.sheet(this, "笔记选项", list);
  list.addView(UiKit.row(this, Glyph.Shape.LABEL, UiKit.BRAND, "标签", null, UiKit.chevron(this), () -> {
   dialog.dismiss();
   labels();
  }));
  list.addView(UiKit.divider(this));
  LinearLayout trash = UiKit.row(this, Glyph.Shape.TRASH, UiKit.DANGER, "移到回收站", null, null, () -> {
   dialog.dismiss();
   put("previousSection", note.optString("section", "备忘"));
   put("section", "回收站");
   save();
   finish();
  });
  ((TextView) ((LinearLayout) trash.getChildAt(1)).getChildAt(0)).setTextColor(UiKit.DANGER);
  list.addView(trash);
  dialog.show();
 }

 private void palette() {
  LinearLayout list = UiKit.group(this);
  list.setBackground(UiKit.outlined(this, UiKit.SURFACE_2, 22, UiKit.LINE));
  Dialog dialog = UiKit.sheet(this, "笔记颜色", list);
  int current = note.optInt("color");
  for (int i = 0; i < COLORS.length; i++) {
   if (i > 0) list.addView(UiKit.divider(activity()));
   final int index = i;
   LinearLayout row = UiKit.row(this);
   row.setMinimumHeight(dp(50));
   row.setPadding(dp(12), dp(6), dp(12), dp(6));
   row.setBackground(UiKit.ripple(this, index == current ? UiKit.tint(UiKit.BRAND) : Color.TRANSPARENT, 16));
   row.addView(UiKit.swatch(this, i == 0 ? UiKit.SURFACE : COLORS[i], 26, index == current));
   TextView name = UiKit.label(this, COLOR_NAMES[i], 15.5f,
    index == current ? UiKit.accentText() : UiKit.INK, index == current ? 700 : 500);
   name.setPadding(dp(12), 0, 0, 0);
   row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
   row.setOnClickListener(v -> {
    dialog.dismiss();
    put("color", index);
    shade();
   });
   list.addView(row);
  }
  dialog.show();
 }

 private Activity activity() { return this; }

 private void shade() {
  int at = note.optInt("color");
  int canvasBg = at > 0 && at < COLORS.length ? UiKit.tint(COLORS[at]) : UiKit.BG;
  root.setBackgroundColor(canvasBg);
  getWindow().setStatusBarColor(canvasBg);
  getWindow().setNavigationBarColor(canvasBg);
 }

 private void labels() {
  Set<String> names = new TreeSet<>(getSharedPreferences("notes", 0).getStringSet("labels", Collections.emptySet()));
  Set<String> checked = new HashSet<>(Arrays.asList(note.optString("labels").split("、")));
  LinearLayout body = UiKit.col(this);
  if (!names.isEmpty()) {
   LinearLayout group = UiKit.group(this);
   group.setBackground(UiKit.outlined(this, UiKit.SURFACE_2, 22, UiKit.LINE));
   int idx = 0;
   for (String name : names) {
    if (idx++ > 0) group.addView(UiKit.divider(this));
    CheckBox box = UiKit.check(new CheckBox(this));
    box.setText(name);
    box.setChecked(checked.contains(name));
    box.setOnCheckedChangeListener((b, on) -> { if (on) checked.add(name); else checked.remove(name); });
    group.addView(box);
   }
   body.addView(group);
  }
  body.addView(UiKit.fieldLabel(this, "新标签"));
  EditText add = UiKit.input(this, "输入新标签名称", "", 1);
  body.addView(add);
  UiKit.prompt(this, "标签", body, "完成", () -> {
   String value = add.getText().toString().trim();
   if (!value.isEmpty()) { names.add(value); checked.add(value); }
   checked.remove("");
   put("labels", String.join("、", new TreeSet<>(checked)));
   getSharedPreferences("notes", 0).edit().putStringSet("labels", names).apply();
   save();
   refreshLabelsBar();
  }, null, null).show();
 }

 private void attachments() {
  LinearLayout list = UiKit.group(this);
  list.setBackground(UiKit.outlined(this, UiKit.SURFACE_2, 22, UiKit.LINE));
  Dialog dialog = UiKit.sheet(this, "添加", list);
  list.addView(UiKit.row(this, Glyph.Shape.IMAGE, 0xfffd8263, "图片", "从相册选择图片", UiKit.chevron(this), () -> {
   dialog.dismiss(); save(); pick();
  }));
  list.addView(UiKit.divider(this));
  list.addView(UiKit.row(this, Glyph.Shape.CAMERA, 0xff07aefc, "拍照", "拍摄照片并附加", UiKit.chevron(this), () -> {
   dialog.dismiss(); save(); camera();
  }));
  list.addView(UiKit.divider(this));
  list.addView(UiKit.row(this, Glyph.Shape.DRAW, 0xffa25bff, "绘图", "在画布上手绘", UiKit.chevron(this), () -> {
   dialog.dismiss(); save(); draw();
  }));
  dialog.show();
 }

 private File directory() { File folder = new File(getFilesDir(), "note-media"); folder.mkdirs(); return folder; }
 private void pick() {
  startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), 80);
 }

 private void camera() {
  cameraFile = UUID.randomUUID() + ".jpg";
  Uri uri = Uri.parse("content://cn.kejian.note-media/" + cameraFile);
  Intent intent = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).putExtra(android.provider.MediaStore.EXTRA_OUTPUT, uri);
  intent.setClipData(ClipData.newRawUri("photo", uri));
  intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
  try { startActivityForResult(intent, 81); }
  catch (ActivityNotFoundException e) { Toast.makeText(this, "找不到相机应用", Toast.LENGTH_SHORT).show(); }
 }

 @Override public void onActivityResult(int request, int result, Intent data) {
  super.onActivityResult(request, result, data);
  if (result != RESULT_OK) return;
  try {
   Uri uri = request == 81 ? Uri.fromFile(new File(directory(), cameraFile)) : data == null ? null : data.getData();
   if (uri == null) return;
   ImageDecoder.Source source = ImageDecoder.createSource(getContentResolver(), uri);
   Bitmap bitmap = ImageDecoder.decodeBitmap(source, (decoder, info, s) -> {
    int w = info.getSize().getWidth(), h = info.getSize().getHeight();
    float scale = Math.min(1, 1600f / Math.max(w, h));
    decoder.setTargetSize(Math.max(1, (int) (w * scale)), Math.max(1, (int) (h * scale)));
    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
   });
   attach(bitmap);
   if (request == 81 && cameraFile != null) { new File(directory(), cameraFile).delete(); cameraFile = null; }
  } catch (Exception e) {
   Toast.makeText(this, "无法读取图片", Toast.LENGTH_SHORT).show();
  }
 }

 private void attach(Bitmap bitmap) throws IOException { saveMedia(bitmap, -1, null); }

 private void saveMedia(Bitmap bitmap, int index, JSONObject history) throws IOException {
  boolean drawing = history != null;
  String name = (drawing ? "drawing-" : "") + UUID.randomUUID() + ".png";
  try (OutputStream out = new FileOutputStream(new File(directory(), name))) {
   if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) throw new IOException();
  }
  bitmap.recycle();
  if (drawing) {
   java.nio.file.Files.write(new File(directory(), name + ".json").toPath(),
    history.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
  }
  JSONArray images = note.optJSONArray("images");
  if (images == null) images = new JSONArray();
  try {
   if (index < 0) images.put(name);
   else images.put(index, name);
  } catch (JSONException e) {
   throw new IOException(e);
  }
  put("images", images);
  if (drawing) {
   if (!note.optBoolean("drawing")) put("drawingMediaIdentified", true);
   put("drawing", true);
  }
  save();
  showMedia();
 }

 private void showMedia() {
  media.removeAllViews();
  JSONArray images = note.optJSONArray("images");
  if (images == null) return;
  boolean legacy = note.optBoolean("drawing") && !note.optBoolean("drawingMediaIdentified");
  for (int i = 0; i < images.length(); i++) {
   int index = i;
   String name = images.optString(i);
   File file = new File(directory(), name);
   ImageView image = new ImageView(this);
   image.setAdjustViewBounds(true);
   image.setContentDescription("点击放大查看图片");
   image.setOutlineProvider(new ViewOutlineProvider() {
    @Override public void getOutline(View view, Outline outline) {
     outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(18));
    }
   });
   image.setClipToOutline(true);
   image.setImageURI(Uri.fromFile(file));
   LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, -2);
   ip.bottomMargin = dp(8);
   media.addView(image, ip);
   image.setOnClickListener(v -> previewImage(file));
   if (name.startsWith("drawing-") || legacy) {
    Button editDraw = UiKit.tonal(this, name.startsWith("drawing-") ? "继续绘图" : "在画布中编辑",
     () -> draw(index, name));
    editDraw.setMinHeight(dp(42));
    editDraw.setMinimumHeight(dp(42));
    LinearLayout.LayoutParams edp = new LinearLayout.LayoutParams(-2, dp(42));
    edp.bottomMargin = dp(12);
    media.addView(editDraw, edp);
   }
  }
 }

 private void previewImage(File file) {
  Bitmap bitmap = BitmapFactory.decodeFile(file.getPath());
  if (bitmap == null) { Toast.makeText(this, "无法读取图片", Toast.LENGTH_SHORT).show(); return; }
  Dialog viewer = new Dialog(this, android.R.style.Theme_Material_NoActionBar_Fullscreen);
  FrameLayout frame = new FrameLayout(this);
  frame.setBackgroundColor(Color.BLACK);
  frame.addView(new ZoomImage(this, bitmap), new FrameLayout.LayoutParams(-1, -1));

  ImageButton close = new ImageButton(this);
  close.setImageDrawable(new Glyph(this, Glyph.Shape.CLOSE, Color.WHITE, 22));
  close.setScaleType(ImageView.ScaleType.CENTER);
  close.setBackground(UiKit.shape(this, 0x66000000, 22));
  close.setContentDescription("关闭图片");
  close.setOnClickListener(v -> viewer.dismiss());
  FrameLayout.LayoutParams button = new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP | Gravity.END);
  button.setMargins(dp(16), dp(16), dp(16), dp(16));
  frame.setOnApplyWindowInsetsListener((v, in) -> {
   button.topMargin = dp(16) + in.getSystemWindowInsetTop();
   close.setLayoutParams(button);
   return in;
  });
  frame.addView(close, button);
  viewer.setContentView(frame);
  viewer.show();
 }

 private void draw() { draw(-1, ""); }

 private void draw(int index, String previous) {
  DrawingCanvas canvas;
  try {
   File sidecar = new File(directory(), previous + ".json");
   JSONObject history = previous.isEmpty() || !sidecar.isFile() ? null
    : new JSONObject(new String(java.nio.file.Files.readAllBytes(sidecar.toPath()),
     java.nio.charset.StandardCharsets.UTF_8));
   String base = history == null ? previous : history.optString("base");
   Bitmap bitmap = base.isEmpty() ? null : BitmapFactory.decodeFile(new File(directory(), base).getPath());
   if (!base.isEmpty() && bitmap == null) throw new IOException();
   canvas = new DrawingCanvas(this, bitmap, base, history == null ? new JSONArray() : history.getJSONArray("strokes"));
  } catch (IOException | JSONException e) {
   Toast.makeText(this, "无法读取绘图", Toast.LENGTH_SHORT).show();
   return;
  }

  LinearLayout content = UiKit.col(this);
  LinearLayout tools = UiKit.row(this);
  tools.setPadding(0, 0, 0, dp(10));
  tools.addView(UiKit.iconButton(this, Glyph.Shape.UNDO, "撤销", canvas::undo),
   new LinearLayout.LayoutParams(dp(44), dp(44)));
  tools.addView(UiKit.iconButton(this, Glyph.Shape.TRASH, "清空画布", canvas::clear),
   new LinearLayout.LayoutParams(dp(44), dp(44)));
  tools.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));

  ImageButton eraserButton = UiKit.iconButton(this, Glyph.Shape.ERASER, "橡皮擦", () -> {});
  tools.addView(eraserButton, new LinearLayout.LayoutParams(dp(44), dp(44)));

  FrameLayout colorBtn = new FrameLayout(this);
  colorBtn.setContentDescription("画笔颜色");
  LinearLayout.LayoutParams cbp = new LinearLayout.LayoutParams(dp(44), dp(44));
  cbp.setMarginStart(dp(6));
  tools.addView(colorBtn, cbp);

  Runnable sync = () -> {
   eraserButton.setImageDrawable(new Glyph(this, Glyph.Shape.ERASER,
    canvas.erase ? UiKit.accentText() : UiKit.INK, 22));
   eraserButton.setBackground(UiKit.ripple(this, canvas.erase ? UiKit.tint(UiKit.BRAND) : Color.TRANSPARENT, 22));
   colorBtn.removeAllViews();
   View dot = UiKit.swatch(this, canvas.color, 26, !canvas.erase);
   FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER);
   colorBtn.addView(dot, dlp);
  };
  eraserButton.setOnClickListener(v -> { canvas.erase = !canvas.erase; sync.run(); });
  java.util.function.IntConsumer choose = color -> { canvas.color = color; canvas.erase = false; sync.run(); };
  colorBtn.setOnClickListener(v -> {
   LinearLayout palette = UiKit.col(this);
   Dialog panel = UiKit.sheet(this, "画笔颜色", palette);
   LinearLayout row = null;
   for (int i = 0; i < UiKit.ACCENTS.length + 1; i++) {
    int color = i == 0 ? 0xff111111 : UiKit.ACCENTS[i - 1];
    if (i % 4 == 0) { row = UiKit.row(this); palette.addView(row); }
    FrameLayout cell = new FrameLayout(this);
    cell.setBackground(UiKit.ripple(this, UiKit.SURFACE_2, 16));
    cell.setContentDescription(i == 0 ? "黑色" : UiKit.ACCENT_NAMES[i - 1]);
    cell.addView(UiKit.swatch(this, color, 28, color == canvas.color),
     new FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER));
    cell.setOnClickListener(view -> { choose.accept(color); panel.dismiss(); });
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1);
    lp.setMargins(dp(4), dp(4), dp(4), dp(4));
    row.addView(cell, lp);
   }
   for (int j = (UiKit.ACCENTS.length + 1) % 4; j > 0 && j < 4; j++) {
    row.addView(new Space(this), new LinearLayout.LayoutParams(0, dp(48), 1));
   }
   Button rgbBtn = UiKit.tonal(this, "自定义 RGB", () -> {
    panel.dismiss();
    RgbPicker.show(this, canvas.color, choose);
   });
   LinearLayout.LayoutParams rbp = new LinearLayout.LayoutParams(-1, dp(48));
   rbp.topMargin = dp(10);
   palette.addView(rgbBtn, rbp);
   panel.show();
  });
  sync.run();
  content.addView(tools);
  content.addView(canvas, new LinearLayout.LayoutParams(-1, dp(300)));
  UiKit.prompt(this, "绘图", content, index < 0 ? "添加" : "保存", () -> {
   try { saveMedia(canvas.bitmap(), index, canvas.history()); }
   catch (IOException | JSONException e) { throw new IllegalArgumentException("绘图保存失败"); }
  }, null, null).show();
 }
}
