package com.rootminusone8004.pynb.view;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class ZoomableImageViewTest {

    @Test
    public void smallContentIsCentered() {
        assertEquals(50f, ZoomableImageView.getFixTranslation(0, 300, 200), 0f);
        assertEquals(-30f, ZoomableImageView.getFixTranslation(80, 300, 200), 0f);
    }

    @Test
    public void largeContentLeavesNoGap() {
        assertEquals(0f, ZoomableImageView.getFixTranslation(-50, 300, 500), 0f);
        assertEquals(-10f, ZoomableImageView.getFixTranslation(10, 300, 500), 0f);
        assertEquals(50f, ZoomableImageView.getFixTranslation(-250, 300, 500), 0f);
    }
}
