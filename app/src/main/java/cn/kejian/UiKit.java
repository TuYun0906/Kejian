package cn.kejian;
import android.animation.*;
import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Build;
import android.view.*;
import android.view.animation.PathInterpolator;
import android.widget.*;

/**
 * Shared look of the app: colour tokens, type weights and the reusable controls.
 * Tokens are recomputed by {@link #apply(Context)} before every screen is built.
 */
public final class UiKit {
 /** Page canvas, raised surface, inset surface (fields, chips, tracks). */
 public static int BG=0xfff6f7fa,SURFACE=0xffffffff,SURFACE_2=0xfff1f3f7;
 /** Primary text, secondary text, tertiary text / placeholders, hairlines. */
 public static int INK=0xff1a2030,INK_2=0xff4e5668,MUTED=0xff8a93a3,LINE=0xffe7eaf0;
 /** Accent chosen by the user, its fill-safe variant and the text colour placed on that fill. */
 public static int BRAND=0xff3368ea,BRAND_FILL=0xff3368ea,ON_BRAND=0xffffffff;
 public static int DANGER=0xffd64545;
 public static boolean dark=false;

 static final String[] ACCENT_NAMES={"蓝色","青色","绿色","青柠绿","黄色","橙色","粉色","洋红色","紫色","白色"};
 static final int[] ACCENTS={0xff3368ea,0xff07aefc,0xff04bb9d,0xffb6d805,0xffffc93e,0xfffd8263,
  0xfff673a9,0xffdc69de,0xffa25bff,0xffffffff};
 static int accentIndex(Context c){
  return Math.max(0,Math.min(ACCENTS.length-1,c.getSharedPreferences("appearance",0).getInt("accent",0)));
 }
 static boolean customAccent(Context c){return c.getSharedPreferences("appearance",0).contains("customAccent");}
 static int accentColor(Context c){
  return c.getSharedPreferences("appearance",0).getInt("customAccent",ACCENTS[accentIndex(c)]);
 }
 /** Accent colour that stays readable as text or an icon on BG and SURFACE. */
 static int accentText(){
  if(dark){
   if(BRAND==ACCENTS[0])return 0xff89adff;
   if(Color.luminance(BRAND)<.26f)return Color.rgb((Color.red(BRAND)+255)/2,(Color.green(BRAND)+255)/2,(Color.blue(BRAND)+255)/2);
   return BRAND;
  }
  if(Color.luminance(BRAND)<.17f)return BRAND;
  return Color.rgb(Color.red(BRAND)*42/100,Color.green(BRAND)*42/100,Color.blue(BRAND)*42/100);
 }

 public static void apply(Context c){
  int mode=c.getSharedPreferences("appearance",0).getInt("mode",0);
  dark=mode==2||(mode==0&&(c.getResources().getConfiguration().uiMode&48)==32);
  BG=dark?0xff0b0d11:0xfff6f7fa;
  SURFACE=dark?0xff161a21:0xffffffff;
  SURFACE_2=dark?0xff1f242d:0xfff1f3f7;
  INK=dark?0xffeef1f6:0xff1a2030;
  INK_2=dark?0xffb8c0cc:0xff4e5668;
  MUTED=dark?0xff8b95a6:0xff8a93a3;
  LINE=dark?0xff282e39:0xffe7eaf0;
  DANGER=dark?0xffff7b7b:0xffd64545;
  BRAND=accentColor(c);
  float[] hsv=new float[3];Color.colorToHSV(BRAND,hsv);
  boolean pale=hsv[1]<.12f&&hsv[2]>.85f;
  if(!dark&&pale)BRAND_FILL=INK;
  else if(dark&&Color.luminance(BRAND)<.05f)BRAND_FILL=accentText();
  else BRAND_FILL=BRAND;
  ON_BRAND=Color.luminance(BRAND_FILL)>.45f?0xff14181f:0xffffffff;
 }

 /** Soft container colour derived from an accent: pale on light surfaces, deep and muted on dark ones. */
 public static int tint(int color){
  if(!dark)return CoursePalette.tint(color);
  return blend(SURFACE,color,.24f);
 }
 /** Mixes {@code amount} of {@code top} into {@code base}. */
 static int blend(int base,int top,float amount){
  float keep=1-amount;
  return 0xff000000|Math.round(Color.red(base)*keep+Color.red(top)*amount)<<16
   |Math.round(Color.green(base)*keep+Color.green(top)*amount)<<8
   |Math.round(Color.blue(base)*keep+Color.blue(top)*amount);
 }
 static int alpha(int color,float opacity){return (color&0xffffff)|(Math.round(255*opacity)<<24);}
 /** Readable ink for text drawn on a tinted course / accent container. */
 static int deep(int color){
  float weight=dark?.42f:.58f;int toward=dark?255:0;
  return Color.rgb(Math.round(Color.red(color)*weight+toward*(1-weight)),
   Math.round(Color.green(color)*weight+toward*(1-weight)),Math.round(Color.blue(color)*weight+toward*(1-weight)));
 }

 public static int dp(Context c,float n){return (int)(n*c.getResources().getDisplayMetrics().density+.5f);}
 static boolean wide(Context c){return c.getResources().getConfiguration().screenWidthDp>=600;}
 static boolean twoPane(Context c){
  android.content.res.Configuration cfg=c.getResources().getConfiguration();
  return (cfg.screenWidthDp>=720&&cfg.screenWidthDp>cfg.screenHeightDp)||cfg.screenWidthDp>=960;
 }
 static boolean compactHeight(Context c){
  return c.getResources().getConfiguration().screenHeightDp<560;
 }

 private static final Typeface[] FACES=new Typeface[10];
 /** Weight 400 regular, 500 medium, 700 bold. */
 static Typeface font(int weight){
  int slot=Math.max(1,Math.min(9,weight/100));
  if(FACES[slot]==null)FACES[slot]=Typeface.create(Typeface.DEFAULT,slot*100,false);
  return FACES[slot];
 }

 public static GradientDrawable shape(Context c,int color,float radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(c,radius));return d;}
 static GradientDrawable outlined(Context c,int fill,float radius,int stroke){
  GradientDrawable d=shape(c,fill,radius);d.setStroke(Math.max(1,dp(c,1)),stroke);return d;
 }
 static int rippleColor(){return dark?0x1fffffff:0x14182030;}
 /** Rounded fill that shows a neutral ripple when pressed. */
 static Drawable ripple(Context c,int fill,float radius){
  GradientDrawable mask=shape(c,0xffffffff,radius);
  return new RippleDrawable(ColorStateList.valueOf(rippleColor()),fill==Color.TRANSPARENT?null:shape(c,fill,radius),mask);
 }

 public static TextView label(Context c,String value,int size,int color){TextView t=new TextView(c);t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setFontFeatureSettings("tnum");return t;}
 static TextView label(Context c,String value,float size,int color,int weight){
  TextView t=label(c,value,0,color);t.setTextSize(size);t.setTypeface(font(weight));return t;
 }
 public static LinearLayout col(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(1);return l;}
 static LinearLayout row(Context c){LinearLayout l=new LinearLayout(c);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 public static LinearLayout card(Context c){LinearLayout l=col(c);l.setPadding(dp(c,18),dp(c,18),dp(c,18),dp(c,18));l.setBackground(shape(c,SURFACE,24));return l;}
 /** Muted caption shown above a group of cards or rows. */
 static TextView sectionTitle(Context c,String title){
  TextView t=label(c,title,13,MUTED,500);
  t.setPadding(dp(c,6),dp(c,20),dp(c,6),dp(c,8));
  return t;
 }

 /** Gentle shrink while a tappable surface is held down. */
 static <T extends View> T pressable(T view,float scale){
  StateListAnimator states=new StateListAnimator();
  AnimatorSet down=new AnimatorSet();
  down.playTogether(ObjectAnimator.ofFloat(view,"scaleX",scale),ObjectAnimator.ofFloat(view,"scaleY",scale));
  down.setDuration(110);down.setInterpolator(new PathInterpolator(.3f,0,.2f,1));
  AnimatorSet up=new AnimatorSet();
  up.playTogether(ObjectAnimator.ofFloat(view,"scaleX",1f),ObjectAnimator.ofFloat(view,"scaleY",1f));
  up.setDuration(260);up.setInterpolator(new PathInterpolator(.2f,1.4f,.4f,1));
  states.addState(new int[]{android.R.attr.state_pressed},down);
  states.addState(new int[0],up);
  view.setStateListAnimator(states);
  return view;
 }
 static <T extends View> T pressable(T view){return pressable(view,.97f);}

 private static void plain(Button b){
  b.setAllCaps(false);b.setMinWidth(0);b.setMinimumWidth(0);b.setLetterSpacing(0);
  b.setStateListAnimator(null);b.setElevation(0);b.setIncludeFontPadding(false);
 }
 /** Quiet text button; {@code selected} renders it as a soft accent pill. */
 public static Button action(Context c,String title,boolean selected,Runnable click){
  Button b=new Button(c);plain(b);b.setText(title);b.setTextSize(15);
  int ink=selected?accentText():INK;
  b.setTextColor(new ColorStateList(new int[][]{{-android.R.attr.state_enabled},{}},new int[]{alpha(ink,.4f),ink}));
  b.setTypeface(font(selected?700:500));
  b.setMinHeight(dp(c,44));b.setMinimumHeight(dp(c,44));b.setPadding(dp(c,16),dp(c,6),dp(c,16),dp(c,6));
  b.setBackground(ripple(c,selected?tint(BRAND):Color.TRANSPARENT,14));
  b.setOnClickListener(v->click.run());
  pressable(b,.96f);
  return b;
 }
 /** Filled accent button for the single most important action of a screen or sheet. */
 static Button primary(Context c,String title,Runnable click){
  Button b=action(c,title,false,click);
  filled(c,b,BRAND_FILL,ON_BRAND);
  b.setMinHeight(dp(c,48));b.setMinimumHeight(dp(c,48));b.setPadding(dp(c,22),dp(c,8),dp(c,22),dp(c,8));
  return b;
 }
 /** Filled red button for destructive confirmations. */
 static Button danger(Context c,String title,Runnable click){
  Button b=primary(c,title,click);
  filled(c,b,dark?0xffd9534f:DANGER,0xffffffff);
  return b;
 }
 /** Soft accent button for secondary but encouraged actions. */
 static Button tonal(Context c,String title,Runnable click){
  Button b=action(c,title,false,click);
  filled(c,b,tint(BRAND),accentText());
  b.setMinHeight(dp(c,48));b.setMinimumHeight(dp(c,48));
  return b;
 }
 /** Gives a button a solid fill whose disabled state fades instead of looking tappable. */
 private static void filled(Context c,Button b,int fill,int text){
  b.setTypeface(font(700));
  b.setTextColor(new ColorStateList(new int[][]{{-android.R.attr.state_enabled},{}},new int[]{alpha(text,.55f),text}));
  StateListDrawable states=new StateListDrawable();
  states.addState(new int[]{-android.R.attr.state_enabled},shape(c,alpha(fill,.45f),16));
  states.addState(new int[0],shape(c,fill,16));
  boolean light=Color.luminance(fill)>.5f;
  b.setBackground(new RippleDrawable(ColorStateList.valueOf(light?0x1f000000:0x33ffffff),states,shape(c,0xffffffff,16)));
 }
 /** Small rounded label, e.g. a status badge. */
 static TextView pill(Context c,String text,int color,int fill){
  TextView t=label(c,text,12,color,700);
  t.setGravity(Gravity.CENTER_VERTICAL);t.setSingleLine(true);
  t.setPadding(dp(c,10),dp(c,4),dp(c,10),dp(c,4));
  t.setBackground(shape(c,fill,12));
  return t;
 }
 /** Raises a floating element with a soft shadow; on dark canvases a hairline outline does the lifting. */
 static void lift(View v,float elevationDp){
  Context c=v.getContext();
  v.setElevation(dp(c,elevationDp));
  if(Build.VERSION.SDK_INT>=28){
   v.setOutlineAmbientShadowColor(dark?0xff000000:0xff1a2a4a);
   v.setOutlineSpotShadowColor(dark?0xff000000:0xff1a2a4a);
  }
 }
 /** Matches status and navigation bar icons to the current theme. */
 static void systemBars(Activity a){
  Window w=a.getWindow();
  w.getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  w.setStatusBarColor(BG);w.setNavigationBarColor(BG);
  if(Build.VERSION.SDK_INT>=29){w.setNavigationBarContrastEnforced(false);w.setStatusBarContrastEnforced(false);}
 }
 /** Round icon-only button with a 44dp touch target. {@code filled} adds an inset backdrop. */
 static ImageButton iconButton(Context c,Glyph.Shape icon,String description,boolean filled,Runnable click){
  ImageButton b=new ImageButton(c);
  b.setImageDrawable(new Glyph(c,icon,INK,22));
  b.setScaleType(ImageView.ScaleType.CENTER);
  b.setContentDescription(description);
  b.setBackground(new RippleDrawable(ColorStateList.valueOf(rippleColor()),
   filled?shape(c,SURFACE,22):null,shape(c,0xffffffff,22)));
  b.setPadding(0,0,0,0);
  b.setMinimumWidth(dp(c,44));b.setMinimumHeight(dp(c,44));
  b.setOnClickListener(v->click.run());
  pressable(b,.9f);
  return b;
 }
 static ImageButton iconButton(Context c,Glyph.Shape icon,String description,Runnable click){
  return iconButton(c,icon,description,false,click);
 }
 static ImageView glyph(Context c,Glyph.Shape shape,int color,int sizeDp){
  ImageView v=Glyph.view(c,shape,color,sizeDp);
  v.setImageDrawable(new Glyph(c,shape,color,sizeDp));
  return v;
 }
 /** Trailing chevron for rows that open another panel. */
 static ImageView chevron(Context c){return glyph(c,Glyph.Shape.CHEVRON_RIGHT,MUTED,18);}
 /** Trailing muted value followed by a chevron. */
 static LinearLayout value(Context c,String text){
  LinearLayout r=row(c);
  if(text!=null&&!text.isEmpty()){TextView t=label(c,text,14,MUTED,400);t.setPadding(0,0,dp(c,4),0);r.addView(t);}
  r.addView(chevron(c),new LinearLayout.LayoutParams(dp(c,18),dp(c,18)));
  return r;
 }

 /** Pill chip used for filters and compact choices. */
 static TextView chip(Context c,String text,boolean selected,Runnable click){
  TextView t=label(c,text,13,selected?accentText():INK_2,selected?700:500);
  t.setGravity(Gravity.CENTER);t.setSingleLine(true);
  t.setPadding(dp(c,14),0,dp(c,14),0);t.setMinHeight(dp(c,34));
  t.setBackground(new RippleDrawable(ColorStateList.valueOf(rippleColor()),
   selected?shape(c,tint(BRAND),17):outlined(c,SURFACE,17,LINE),null));
  if(click!=null){t.setOnClickListener(v->click.run());pressable(t,.94f);}
  return t;
 }

 /** Switch with a rounded track: accent when on, inset grey when off. */
 static Switch toggle(Context c,boolean checked,String description){
  Switch s=new Switch(c);
  s.setShowText(false);s.setSwitchMinWidth(dp(c,52));
  s.setThumbDrawable(switchPart(c,true));s.setTrackDrawable(switchPart(c,false));
  s.setThumbTintList(null);s.setTrackTintList(null);
  s.setChecked(checked);s.setContentDescription(description);
  s.setBackground(null);
  return s;
 }
 private static Drawable switchPart(Context c,boolean thumb){
  StateListDrawable states=new StateListDrawable();
  int off=dark?0xff343b47:0xffd6dce4;
  for(boolean on:new boolean[]{true,false}){
   Drawable part;
   if(thumb){
    GradientDrawable dot=new GradientDrawable();dot.setShape(GradientDrawable.OVAL);
    dot.setColor(on?(Color.luminance(BRAND_FILL)>.7f?0xff14181f:0xffffffff):(dark?0xffaab2bf:0xffffffff));
    dot.setSize(dp(c,24),dp(c,24));
    part=new InsetDrawable(dot,dp(c,3));
   }else{
    GradientDrawable track=shape(c,on?BRAND_FILL:off,15);
    track.setSize(dp(c,52),dp(c,30));
    track.setPadding(dp(c,3),0,dp(c,3),0);
    part=track;
   }
   states.addState(on?new int[]{android.R.attr.state_checked}:new int[0],part);
  }
  states.setEnterFadeDuration(160);states.setExitFadeDuration(160);
  return states;
 }
 /** Check box drawn with the shared rounded-square glyphs. */
 static <T extends CompoundButton> T check(T box){
  Context c=box.getContext();
  StateListDrawable states=new StateListDrawable();
  states.addState(new int[]{android.R.attr.state_checked},new Glyph(c,Glyph.Shape.CHECK_ON,accentText(),24));
  states.addState(new int[0],new Glyph(c,Glyph.Shape.CHECK_OFF,MUTED,24));
  box.setButtonDrawable(states);box.setButtonTintList(null);
  box.setTextColor(INK);box.setTextSize(15);
  box.setPadding(dp(c,10),0,0,0);
  box.setMinHeight(dp(c,44));
  box.setBackground(null);
  return box;
 }

 static final String READING_TIMETABLE="正在读取当前学期并逐周核对课表…";
 static LinearLayout.LayoutParams importButtonLayout(Context c){
  LinearLayout.LayoutParams layout=new LinearLayout.LayoutParams(-1,dp(c,52));
  layout.topMargin=dp(c,20);
  return layout;
 }
 public static void field(Context c,EditText f){
  f.setTextColor(INK);f.setTextSize(16);f.setHintTextColor(MUTED);
  GradientDrawable cursor=shape(c,accentText(),1);cursor.setSize(dp(c,2),dp(c,22));f.setTextCursorDrawable(cursor);
  f.setHighlightColor(alpha(accentText(),.25f));
  f.setIncludeFontPadding(false);f.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
  StateListDrawable states=new StateListDrawable();
  GradientDrawable focused=shape(c,SURFACE,16);focused.setStroke(dp(c,1.5f),accentText());
  states.addState(new int[]{android.R.attr.state_focused},focused);
  states.addState(new int[0],shape(c,SURFACE_2,16));
  states.setEnterFadeDuration(120);states.setExitFadeDuration(120);
  f.setBackground(states);
  f.setPadding(dp(c,16),0,dp(c,16),0);
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(c,56));p.topMargin=dp(c,10);f.setLayoutParams(p);
 }
 public static EditText input(Context c,String hint,String value,int type) {
  EditText input=new EditText(c);
  input.setSingleLine(true);
  input.setInputType(type);
  input.setHint(hint);
  input.setText(value);
  field(c,input);
  return input;
 }
 /** Small muted caption placed above a field. */
 static TextView fieldLabel(Context c,String text){
  TextView t=label(c,text,13,MUTED,500);t.setPadding(dp(c,4),dp(c,14),0,0);return t;
 }

 /** Row with an optional coloured icon badge, title, optional subtitle and trailing view. */
 static LinearLayout row(Context c,Glyph.Shape icon,int tone,String title,String subtitle,View trailing,Runnable action){
  LinearLayout row=row(c);
  row.setMinimumHeight(dp(c,58));
  row.setPadding(dp(c,12),dp(c,8),dp(c,12),dp(c,8));
  row.setBackground(ripple(c,Color.TRANSPARENT,18));
  if(icon!=null){
   ImageView badge=glyph(c,icon,deep(tone),20);
   badge.setBackground(shape(c,tint(tone),12));
   LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(dp(c,38),dp(c,38));
   bp.setMarginEnd(dp(c,14));
   row.addView(badge,bp);
  }
  LinearLayout texts=col(c);
  texts.addView(label(c,title,16,INK,500));
  if(subtitle!=null&&!subtitle.isEmpty()){
   TextView sub=label(c,subtitle,13,MUTED,400);sub.setPadding(0,dp(c,2),0,0);texts.addView(sub);
  }
  row.addView(texts,new LinearLayout.LayoutParams(0,-2,1));
  if(trailing!=null){
   LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-2,-2);tp.setMarginStart(dp(c,8));
   row.addView(trailing,tp);
  }
  if(action!=null)row.setOnClickListener(v->action.run());
  return row;
 }
 public static LinearLayout settingRow(Context c,String title,View trailing,Runnable action) {
  return row(c,null,0,title,null,trailing,action);
 }
 /** Full-width choice row that shows a check mark when selected. */
 static LinearLayout option(Context c,String title,boolean selected,Runnable action){
  ImageView mark=glyph(c,Glyph.Shape.CHECK,accentText(),20);
  mark.setVisibility(selected?View.VISIBLE:View.INVISIBLE);
  LinearLayout row=row(c,null,0,title,null,mark,action);
  TextView name=(TextView)((LinearLayout)row.getChildAt(0)).getChildAt(0);
  if(selected){name.setTextColor(accentText());name.setTypeface(font(700));}
  row.setMinimumHeight(dp(c,52));
  row.setBackground(ripple(c,selected?tint(BRAND):Color.TRANSPARENT,16));
  return row;
 }
 /** Rounded group that holds rows (no inner padding so ripples reach the edges). */
 static LinearLayout group(Context c){
  LinearLayout g=col(c);g.setPadding(dp(c,6),dp(c,6),dp(c,6),dp(c,6));g.setBackground(shape(c,SURFACE,24));return g;
 }
 /** Hairline separator used between rows inside a group. */
 static View divider(Context c){
  View v=new View(c);
  v.setBackgroundColor(LINE);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,Math.max(1,dp(c,.75f)));
  lp.setMargins(dp(c,12),0,dp(c,12),0);
  v.setLayoutParams(lp);
  return v;
 }
 /** Circular colour swatch with hairline border and an optional selection mark. */
 static View swatch(Context c,int color,int sizeDp,boolean selected){
  FrameLayout box=new FrameLayout(c);
  GradientDrawable dot=outlined(c,color,sizeDp/2f,selected?accentText():LINE);
  if(selected)dot.setStroke(dp(c,2),accentText());
  box.setBackground(dot);
  int px=dp(c,sizeDp);
  box.setLayoutParams(new LinearLayout.LayoutParams(px,px));
  if(selected){
   int checkInk=Color.luminance(color)>.45f?0xff14181f:0xffffffff;
   ImageView mark=new ImageView(c);
   mark.setImageDrawable(new Glyph(c,Glyph.Shape.CHECK,checkInk,Math.max(12,sizeDp/2)));
   mark.setScaleType(ImageView.ScaleType.CENTER);
   box.addView(mark,new FrameLayout.LayoutParams(-1,-1));
  }
  return box;
 }
 /** Icon, title and hint used for empty lists and pages. */
 static LinearLayout empty(Context c,Glyph.Shape icon,String title,String hint){
  LinearLayout box=col(c);box.setGravity(Gravity.CENTER_HORIZONTAL);
  box.setPadding(dp(c,24),dp(c,40),dp(c,24),dp(c,40));
  ImageView art=glyph(c,icon,accentText(),30);
  art.setBackground(shape(c,tint(BRAND),36));
  box.addView(art,new LinearLayout.LayoutParams(dp(c,72),dp(c,72)));
  TextView t=label(c,title,16,INK,500);t.setGravity(Gravity.CENTER);t.setPadding(0,dp(c,16),0,0);box.addView(t);
  if(hint!=null&&!hint.isEmpty()){TextView h=label(c,hint,13,MUTED,400);h.setGravity(Gravity.CENTER);h.setPadding(0,dp(c,6),0,0);box.addView(h);}
  return box;
 }

 static final TimeInterpolator ENTER=new PathInterpolator(.2f,.9f,.25f,1f);
 static final TimeInterpolator EXIT=new PathInterpolator(.4f,0f,1f,1f);

 /** Floating bottom sheet: slides up, dims the page, and can be dragged down by its header. */
 static final class Sheet extends Dialog {
  private final Activity activity;
  private final LinearLayout panel;
  private boolean closing;
  private ValueAnimator shade;
  private float dim;
  Sheet(Activity activity,LinearLayout panel){
   super(activity);
   this.activity=activity;this.panel=panel;
   FrameLayout host=new FrameLayout(activity);
   int gap=dp(activity,10);
   host.setPadding(gap,0,gap,gap);
   host.setClipToPadding(false);host.setClipChildren(false);
   int width=Math.min(activity.getResources().getDisplayMetrics().widthPixels-2*gap,dp(activity,560));
   host.addView(panel,new FrameLayout.LayoutParams(width,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));
   setContentView(host);
   Window w=getWindow();
   if(w!=null){
    w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
    w.setGravity(Gravity.BOTTOM);w.setLayout(-1,-2);
    w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(0);w.setWindowAnimations(0);
   }
   setCanceledOnTouchOutside(true);
  }
  private void fade(float target,int duration){
   if(shade!=null)shade.cancel();
   shade=ValueAnimator.ofFloat(dim,target);shade.setDuration(duration);
   shade.addUpdateListener(frame->{dim=(float)frame.getAnimatedValue();Window w=getWindow();if(w!=null)w.setDimAmount(dim);});
   shade.start();
  }
  @Override public void show(){
   super.show();
   Window window=getWindow();
   if(window==null)return;
   int screen=activity.getResources().getDisplayMetrics().heightPixels;
   int available=(int)(screen*.86f);
   View host=(View)panel.getParent();
   host.measure(View.MeasureSpec.makeMeasureSpec(activity.getResources().getDisplayMetrics().widthPixels,View.MeasureSpec.EXACTLY),
    View.MeasureSpec.makeMeasureSpec(available,View.MeasureSpec.AT_MOST));
   window.setLayout(-1,Math.min(host.getMeasuredHeight(),available));
   panel.setTranslationY(Math.max(host.getMeasuredHeight(),dp(activity,240)));
   panel.animate().translationY(0).setDuration(340).setInterpolator(ENTER).start();
   fade(.32f,280);
  }
  void settle(){panel.animate().translationY(0).setDuration(240).setInterpolator(ENTER).start();}
  @Override public void dismiss(){
   if(closing)return;
   if(activity.isFinishing()||activity.isDestroyed()||!isShowing()){
    try{super.dismiss();}catch(RuntimeException ignored){}
    return;
   }
   closing=true;
   fade(0,200);
   float distance=panel.getHeight()+dp(activity,24);
   long duration=Math.max(120,Math.round(220*(1-panel.getTranslationY()/Math.max(1,distance))));
   panel.animate().translationY(distance).setDuration(duration).setInterpolator(EXIT)
    .withEndAction(()->{try{super.dismiss();}catch(RuntimeException ignored){}finally{closing=false;}}).start();
  }
  /** Lets the header drag the sheet down; a long or fast pull closes it. */
  void dragBy(View header){
   final float[] start=new float[1];
   final VelocityTracker[] tracker=new VelocityTracker[1];
   header.setOnTouchListener((v,e)->{
    switch(e.getActionMasked()){
     case MotionEvent.ACTION_DOWN:
      panel.animate().cancel();start[0]=e.getRawY()-panel.getTranslationY();
      tracker[0]=VelocityTracker.obtain();tracker[0].addMovement(e);return true;
     case MotionEvent.ACTION_MOVE:
      if(tracker[0]!=null)tracker[0].addMovement(e);
      float offset=e.getRawY()-start[0];
      panel.setTranslationY(offset<0?offset*.18f:offset);
      return true;
     case MotionEvent.ACTION_UP:
     case MotionEvent.ACTION_CANCEL:
      float speed=0;
      if(tracker[0]!=null){tracker[0].addMovement(e);tracker[0].computeCurrentVelocity(1000);speed=tracker[0].getYVelocity();tracker[0].recycle();tracker[0]=null;}
      boolean close=e.getActionMasked()==MotionEvent.ACTION_UP&&
       (panel.getTranslationY()>panel.getHeight()*.28f||speed>dp(activity,900));
      if(close)cancel();else settle();
      return true;
    }
    return false;
   });
  }
 }

 public static Dialog sheet(Activity a,String title,View body){
  LinearLayout root=col(a);
  root.setPadding(dp(a,20),0,dp(a,20),dp(a,20));
  root.setBackground(shape(a,SURFACE,28));
  root.setClickable(true);
  LinearLayout header=col(a);
  View handle=new View(a);handle.setBackground(shape(a,dark?0xff3a414d:0xffd5dae2,3));
  LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(dp(a,36),dp(a,4));
  hp.gravity=Gravity.CENTER;hp.topMargin=dp(a,10);hp.bottomMargin=dp(a,14);
  header.addView(handle,hp);
  TextView heading=label(a,title,20,INK,700);
  heading.setPadding(dp(a,2),0,dp(a,2),0);
  header.addView(heading);
  root.addView(header,new LinearLayout.LayoutParams(-1,-2));
  LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,-2,1);bp.topMargin=dp(a,14);
  root.addView(body,bp);
  Sheet sheet=new Sheet(a,root);
  sheet.dragBy(header);
  return sheet;
 }

 public static Dialog prompt(Activity a,String title,View fields,String primary,
                             Runnable save,String secondary,Runnable alternate) {
  LinearLayout body=col(a);
  ScrollView scroll=new ScrollView(a);
  scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
  scroll.addView(fields);
  body.addView(scroll,new LinearLayout.LayoutParams(-1,-2,1));
  LinearLayout actions=row(a);
  LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(-1,-2);
  ap.topMargin=dp(a,18);
  body.addView(actions,ap);
  Dialog dialog=sheet(a,title,body);
  if(secondary!=null){
   Button other=action(a,secondary,false,()->{dialog.dismiss();alternate.run();});
   if(destructive(secondary))other.setTextColor(DANGER);
   other.setPadding(dp(a,12),0,dp(a,12),0);
   actions.addView(other);
  }
  actions.addView(new View(a),new LinearLayout.LayoutParams(0,1,1));
  Button close=action(a,primary==null?"关闭":"取消",false,dialog::dismiss);
  close.setTextColor(INK_2);
  actions.addView(close);
  if(primary!=null){
   Runnable confirm=()->{try{save.run();dialog.dismiss();}catch(IllegalArgumentException invalid){Toast.makeText(a,invalid.getMessage(),Toast.LENGTH_SHORT).show();}};
   Button go=destructive(primary)?danger(a,primary,confirm):primary(a,primary,confirm);
   LinearLayout.LayoutParams gp=new LinearLayout.LayoutParams(-2,dp(a,48));gp.setMarginStart(dp(a,8));
   actions.addView(go,gp);
  }
  Window w=dialog.getWindow();
  if(w!=null)w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
  return dialog;
 }
 private static boolean destructive(String label){return label.contains("删除")||label.contains("清除");}

 /** Centred rounded panel that scales in, used for compact pickers such as the toolbox. */
 static final class Popup extends Dialog {
  private final Activity activity;private final View panel;private boolean closing;
  Popup(Activity activity,View panel){
   super(activity);this.activity=activity;this.panel=panel;
   setContentView(panel);
   Window w=getWindow();
   if(w!=null){
    w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setGravity(Gravity.CENTER);
    w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(.32f);w.setWindowAnimations(0);
   }
   setCanceledOnTouchOutside(true);
  }
  @Override public void show(){
   super.show();
   panel.setAlpha(0);panel.setScaleX(.92f);panel.setScaleY(.92f);
   panel.animate().alpha(1).scaleX(1).scaleY(1).setDuration(260).setInterpolator(ENTER).start();
  }
  @Override public void dismiss(){
   if(closing)return;
   if(activity.isFinishing()||activity.isDestroyed()||!isShowing()){try{super.dismiss();}catch(RuntimeException ignored){}return;}
   closing=true;
   panel.animate().alpha(0).scaleX(.94f).scaleY(.94f).setDuration(160).setInterpolator(EXIT)
    .withEndAction(()->{try{super.dismiss();}catch(RuntimeException ignored){}finally{closing=false;}}).start();
  }
 }
 static Dialog popup(Activity a,View panel){return new Popup(a,panel);}
}
