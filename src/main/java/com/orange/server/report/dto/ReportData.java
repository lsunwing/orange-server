package com.orange.server.report.dto;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 报告模板的填充数据。
 * <p>texts 对应正文里的 {{标签}}；tables 对应 poi-tl 区块对 {{?xxx}}…{{/xxx}}，
 * key 为区块对名称，value 为按列标签组织的行数据。</p>
 */
public class ReportData {

    private final Map<String, String> texts = new LinkedHashMap<>();

    private final Map<String, List<Map<String, String>>> tables = new LinkedHashMap<>();

    public ReportData text(String key, Object value) {
        if (value != null) {
            texts.put(key, String.valueOf(value));
        }
        return this;
    }

    public ReportData table(String key, List<Map<String, String>> rows) {
        tables.put(key, rows);
        return this;
    }

    /** 合并成 poi-tl 需要的渲染数据 */
    public Map<String, Object> toMap() {
        Map<String, Object> model = new LinkedHashMap<>();
        model.putAll(texts);
        model.putAll(tables);
        return model;
    }

    public Map<String, String> getTexts() {
        return texts;
    }

    public Map<String, List<Map<String, String>>> getTables() {
        return tables;
    }
}
