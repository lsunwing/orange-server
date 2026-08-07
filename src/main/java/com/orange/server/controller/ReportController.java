package com.orange.server.controller;

import com.deepoove.poi.XWPFTemplate;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/report")
@CrossOrigin
public class ReportController {

    @PostMapping("/generate")
    public ResponseEntity<byte[]> generate(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) Map<String, String> params) throws IOException {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("模板文件不能为空");
        }
        Map<String, Object> data = new HashMap<>();
        if (params != null && !params.isEmpty()) {
            data.putAll(params);
        }
        // 解析 datas（从 JSON 字符串转成 List）
        String datasJson = params.get("datas");
        List<Map<String, Object>> datas = new ArrayList<>();
        if (datasJson != null && !datasJson.isEmpty()) {
            ObjectMapper mapper = new ObjectMapper();
            datas = mapper.readValue(datasJson, new TypeReference<List<Map<String, Object>>>() {});
        }
        data.put("datas", datas);  // ← 现在是 List，不是 String 了

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        XWPFTemplate template = XWPFTemplate.compile(file.getInputStream()).render(data);
        template.writeAndClose(out);

        String filename = URLEncoder.encode("output.docx", "UTF-8");
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDispositionFormData("attachment", filename);
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);

        return ResponseEntity.ok().headers(headers).body(out.toByteArray());
    }
}
