package cn.kejian;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ProgressBar;

public final class ProgressCircle extends ProgressBar {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final String[] PERCENT_LABELS = new String[101];
    static {
        for (int value = 0; value <= 100; value++) PERCENT_LABELS[value] = value + "%";
    }
    private int accent = UiKit.BRAND;
    private String countdown;
    private float preview = Float.NaN;
    private float scale = 1f;
    private float downY;
    private float downProgress;
    private boolean dragging;
    private int pointer = -1;
    private ValueAnimator progressAnimation;
    private ValueAnimator scaleAnimation;

    public ProgressCircle(Context context) {
        super(context, null, android.R.attr.progressBarStyleHorizontal);
        setIndeterminate(false);
        setMax(100);
        setClickable(true);
        setFocusable(true);
        paint.setFontFeatureSettings("tnum");
    }

    public void setCountdown(String text) {
        if (text != null && countdown == null && (pointer != -1 || !Float.isNaN(preview))) {
            clearGesture();
        }
        countdown = text;
        setContentDescription(text == null ? null : "距上课 " + text);
        invalidate();
    }

    public void setAccent(int color) {
        accent = color;
        invalidate();
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (countdown != null) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (Math.hypot(event.getX() - getWidth() / 2f, event.getY() - getHeight() / 2f)
                        > Math.min(getWidth(), getHeight()) / 2f) return false;
                cancelProgressAnimation();
                pointer = event.getPointerId(0);
                downY = event.getY();
                downProgress = displayedProgress();
                dragging = false;
                setPressed(true);
                getParent().requestDisallowInterceptTouchEvent(true);
                animateScale(.91f, false);
                return true;
            case MotionEvent.ACTION_MOVE:
                int index = event.findPointerIndex(pointer);
                if (index < 0) return false;
                float dy = downY - event.getY(index);
                dragging |= Math.abs(dy) > ViewConfiguration.get(getContext()).getScaledTouchSlop();
                if (dragging) {
                    preview = Math.max(0, Math.min(100,
                            downProgress + dy * 100 / Math.max(1, getHeight())));
                    postInvalidateOnAnimation();
                }
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                if (event.getPointerId(event.getActionIndex()) != pointer) return true;
                finishGesture(false);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (pointer == -1) return false;
                finishGesture(event.getActionMasked() == MotionEvent.ACTION_UP && !dragging);
                return true;
            default:
                return pointer != -1;
        }
    }

    private void finishGesture(boolean click) {
        pointer = -1;
        setPressed(false);
        getParent().requestDisallowInterceptTouchEvent(false);
        if (click && scale == 1f) scale = .96f;
        animateScale(1f, true);
        if (!Float.isNaN(preview)) returnToLiveProgress();
        if (click) performClick();
    }

    @Override public boolean performClick() {
        super.performClick();
        if (countdown != null) return false;
        // Accessibility and keyboard clicks have no preceding press animation.
        if (scale == 1f && (scaleAnimation == null || !scaleAnimation.isRunning())) {
            scale = .93f;
            animateScale(1f, true);
        }
        return true;
    }

    private float displayedProgress() {
        return Float.isNaN(preview) ? getProgress() : preview;
    }

    private void animateScale(float target, boolean release) {
        if (scaleAnimation != null) scaleAnimation.cancel();
        scaleAnimation = ValueAnimator.ofFloat(scale, target);
        scaleAnimation.setDuration(release ? 360 : 135);
        scaleAnimation.setInterpolator(release ? new OvershootInterpolator(1.7f) : new DecelerateInterpolator());
        scaleAnimation.addUpdateListener(animation -> {
            scale = (float) animation.getAnimatedValue();
            invalidate();
        });
        scaleAnimation.start();
    }

    private void returnToLiveProgress() {
        cancelProgressAnimation();
        float from = displayedProgress();
        preview = from;
        progressAnimation = ValueAnimator.ofFloat(0, 1);
        progressAnimation.setDuration(360);
        progressAnimation.setInterpolator(new DecelerateInterpolator());
        progressAnimation.addUpdateListener(animation -> {
            float fraction = (float) animation.getAnimatedValue();
            preview = fraction == 1f ? Float.NaN : from + (getProgress() - from) * fraction;
            invalidate();
        });
        progressAnimation.start();
    }

    private void cancelProgressAnimation() {
        if (progressAnimation != null) progressAnimation.cancel();
    }

    private void clearGesture() {
        if (pointer != -1 && getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        pointer = -1;
        setPressed(false);
        cancelProgressAnimation();
        if (scaleAnimation != null) scaleAnimation.cancel();
        preview = Float.NaN;
        scale = 1f;
    }

    @Override protected void onDetachedFromWindow() {
        clearGesture();
        super.onDetachedFromWindow();
    }

    private int resolvedArcColor() {
        int arcColor = accent == UiKit.BRAND ? UiKit.BRAND_FILL : accent;
        if (UiKit.dark && Color.luminance(arcColor) < .08f) return UiKit.accentText();
        if (!UiKit.dark && Color.luminance(arcColor) > .85f) return UiKit.accentText();
        return arcColor;
    }

    @Override protected synchronized void onDraw(Canvas canvas) {
        Context context = getContext();
        float x = getWidth() / 2f;
        float y = getHeight() / 2f;
        float maxRadius = Math.min(x, y);
        float stroke = UiKit.dp(context, maxRadius >= UiKit.dp(context, 48) ? 9 : 7);
        float radius = maxRadius - stroke / 2f - UiKit.dp(context, 3);
        if (radius <= 0) return;

        float progress = displayedProgress();
        canvas.save();
        canvas.scale(scale, scale, x, y);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(UiKit.alpha(UiKit.tint(accent), UiKit.dark ? .42f : .60f));
        canvas.drawCircle(x, y, radius, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(UiKit.dark ? UiKit.SURFACE_2 : UiKit.alpha(accent, .14f));
        canvas.drawCircle(x, y, radius, paint);

        paint.setColor(resolvedArcColor());
        canvas.drawArc(x - radius, y - radius, x + radius, y + radius, -90, 3.6f * progress, false, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        if (countdown == null) {
            boolean showSubtitle = radius >= UiKit.dp(context, 54);
            paint.setColor(UiKit.INK);
            paint.setTypeface(UiKit.font(700));
            paint.setTextSize(radius * (showSubtitle ? .42f : .45f));
            float centerY = showSubtitle ? y - radius * .06f : y;
            float baseline = centerY - (paint.ascent() + paint.descent()) / 2;
            int whole = (int) progress;
            float fraction = progress - whole;
            paint.setAlpha(Math.round(255 * (1 - fraction)));
            canvas.drawText(PERCENT_LABELS[whole], x, baseline - radius * .17f * fraction, paint);
            if (fraction > 0 && whole < 100) {
                paint.setAlpha(Math.round(255 * fraction));
                canvas.drawText(PERCENT_LABELS[whole + 1], x, baseline + radius * .17f * (1 - fraction), paint);
            }
            paint.setAlpha(255);
            if (showSubtitle) {
                paint.setColor(UiKit.MUTED);
                paint.setTypeface(UiKit.font(500));
                paint.setTextSize(radius * .21f);
                canvas.drawText("课程进度", x, y + radius * .36f, paint);
            }
        } else {
            paint.setColor(UiKit.MUTED);
            paint.setTypeface(UiKit.font(500));
            paint.setTextSize(radius * .22f);
            canvas.drawText("距上课", x, y - radius * .14f, paint);
            paint.setColor(UiKit.INK);
            paint.setTypeface(UiKit.font(700));
            paint.setTextSize(radius * .31f);
            float width = paint.measureText(countdown);
            if (width > radius * 1.48f) paint.setTextSize(paint.getTextSize() * radius * 1.48f / width);
            canvas.drawText(countdown, x, y + radius * .30f, paint);
        }
        canvas.restore();
    }
}
