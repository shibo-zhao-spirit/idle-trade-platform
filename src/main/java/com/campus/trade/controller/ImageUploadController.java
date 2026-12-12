package com.campus.trade.controller;

import com.campus.trade.common.ApiResponse;
import com.campus.trade.service.ImageUploadService;
import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/uploads")
public class ImageUploadController {
    private final ImageUploadService uploads;

    public ImageUploadController(ImageUploadService uploads) { this.uploads = uploads; }

    @PostMapping("/image")
    public ApiResponse<Map<String, String>> upload(@RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(Map.of("url", uploads.upload(file)));
    }
}
