package com.rootminusone8004.pynb.model;

import java.io.Serializable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Represents a single output from a Jupyter code cell.
 * Handles stream (stdout/stderr), execute_result, display_data, and error.
 */
public class CellOutput implements Serializable {
    private String outputType;
    private String name; // e.g. "stdout" or "stderr"
    private String text;
    private Integer executionCount;
    private String ename;
    private String evalue;
    private List<String> traceback;
    private Map<String, String> data = new HashMap<>();
    /** Original nbformat JSON of this output, written back unchanged when saving. */
    private transient org.json.JSONObject rawJson;

    public CellOutput() {}

    public String getOutputType() {
        return outputType;
    }

    public void setOutputType(String outputType) {
        this.outputType = outputType;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public Integer getExecutionCount() {
        return executionCount;
    }

    public void setExecutionCount(Integer executionCount) {
        this.executionCount = executionCount;
    }

    public String getEname() {
        return ename;
    }

    public void setEname(String ename) {
        this.ename = ename;
    }

    public String getEvalue() {
        return evalue;
    }

    public void setEvalue(String evalue) {
        this.evalue = evalue;
    }

    public List<String> getTraceback() {
        return traceback;
    }

    public void setTraceback(List<String> traceback) {
        this.traceback = traceback;
    }

    public Map<String, String> getData() {
        return data;
    }

    public void setData(Map<String, String> data) {
        this.data = data;
    }

    public org.json.JSONObject getRawJson() {
        return rawJson;
    }

    public void setRawJson(org.json.JSONObject rawJson) {
        this.rawJson = rawJson;
    }

    public boolean isStream() {
        return "stream".equalsIgnoreCase(outputType);
    }

    public boolean isError() {
        return "error".equalsIgnoreCase(outputType);
    }

    public boolean isExecuteResult() {
        return "execute_result".equalsIgnoreCase(outputType);
    }

    public boolean isDisplayData() {
        return "display_data".equalsIgnoreCase(outputType);
    }

    /** Picture types Android can decode, best first. */
    static final String[] IMAGE_TYPES = {"image/png", "image/jpeg", "image/webp", "image/gif", "image/bmp"};

    /** How an output is shown. */
    public enum Display { IMAGE, SVG, ERROR, TEXT, HTML, LATEX, MARKDOWN, UNSUPPORTED, NOTHING }

    /** Python's default description of an object, e.g. {@code <IPython.core.display.HTML object>}. */
    private static final java.util.regex.Pattern OBJECT_DESCRIPTION =
            java.util.regex.Pattern.compile("\\s*<[^<>\\n]+>\\s*");

    /**
     * Picks the best format this app can show. Plain text wins over HTML and LaTeX, unless it is
     * just an object's description.
     */
    public Display getDisplay() {
        if (hasImage()) return Display.IMAGE;
        if (isError()) return Display.ERROR;
        if (has("image/svg+xml")) return Display.SVG;
        String plain = getPlainText();
        boolean hasText = plain != null && !plain.isEmpty();
        if (hasText && (isStream() || !OBJECT_DESCRIPTION.matcher(plain).matches())) return Display.TEXT;
        if (has("text/html")) return Display.HTML;
        if (has("text/latex")) return Display.LATEX;
        if (has("text/markdown")) return Display.MARKDOWN;
        if (data != null) {
            for (String type : data.keySet()) {
                if (!type.equals("text/plain") && has(type)) return Display.UNSUPPORTED;
            }
        }
        return hasText ? Display.TEXT : Display.NOTHING;
    }

    private boolean has(String type) {
        String value = data != null ? data.get(type) : null;
        return value != null && !value.trim().isEmpty();
    }

    public boolean hasImage() {
        return getImageBase64() != null;
    }

    public String getImageBase64() {
        for (String type : IMAGE_TYPES) {
            if (has(type)) return data.get(type);
        }
        return null;
    }

    public boolean hasPlainText() {
        if (isStream() && text != null && !text.isEmpty()) return true;
        return data != null && data.containsKey("text/plain");
    }

    public String getPlainText() {
        if (isStream()) return text != null ? text : "";
        if (data != null && data.containsKey("text/plain")) {
            return data.get("text/plain");
        }
        return text != null ? text : "";
    }

    public boolean hasHtml() {
        return data != null && data.containsKey("text/html");
    }

    public String getHtmlText() {
        return data != null ? data.get("text/html") : null;
    }
}
