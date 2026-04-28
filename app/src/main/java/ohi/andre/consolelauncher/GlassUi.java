package ohi.andre.consolelauncher;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

public final class GlassUi {

    private static final float BLUR_RADIUS = 14f;
    private static final long INPUT_FOCUS_DURATION_MS = 130L;
    private static final long CARD_APPEAR_DURATION_MS = 150L;

    private GlassUi() {}

    public static boolean isDarkMode(Context context) {
        int nightMode = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return nightMode == Configuration.UI_MODE_NIGHT_YES;
    }

    public static int getPrimaryTextColor(Context context) {
        return isDarkMode(context) ? Color.WHITE : Color.BLACK;
    }

    public static int getOverlayTint(Context context) {
        return Color.parseColor(isDarkMode(context) ? "#66000000" : "#66FFFFFF");
    }

    public static int getInputFillColor(Context context, boolean focused) {
        if (focused) {
            return isDarkMode(context) ? Color.parseColor("#4DFFFFFF") : Color.parseColor("#52FFFFFF");
        }
        return Color.parseColor("#33FFFFFF");
    }

    public static int getInputStrokeColor(Context context, boolean focused) {
        if (focused) {
            return isDarkMode(context) ? Color.parseColor("#CCFFFFFF") : Color.parseColor("#66FFFFFF");
        }
        return Color.parseColor("#88FFFFFF");
    }

    public static int getSuggestionFillColor() {
        return Color.parseColor("#22FFFFFF");
    }

    public static int getTextShadowColor(Context context) {
        return isDarkMode(context) ? Color.parseColor("#40000000") : Color.parseColor("#33000000");
    }

    public static Drawable createInputBarBackground(Context context, boolean focused) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setCornerRadius(dp(context, 16));
        drawable.setColor(getInputFillColor(context, focused));
        drawable.setStroke(dp(context, 1), getInputStrokeColor(context, focused));
        return drawable;
    }

    public static Drawable createSuggestionBackground(Context context) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setCornerRadius(dp(context, 12));
        drawable.setColor(getSuggestionFillColor());
        drawable.setStroke(dp(context, 1), Color.parseColor("#38FFFFFF"));
        return drawable;
    }

    public static Drawable createToolbarBackground(Context context) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setCornerRadius(dp(context, 14));
        drawable.setColor(isDarkMode(context) ? Color.parseColor("#18FFFFFF") : Color.parseColor("#24FFFFFF"));
        return drawable;
    }

    public static void applyGlassBackground(View glassView, boolean blurEnabled) {
        glassView.setBackgroundColor(getOverlayTint(glassView.getContext()));

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (blurEnabled) {
                glassView.setRenderEffect(RenderEffect.createBlurEffect(BLUR_RADIUS, BLUR_RADIUS, Shader.TileMode.CLAMP));
            } else {
                glassView.setRenderEffect(null);
            }
        }
    }

    public static void applyTextShadow(TextView textView) {
        textView.setShadowLayer(dp(textView.getContext(), 1), 0f, dp(textView.getContext(), 1), getTextShadowColor(textView.getContext()));
    }

    public static void applyIconTint(ImageView imageView, Context context) {
        imageView.setColorFilter(getPrimaryTextColor(context));
    }

    public static void styleSuggestionCard(View view, Context context) {
        view.setBackground(createSuggestionBackground(context));
        view.setElevation(dp(context, 5));
        view.setClipToOutline(false);
        view.setOutlineProvider(new RoundedOutlineProvider(dp(context, 12)));
        view.setPadding(dp(context, 14), dp(context, 10), dp(context, 14), dp(context, 10));
    }

    public static void animateSuggestionIn(View view) {
        view.setAlpha(0f);
        view.setScaleX(0.95f);
        view.setScaleY(0.95f);
        view.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(CARD_APPEAR_DURATION_MS)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    public static void applyInputContainerStyle(View container, Context context, boolean focused) {
        container.setBackground(createInputBarBackground(context, focused));
        container.setElevation(dp(context, focused ? 10 : 8));
        container.setOutlineProvider(new RoundedOutlineProvider(dp(context, 16)));
        container.setClipToOutline(false);
    }

    public static void attachInputFocusAnimation(final View container, View focusSource) {
        final Context context = container.getContext();
        applyInputContainerStyle(container, context, focusSource.hasFocus());

        focusSource.setOnFocusChangeListener((v, hasFocus) -> animateInputFocus(container, context, hasFocus));
    }

    public static void animateInputFocus(final View container, Context context, boolean focused) {
        Drawable background = container.getBackground();
        int startFill = getInputFillColor(context, !focused);
        int endFill = getInputFillColor(context, focused);
        int startStroke = getInputStrokeColor(context, !focused);
        int endStroke = getInputStrokeColor(context, focused);

        if (background instanceof GradientDrawable) {
            ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(INPUT_FOCUS_DURATION_MS);
            animator.setInterpolator(new DecelerateInterpolator());
            ArgbEvaluator evaluator = new ArgbEvaluator();
            GradientDrawable drawable = (GradientDrawable) background.mutate();
            animator.addUpdateListener(animation -> {
                float fraction = animation.getAnimatedFraction();
                int fill = (int) evaluator.evaluate(fraction, startFill, endFill);
                int stroke = (int) evaluator.evaluate(fraction, startStroke, endStroke);
                drawable.setColor(fill);
                drawable.setStroke(dp(context, 1), stroke);
            });
            animator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    applyInputContainerStyle(container, context, focused);
                }
            });
            animator.start();
        } else {
            applyInputContainerStyle(container, context, focused);
        }
    }

    public static int dp(Context context, int value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, context.getResources().getDisplayMetrics()));
    }

    public static float dp(Context context, float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, context.getResources().getDisplayMetrics());
    }

    private static final class RoundedOutlineProvider extends ViewOutlineProvider {
        private final float radius;

        private RoundedOutlineProvider(float radius) {
            this.radius = radius;
        }

        @Override
        public void getOutline(View view, Outline outline) {
            outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
        }
    }
}
