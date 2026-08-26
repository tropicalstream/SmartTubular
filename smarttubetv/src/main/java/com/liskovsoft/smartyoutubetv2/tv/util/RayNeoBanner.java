package com.liskovsoft.smartyoutubetv2.tv.util;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.liskovsoft.smartyoutubetv2.common.utils.RayNeoDeviceUtil;

/**
 * A short message that both eyes can actually read.
 *
 * WHY NOT Toast. RayNeoMirrorHelper puts the app's content in the left half of
 * the 1280x480 panel and binds a MirroringView to that VIEW for the right half,
 * so the right eye is a live copy of the left eye's view tree. A Toast is not
 * in that tree — Android adds it straight to the WindowManager as its own
 * window — so there is nothing for the mirror to copy. It is then laid out
 * against the real 1280px panel while this app has overridden widthPixels to
 * 640, so it lands centred on the physical screen: across the seam, or in one
 * lens. Every message the voice search showed was arriving that way.
 *
 * A banner added INSIDE the content view inherits the mirroring for free. No
 * new mirroring code, no SDK call — it is simply in the tree that is already
 * being copied.
 *
 * On anything that is not a RayNeo device this falls back to a plain Toast,
 * because there is no second eye to serve and the system's own placement is
 * the right one.
 */
public final class RayNeoBanner {

    private static final Handler UI = new Handler(Looper.getMainLooper());
    /** Long enough to read a short line aloud; matches Toast.LENGTH_SHORT. */
    private static final long SHOW_MS = 2600L;
    /** Kept clear of the fold between the two eye views. */
    private static final int SIDE_MARGIN_DP = 24;
    private static final int BOTTOM_MARGIN_DP = 36;

    private static TextView sBanner;
    private static Runnable sHide;

    private RayNeoBanner() { }

    public static void show(Activity activity, String message) {
        if (activity == null || message == null) {
            return;
        }
        if (!RayNeoDeviceUtil.isRayNeoDevice()) {
            android.widget.Toast.makeText(activity, message,
                    android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        UI.post(() -> showOnUi(activity, message));
    }

    private static void showOnUi(Activity activity, String message) {
        try {
            FrameLayout content = activity.findViewById(android.R.id.content);
            if (content == null || content.getChildCount() == 0) {
                return;
            }
            // The FIRST child is the app's content — the view RayNeoMirrorHelper
            // resized to the left half and handed to MirroringView. The helper's
            // own mirror view is a later sibling, so attaching here (and not to
            // the frame) is what puts the banner inside what gets copied.
            View source = content.getChildAt(0);
            if (!(source instanceof ViewGroup)) {
                return;
            }
            ViewGroup host = (ViewGroup) source;

            if (sBanner == null || sBanner.getParent() != host) {
                detach();
                sBanner = build(activity);
                host.addView(sBanner);
            }
            sBanner.setText(message);
            sBanner.setVisibility(View.VISIBLE);
            // Above the app's own chrome; the mirror view sits higher still and
            // is a sibling of the content, so this cannot cover it.
            sBanner.bringToFront();

            if (sHide != null) {
                UI.removeCallbacks(sHide);
            }
            sHide = RayNeoBanner::detach;
            UI.postDelayed(sHide, SHOW_MS);
        } catch (Throwable ignored) {
            // A message is never worth a crash — fall silent instead.
        }
    }

    private static TextView build(Activity activity) {
        TextView tv = new TextView(activity);
        int padH = dp(activity, 18);
        int padV = dp(activity, 10);
        tv.setPadding(padH, padV, padH, padV);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        tv.setMaxLines(2);
        tv.setGravity(Gravity.CENTER);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(235, 18, 18, 20));
        bg.setCornerRadius(dp(activity, 10));
        bg.setStroke(dp(activity, 1), Color.argb(120, 150, 200, 255));
        tv.setBackground(bg);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        // Bottom-centre of the LEFT-HALF content view, which is this app's
        // whole coordinate space — so "centred" here really is centred in the
        // eye, which is exactly what a system Toast could not do.
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        lp.leftMargin = dp(activity, SIDE_MARGIN_DP);
        lp.rightMargin = dp(activity, SIDE_MARGIN_DP);
        lp.bottomMargin = dp(activity, BOTTOM_MARGIN_DP);
        tv.setLayoutParams(lp);
        tv.setElevation(2000f);
        return tv;
    }

    /** Remove the banner; safe to call when there is nothing to remove. */
    public static void detach() {
        try {
            if (sBanner != null && sBanner.getParent() instanceof ViewGroup) {
                ((ViewGroup) sBanner.getParent()).removeView(sBanner);
            }
        } catch (Throwable ignored) {
        }
        sBanner = null;
        sHide = null;
    }

    private static int dp(Activity a, int value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP,
                value, a.getResources().getDisplayMetrics()));
    }
}
