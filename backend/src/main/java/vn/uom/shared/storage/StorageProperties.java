package vn.uom.shared.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("uom.storage")
public record StorageProperties(String type, String endpoint, String accessKey, String secretKey, String bucket,
                                String filesystemDir) {}
