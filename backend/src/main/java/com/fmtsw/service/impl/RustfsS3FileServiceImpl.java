package com.fmtsw.service.impl;

import com.fmtsw.config.RustfsS3Properties;
import com.fmtsw.service.RustfsS3FileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

import java.io.InputStream;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * RustFS/S3 报告文件服务实现
 * <p>
 * 对象 key 规则：{root}/{hospitalId}/{yyyy}/{MM}/{原始文件名}，其中 yyyy/MM 取上传时间。
 * 例如：thirdparty-report-bridge/H001/2025/07/report.pdf
 * </p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RustfsS3FileServiceImpl implements RustfsS3FileService {

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final RustfsS3Properties properties;

    private static final DateTimeFormatter YEAR_MONTH = DateTimeFormatter.ofPattern("yyyy/MM");
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public String uploadReport(String hospitalId, String serviceBillId, String filename,
                               InputStream inputStream, long contentLength) {
        String key = buildObjectKey(hospitalId, filename);
        String contentType = guessContentType(filename);
        try {
            s3Client.putObject(PutObjectRequest.builder()
                            .bucket(properties.getBucketName())
                            .key(key)
                            .contentType(contentType)
                            .build(),
                    RequestBody.fromInputStream(inputStream, contentLength));
            log.info("RustFS 报告上传成功：bucket={} key={} size={} serviceBillId={}",
                    properties.getBucketName(), key, contentLength, serviceBillId);
        } catch (S3Exception e) {
            log.error("RustFS 报告上传失败：key={}", key, e);
            throw e;
        }
        return key;
    }

    @Override
    public List<S3ObjectInfo> listReports(String hospitalId, String serviceBillId, String startTime, String endTime) {
        String prefix = buildPrefix(hospitalId);
        List<S3ObjectInfo> result = new ArrayList<>();
        String continuationToken = null;
        try {
            do {
                ListObjectsV2Request.Builder reqBuilder = ListObjectsV2Request.builder()
                        .bucket(properties.getBucketName())
                        .prefix(prefix)
                        .maxKeys(1000);
                if (continuationToken != null) {
                    reqBuilder.continuationToken(continuationToken);
                }
                ListObjectsV2Response resp = s3Client.listObjectsV2(reqBuilder.build());

                LocalDateTime start = parseTime(startTime);
                LocalDateTime end = parseTime(endTime);
                for (S3Object obj : resp.contents()) {
                    LocalDateTime lastModified = obj.lastModified() != null
                            ? LocalDateTime.ofInstant(obj.lastModified(), ZoneId.systemDefault())
                            : null;
                    if (lastModified != null) {
                        if (start != null && lastModified.isBefore(start)) {
                            continue;
                        }
                        if (end != null && lastModified.isAfter(end)) {
                            continue;
                        }
                    }
                    S3ObjectInfo info = new S3ObjectInfo();
                    info.setKey(obj.key());
                    info.setFileName(obj.key().substring(obj.key().lastIndexOf('/') + 1));
                    info.setSize(obj.size());
                    info.setLastModified(lastModified != null ? lastModified.format(DATETIME_FMT) : null);
                    result.add(info);
                }
                continuationToken = resp.isTruncated() ? resp.nextContinuationToken() : null;
            } while (continuationToken != null);
        } catch (S3Exception e) {
            log.error("RustFS 报告列表失败：prefix={}", prefix, e);
            throw e;
        }
        return result;
    }

    @Override
    public String generatePresignedUrl(String objectKey, long expirationMinutes) {
        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                .bucket(properties.getBucketName())
                .key(objectKey)
                .build();
        PresignedGetObjectRequest presigned = s3Presigner.presignGetObject(req -> req
                .signatureDuration(Duration.ofMinutes(expirationMinutes))
                .getObjectRequest(getObjectRequest));
        return presigned.url().toString();
    }

    @Override
    public byte[] downloadAsBytes(String objectKey) {
        try (InputStream in = s3Client.getObject(GetObjectRequest.builder()
                .bucket(properties.getBucketName())
                .key(objectKey)
                .build())) {
            return in.readAllBytes();
        } catch (Exception e) {
            log.error("RustFS 报告下载失败：key={}", objectKey, e);
            throw new RuntimeException("报告文件读取失败：" + objectKey, e);
        }
    }

    @Override
    public void deleteObject(String objectKey) {
        try {
            s3Client.deleteObject(DeleteObjectRequest.builder()
                    .bucket(properties.getBucketName())
                    .key(objectKey)
                    .build());
            log.info("RustFS 对象已删除：key={}", objectKey);
        } catch (S3Exception e) {
            log.error("RustFS 对象删除失败：key={}", objectKey, e);
            throw e;
        }
    }

    /**
     * 构造对象 key：{root}/{hospitalId}/{yyyy}/{MM}/{原始文件名}
     */
    public String buildObjectKey(String hospitalId, String filename) {
        return buildPrefix(hospitalId) + normalizeFilename(filename);
    }

    /**
     * 构造对象前缀：{root}/{hospitalId}/{yyyy}/{MM}/
     */
    private String buildPrefix(String hospitalId) {
        String root = trimSlash(properties.getRootDirectory());
        String month = LocalDateTime.now().format(YEAR_MONTH);
        return root + "/" + trimSlash(hospitalId) + "/" + month + "/";
    }

    private String trimSlash(String s) {
        if (s == null) {
            return "";
        }
        String t = s.trim();
        while (t.startsWith("/")) {
            t = t.substring(1);
        }
        while (t.endsWith("/")) {
            t = t.substring(0, t.length() - 1);
        }
        return t;
    }

    /**
     * 仅去除文件名中的路径分隔符，避免路径穿越；不做其他加工
     */
    private String normalizeFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            throw new IllegalArgumentException("文件名不能为空");
        }
        String name = filename.replace('\\', '/');
        int idx = name.lastIndexOf('/');
        return idx >= 0 ? name.substring(idx + 1) : name;
    }

    private String guessContentType(String filename) {
        String lower = filename == null ? "" : filename.toLowerCase();
        if (lower.endsWith(".pdf")) {
            return "application/pdf";
        }
        return "application/octet-stream";
    }

    private LocalDateTime parseTime(String time) {
        if (time == null || time.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(time.trim(), DATETIME_FMT);
        } catch (Exception e) {
            throw new IllegalArgumentException("时间格式错误，应为 yyyy-MM-dd HH:mm:ss：" + time);
        }
    }
}
