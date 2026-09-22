package com.fmtsw.storage;

/**
 * 对象存储提供商枚举
 */
public enum StorageProviderType {
    ALIYUN_OSS("ALIYUN_OSS", "阿里云 OSS"),
    RUSTFS_S3("RUSTFS_S3", "RustFS / S3 兼容存储");

    private final String code;
    private final String desc;

    StorageProviderType(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }
}
