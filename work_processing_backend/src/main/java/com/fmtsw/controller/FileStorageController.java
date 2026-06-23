package com.fmtsw.controller;

import com.fmtsw.dto.ApiResponse;
import com.fmtsw.service.RustfsFileService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * 文件存储控制器
 * 提供文件上传功能
 */
@RestController
@RequestMapping("/api/file")
@Slf4j
public class FileStorageController {

    @Autowired
    private RustfsFileService rustfsFileService;

    /**
     * 上传文件
     *
     * @param file     上传的文件
     * @param category 文件分类（可选）
     * @return 文件访问URL
     */
    @PreAuthorize("hasAuthority('file:upload')")
    @PostMapping("/upload")
    public ApiResponse<String> uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "category", defaultValue = "general") String category) {
        
        if (file.isEmpty()) {
            return ApiResponse.error("文件不能为空");
        }

        try {
            // 生成带时间戳的文件名
            String originalFilename = file.getOriginalFilename();
            String timestampFilename = rustfsFileService.generateTimestampFilename(originalFilename);
            
            // 生成对象键
            String objectKey = rustfsFileService.generateObjectKey(category, timestampFilename);
            
            // 上传文件
            boolean success = rustfsFileService.uploadFile(
                    file.getInputStream(), 
                    objectKey, 
                    file.getSize()
            );
            
            if (success) {
                // 生成完整的文件访问URL
                String fileUrl = rustfsFileService.generateFileUrl(objectKey);
                return ApiResponse.success(fileUrl);
            } else {
                return ApiResponse.error("文件上传失败");
            }
            
        } catch (IOException e) {
            log.error("文件上传异常", e);
            return ApiResponse.error("文件上传异常：" + e.getMessage());
        }
    }

}
