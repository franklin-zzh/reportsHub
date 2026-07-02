package com.fmtsw.controller;

import com.fmtsw.dto.ApiResponse;
import com.fmtsw.service.AliyunOssFileService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * 文件存储控制器
 * 提供文件上传功能（当前基于阿里云 OSS）
 */
@RestController
@RequestMapping("/api/file")
@Slf4j
public class FileStorageController {

    @Autowired
    private AliyunOssFileService fileStorageService;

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
            String timestampFilename = fileStorageService.generateTimestampFilename(originalFilename);

            // 生成对象键
            String objectKey = fileStorageService.generateObjectKey(category, timestampFilename);

            // 上传文件
            fileStorageService.uploadFile(
                    file.getInputStream(),
                    objectKey,
                    file.getSize()
            );

            // 生成完整的文件访问URL
            String fileUrl = fileStorageService.generateFileUrl(objectKey);
            return ApiResponse.success(fileUrl);

        } catch (IOException e) {
            log.error("文件读取异常", e);
            return ApiResponse.error("文件读取失败：" + e.getMessage());
        } catch (Exception e) {
            log.error("文件上传异常", e);
            return ApiResponse.error("文件上传失败：" + e.getMessage());
        }
    }

}
