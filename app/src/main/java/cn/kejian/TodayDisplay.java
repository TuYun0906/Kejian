package cn.kejian;

import android.content.Context;
import android.content.SharedPreferences;

enum TodayDisplay {
    ROOM("显示教室", true),
    TIME("显示上课时间", true),
    TEACHER("显示教师", true),
    STATUS("显示课程状态", true),
    COUNTDOWN("显示倒计时", true),
    PROGRESS("显示进度圆环", true),
    NEXT("显示下一门课", true),
    ACCENT("使用主题色突出当前课程", true),
    COMPLETED_DETAILS("已结束课程显示详细信息", false);

    final String label;
    private final boolean defaultValue;

    TodayDisplay(String label, boolean defaultValue) {
        this.label = label;
        this.defaultValue = defaultValue;
    }

    boolean enabled(SharedPreferences prefs) {
        return prefs.getBoolean(name(), defaultValue);
    }

    static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences("today_display", Context.MODE_PRIVATE);
    }
}
