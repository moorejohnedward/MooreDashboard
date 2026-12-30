package com.moore.dashboard;

/** The few drawing calls Board needs, so the same board draws on the phone and in a desktop preview. */
public interface Pen {
    int LEFT = 0, CENTER = 1, RIGHT = 2;

    void fill(float[] xy, int color);

    void stroke(float[] xy, boolean close, float width, int color);

    /** y is the baseline. */
    void text(String s, float x, float y, float size, boolean bold, int align, int color);

    float measure(String s, float size, boolean bold);
}
