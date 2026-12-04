package cn.kejian;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.view.View;
import android.widget.LinearLayout;
import org.json.JSONObject;

enum School {
 WFU("潍坊学院", "潍坊学院"),
 AUST("安徽理工大学", "安徽理工大学");

 final String name, label;
 School(String name, String label) { this.name = name; this.label = label; }

 static School current(Context context) {
  return valueOf(context.getSharedPreferences("school", 0).getString("selected", "WFU"));
 }

 static School from(JSONObject data) {
  return valueOf(data.optString("school", "WFU"));
 }

 void select(Context context) {
  context.getSharedPreferences("school", 0).edit().putString("selected", name()).apply();
 }

 static View loginSelector(Activity activity, School shown,
                           java.util.function.BooleanSupplier busy) {
  return UiKit.row(activity, Glyph.Shape.SCHOOL, UiKit.BRAND,
   shown.label, "点击切换学校", UiKit.value(activity, "切换"), () -> {
    if (busy.getAsBoolean()) return;
    LinearLayout body = UiKit.group(activity);
    body.setBackground(UiKit.outlined(activity, UiKit.SURFACE_2, 22, UiKit.LINE));
    Dialog panel = UiKit.sheet(activity, "选择学校", body);
    School[] all = values();
    for (int i = 0; i < all.length; i++) {
     if (i > 0) body.addView(UiKit.divider(activity));
     School school = all[i];
     body.addView(UiKit.option(activity, school.label, school == shown, () -> {
      panel.dismiss();
      if (school == shown || busy.getAsBoolean()) return;
      school.select(activity);
      Class<?> target = school.importActivity();
      activity.startActivity(new Intent(activity, target).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
      if (Build.VERSION.SDK_INT >= 34) {
       activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0);
      }
      activity.finish();
      activity.overridePendingTransition(0, 0);
     }));
    }
    panel.show();
   });
 }

 Class<?> importActivity() {
  return switch (this) {
   case WFU -> ImportActivity.class;
   case AUST -> AustImportActivity.class;
  };
 }
}
