package com.wealth.sms;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

// The look of the one screen, the same dark theme as the Wealth website (its tokens.css): navy ground, panel cards, mint green for the main action, pale blue accents. Built in code, no layout files.
final class Ui {

    static final int GROUND = 0xFF0B1220;
    static final int CARD = 0xFF121D30;
    static final int LINE = 0xFF26364E;
    static final int LINE_STRONG = 0xFF35496A;
    static final int TEXT = 0xFFEEF4FF;
    static final int MUTED = 0xFF8FA2BD;
    static final int BODY = 0xFFB8C5DA;
    static final int BLUE = 0xFF83AAFF;
    static final int BLUE_SOFT = 0xFF1B2A44;
    static final int CHIP_TEXT = 0xFF83AAFF;
    static final int CHIP = 0xFF1B2A44;
    static final int GREEN = 0xFF6CE0B0;
    static final int GREEN_SOFT = 0xFF14302C;
    static final int AMBER = 0xFFF5C26B;
    static final int AMBER_SOFT = 0xFF33301C;
    static final int RED = 0xFFFF8F9A;
    static final int RED_SOFT = 0xFF3A1E24;
    static final int GREY = 0xFF8FA2BD;
    static final int FIELD = 0xFF0B1220;

    private Ui() {
    }

    static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable rounded(int fill, int stroke, int radiusDp, Context context) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(context, radiusDp));
        if (stroke != 0) {
            drawable.setStroke(dp(context, 1), stroke);
        }
        return drawable;
    }

    // A white card with a thin border; children stack vertically with a small gap.
    static LinearLayout card(Context context) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(context, 16);
        card.setPadding(pad, pad, pad, pad);
        card.setBackground(rounded(CARD, LINE, 16, context));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(context, 14);
        card.setLayoutParams(params);
        return card;
    }

    static LinearLayout row(Context context) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    static TextView text(Context context, String value, int sizeSp, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        if (bold) {
            view.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return view;
    }

    static TextView title(Context context, String value) {
        return text(context, value, 16, TEXT, true);
    }

    static TextView body(Context context, String value) {
        TextView view = text(context, value, 13, BODY, false);
        view.setPadding(0, dp(context, 6), 0, 0);
        return view;
    }

    // A small rounded badge: "On" in green, "Waiting" in amber, a sender name in blue.
    static TextView chip(Context context, String value, int fill, int color) {
        TextView chip = text(context, value, 12, color, true);
        chip.setPadding(dp(context, 10), dp(context, 5), dp(context, 10), dp(context, 5));
        chip.setBackground(rounded(fill, 0, 999, context));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.rightMargin = dp(context, 6);
        params.topMargin = dp(context, 6);
        chip.setLayoutParams(params);
        return chip;
    }

    private static Button base(Context context, String label, int fill, int stroke, int color, int heightDp) {
        Button button = new Button(context);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(14);
        button.setTextColor(color);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setBackground(rounded(fill, stroke, 12, context));
        button.setPadding(dp(context, 16), 0, dp(context, 16), 0);
        button.setMinHeight(dp(context, heightDp));
        button.setMinimumHeight(dp(context, heightDp));
        button.setStateListAnimator(null);
        return button;
    }

    static Button primary(Context context, String label) {
        Button button = base(context, label, GREEN, 0, GROUND, 48);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(context, 12);
        button.setLayoutParams(params);
        return button;
    }

    static Button secondary(Context context, String label) {
        Button button = base(context, label, Color.TRANSPARENT, LINE_STRONG, TEXT, 48);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(context, 12);
        button.setLayoutParams(params);
        return button;
    }

    // A small action in blue on a soft blue ground, for the end of a row.
    static Button small(Context context, String label) {
        Button button = base(context, label, BLUE_SOFT, 0, BLUE, 36);
        button.setTextSize(13);
        button.setPadding(dp(context, 12), 0, dp(context, 12), 0);
        return button;
    }

    static Button danger(Context context, String label) {
        Button button = base(context, label, Color.TRANSPARENT, LINE, RED, 36);
        button.setTextSize(13);
        button.setPadding(dp(context, 12), 0, dp(context, 12), 0);
        return button;
    }

    static EditText field(Context context, String hint) {
        EditText field = new EditText(context);
        field.setHint(hint);
        field.setSingleLine(true);
        field.setTextSize(14);
        field.setTextColor(TEXT);
        field.setHintTextColor(GREY);
        field.setBackground(rounded(FIELD, LINE_STRONG, 10, context));
        field.setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10));
        field.setMinHeight(dp(context, 44));
        return field;
    }

    static View dot(Context context, int color) {
        View dot = new View(context);
        dot.setBackground(rounded(color, 0, 999, context));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(context, 10), dp(context, 10));
        params.rightMargin = dp(context, 10);
        dot.setLayoutParams(params);
        return dot;
    }

    static View divider(Context context) {
        View line = new View(context);
        line.setBackgroundColor(LINE);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 1));
        params.topMargin = dp(context, 12);
        params.bottomMargin = dp(context, 4);
        line.setLayoutParams(params);
        return line;
    }

    static LinearLayout.LayoutParams grow() {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    }
}
