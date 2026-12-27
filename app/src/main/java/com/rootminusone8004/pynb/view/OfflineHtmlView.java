package com.rootminusone8004.pynb.view;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Color;
import android.util.Base64;
import android.util.LruCache;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Shows an HTML or SVG output. The content comes from the notebook and is not trusted: scripts,
 * network, files and navigation are all disabled.
 */
@SuppressLint("ViewConstructor")
public class OfflineHtmlView extends WebView {

    private static final int MAX_HEIGHT_DP = 480;
    /** Last height per output, so that scrolling back to a cell doesn't make the list jump. */
    private static final LruCache<Integer, Integer> HEIGHTS = new LruCache<>(128);

    private final int cacheKey;

    public static OfflineHtmlView forHtml(Context context, Object output, String html, int textColor) {
        String style = String.format(Locale.ROOT, "body{color:#%06X;}"
                + "table{border-collapse:collapse;}td,th{padding:3px 8px;border:1px solid #8884;}", textColor & 0xFFFFFF);
        return new OfflineHtmlView(context, output, style, html);
    }

    public static OfflineHtmlView forSvg(Context context, Object output, String svg) {
        // As an image, an SVG can't run scripts or load anything. Plots expect a white page.
        String data = Base64.encodeToString(svg.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
        return new OfflineHtmlView(context, output, "body{background:#fff;}img{display:block;max-width:100%;height:auto;margin:auto;}",
                "<img src='data:image/svg+xml;base64," + data + "'>");
    }

    private OfflineHtmlView(Context context, Object output, String style, String body) {
        super(context);
        cacheKey = System.identityHashCode(output);
        setBackgroundColor(Color.TRANSPARENT);
        setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        WebSettings s = getSettings();
        s.setJavaScriptEnabled(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setBlockNetworkLoads(true);
        setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return true; // never leave the output
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                view.requestLayout();
            }
        });

        loadDataWithBaseURL(null, "<!DOCTYPE html><html><head><meta charset='utf-8'>"
                + "<meta http-equiv='Content-Security-Policy' content=\"default-src 'none'; "
                + "style-src 'unsafe-inline'; img-src data:; font-src data:\">"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>body{margin:4px;font:13px sans-serif;}" + style + "</style></head><body>"
                + body + "</body></html>", "text/html", "utf-8", null);
    }

    public void setFontScale(float scale) {
        getSettings().setTextZoom(Math.round(100 * scale));
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        // Long outputs scroll inside the view instead of making it as tall as a book.
        int max = Math.round(MAX_HEIGHT_DP * getResources().getDisplayMetrics().density);
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST));
        Integer last = HEIGHTS.get(cacheKey);
        if (getContentHeight() == 0 && last != null) {
            setMeasuredDimension(getMeasuredWidth(), last); // still loading
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (h > 0 && getContentHeight() > 0) HEIGHTS.put(cacheKey, h);
    }

    @SuppressLint("ClickableViewAccessibility") // only decides who scrolls
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN && getParent() != null
                && (canScrollVertically(1) || canScrollVertically(-1))) {
            getParent().requestDisallowInterceptTouchEvent(true);
        }
        return super.onTouchEvent(event);
    }
}
