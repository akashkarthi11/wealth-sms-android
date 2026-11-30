package com.wealth.sms;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

// Lays children out left to right and wraps to the next line when a row is full (the chips under a bank). Each child's margins are honoured.
final class FlowLayout extends ViewGroup {

    FlowLayout(Context context) {
        super(context);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight();
        int x = 0;
        int y = 0;
        int rowHeight = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) {
                continue;
            }
            measureChild(child, widthSpec, heightSpec);
            MarginLayoutParams margins = (MarginLayoutParams) child.getLayoutParams();
            int childWidth = child.getMeasuredWidth() + margins.leftMargin + margins.rightMargin;
            int childHeight = child.getMeasuredHeight() + margins.topMargin + margins.bottomMargin;
            if (x + childWidth > width && x > 0) {
                x = 0;
                y += rowHeight;
                rowHeight = 0;
            }
            x += childWidth;
            rowHeight = Math.max(rowHeight, childHeight);
        }
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), y + rowHeight + getPaddingTop() + getPaddingBottom());
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        int width = right - left - getPaddingLeft() - getPaddingRight();
        int x = getPaddingLeft();
        int y = getPaddingTop();
        int rowHeight = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) {
                continue;
            }
            MarginLayoutParams margins = (MarginLayoutParams) child.getLayoutParams();
            int childWidth = child.getMeasuredWidth() + margins.leftMargin + margins.rightMargin;
            int childHeight = child.getMeasuredHeight() + margins.topMargin + margins.bottomMargin;
            if (x + childWidth > width + getPaddingLeft() && x > getPaddingLeft()) {
                x = getPaddingLeft();
                y += rowHeight;
                rowHeight = 0;
            }
            child.layout(x + margins.leftMargin, y + margins.topMargin, x + margins.leftMargin + child.getMeasuredWidth(), y + margins.topMargin + child.getMeasuredHeight());
            x += childWidth;
            rowHeight = Math.max(rowHeight, childHeight);
        }
    }

    @Override
    protected LayoutParams generateDefaultLayoutParams() {
        return new MarginLayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
    }

    @Override
    protected LayoutParams generateLayoutParams(LayoutParams params) {
        return params instanceof MarginLayoutParams ? params : new MarginLayoutParams(params);
    }

    @Override
    protected boolean checkLayoutParams(LayoutParams params) {
        return params instanceof MarginLayoutParams;
    }
}
