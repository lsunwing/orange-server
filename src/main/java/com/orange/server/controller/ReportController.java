package com.orange.server.controller;

import com.deepoove.poi.XWPFTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URLEncoder;
import java.util.HashMap;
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
