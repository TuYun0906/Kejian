package cn.kejian;

import android.app.Activity;
import android.graphics.Outline;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.function.BooleanSupplier;

final class LoginForm {
 final LinearLayout root, card;
 final EditText account, password, code;
 final ImageView image;
 final TextView status;
 final Button submit, refresh;

 LoginForm(Activity activity, School school, BooleanSupplier busy, Runnable login, Runnable captcha) {
  UiKit.apply(activity);
  UiKit.systemBars(activity);
  root = UiKit.col(activity);
  root.setBackgroundColor(UiKit.BG);
  root.setOnApplyWindowInsetsListener((v, in) -> {
   int pad = UiKit.dp(activity, 20);
   v.setPadding(in.getSystemWindowInsetLeft() + pad, in.getSystemWindowInsetTop() + UiKit.dp(activity, 12),
    in.getSystemWindowInsetRight() + pad, in.getSystemWindowInsetBottom() + pad);
   return in;
  });

  root.addView(UiKit.iconButton(activity, Glyph.Shape.BACK, "返回", true, activity::finish),
   new LinearLayout.LayoutParams(UiKit.dp(activity, 44), UiKit.dp(activity, 44)));

  TextView heading = UiKit.label(activity, "连接你的课表", 28, UiKit.INK, 700);
  heading.setPadding(0, UiKit.dp(activity, 14), 0, UiKit.dp(activity, 4));
  root.addView(heading);
  root.addView(UiKit.label(activity, "当前学期 · 本地保存 · 离线可用", 13, UiKit.MUTED, 400));

  LinearLayout schoolCard = UiKit.group(activity);
  LinearLayout.LayoutParams scp = new LinearLayout.LayoutParams(-1, -2);
  scp.topMargin = UiKit.dp(activity, 18);
  schoolCard.addView(School.loginSelector(activity, school, busy));
  root.addView(schoolCard, scp);

  LinearLayout statusBanner = UiKit.row(activity);
  statusBanner.setPadding(UiKit.dp(activity, 14), UiKit.dp(activity, 10),
   UiKit.dp(activity, 14), UiKit.dp(activity, 10));
  statusBanner.setBackground(UiKit.outlined(activity, UiKit.SURFACE_2, 16, UiKit.LINE));
  ImageView infoIcon = UiKit.glyph(activity, Glyph.Shape.INFO, UiKit.accentText(), 17);
  LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(UiKit.dp(activity, 17), UiKit.dp(activity, 17));
  ip.setMarginEnd(UiKit.dp(activity, 8));
  statusBanner.addView(infoIcon, ip);
  status = UiKit.label(activity, "正在连接学校教务系统…", 13.5f, UiKit.INK_2, 400);
  statusBanner.addView(status, new LinearLayout.LayoutParams(0, -2, 1));
  LinearLayout.LayoutParams sbp = new LinearLayout.LayoutParams(-1, -2);
  sbp.topMargin = UiKit.dp(activity, 12);
  sbp.bottomMargin = UiKit.dp(activity, 14);
  root.addView(statusBanner, sbp);

  card = UiKit.card(activity);
  root.addView(card);
  card.addView(UiKit.fieldLabel(activity, "账号"));
  account = UiKit.input(activity, "学号 / 手机号", "", 1);
  account.setSaveEnabled(false);
  card.addView(account);

  card.addView(UiKit.fieldLabel(activity, "密码"));
  password = UiKit.input(activity, "请输入密码", "", 129);
  password.setSaveEnabled(false);
  card.addView(password);

  image = new ImageView(activity);
  image.setVisibility(View.GONE);
  image.setScaleType(ImageView.ScaleType.FIT_CENTER);
  image.setContentDescription("图形验证码，点击刷新");
  image.setOutlineProvider(new ViewOutlineProvider() {
   @Override public void getOutline(View view, Outline outline) {
    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), UiKit.dp(activity, 14));
   }
  });
  image.setClipToOutline(true);
  image.setOnClickListener(v -> captcha.run());
  LinearLayout.LayoutParams imp = new LinearLayout.LayoutParams(-1, UiKit.dp(activity, 64));
  imp.topMargin = UiKit.dp(activity, 12);
  card.addView(image, imp);

  code = UiKit.input(activity, "图形验证码", "", 1);
  code.setVisibility(View.GONE);
  code.setSaveEnabled(false);
  card.addView(code);

  refresh = UiKit.action(activity, "看不清？刷新图形验证码", false, captcha);
  refresh.setVisibility(View.GONE);
  refresh.setTextSize(13.5f);
  card.addView(refresh);

  submit = UiKit.primary(activity, "登录并导入课表", login);
  card.addView(submit, UiKit.importButtonLayout(activity));

  LinearLayout footer = UiKit.row(activity);
  footer.setGravity(Gravity.CENTER);
  footer.setPadding(0, UiKit.dp(activity, 18), 0, 0);
  ImageView lock = UiKit.glyph(activity, Glyph.Shape.LOCK, UiKit.MUTED, 14);
  LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(UiKit.dp(activity, 14), UiKit.dp(activity, 14));
  lp.setMarginEnd(UiKit.dp(activity, 6));
  footer.addView(lock, lp);
  footer.addView(UiKit.label(activity, "密码及验证码仅用于官方认证，不保存在课表中。", 12, UiKit.MUTED, 400));
  root.addView(footer);
 }

 void show(Activity activity) {
  ScrollView scroll = new ScrollView(activity);
  scroll.setBackgroundColor(UiKit.BG);
  scroll.setFillViewport(true);
  scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
  if (UiKit.wide(activity)) {
   FrameLayout host = new FrameLayout(activity);
   int width = Math.min(activity.getResources().getDisplayMetrics().widthPixels, UiKit.dp(activity, 480));
   host.addView(root, new FrameLayout.LayoutParams(width, -2, Gravity.CENTER_HORIZONTAL));
   scroll.addView(host);
  } else {
   scroll.addView(root);
  }
  activity.setContentView(scroll);
 }
}
