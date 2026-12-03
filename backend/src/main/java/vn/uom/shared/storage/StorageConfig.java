package vn.uom.shared.storage;

import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.errors.ErrorResponseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

@Configuration
public class StorageConfig {
    private static final Logger log = LoggerFactory.getLogger(StorageConfig.class);

    @Bean
    BlobStore blobStore(StorageProperties props) {
        if ("filesystem".equalsIgnoreCase(props.type())) {
            log.warn("Lưu tệp trên đĩa cục bộ ({}) – chỉ dùng cho dev/test", props.filesystemDir());
            return new FileSystemBlobStore(Path.of(props.filesystemDir()));
        }
        return new MinioBlobStore(MinioClient.builder().endpoint(props.endpoint())
                .credentials(props.accessKey(), props.secretKey()).build(), props.bucket());
    }

    static final class MinioBlobStore implements BlobStore {
        private final MinioClient client;
        private final String bucket;
        private volatile boolean bucketReady;

        MinioBlobStore(MinioClient client, String bucket) {
            this.client = client;
            this.bucket = bucket;
        }

        private void ensureBucket() throws Exception {
            if (bucketReady) return;
            if (!client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
                client.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
            }
            bucketReady = true;
        }

        @Override
        public void put(String key, byte[] data, String contentType) {
            try {
                ensureBucket();
                client.putObject(PutObjectArgs.builder().bucket(bucket).object(key).contentType(contentType)
                        .stream(new ByteArrayInputStream(data), data.length, -1).build());
            } catch (Exception e) {
                throw new IllegalStateException("Không lưu được tệp " + key, e);
            }
        }

        @Override
        public Optional<byte[]> get(String key) {
            try (InputStream in = client.getObject(GetObjectArgs.builder().bucket(bucket).object(key).build())) {
                return Optional.of(in.readAllBytes());
            } catch (ErrorResponseException e) {
                if ("NoSuchKey".equals(e.errorResponse().code())) return Optional.empty();
                throw new IllegalStateException("Không đọc được tệp " + key, e);
            } catch (Exception e) {
                throw new IllegalStateException("Không đọc được tệp " + key, e);
            }
        }

        @Override
        public void delete(String key) {
            try {
                client.removeObject(RemoveObjectArgs.builder().bucket(bucket).object(key).build());
            } catch (Exception e) {
                throw new IllegalStateException("Không xóa được tệp " + key, e);
            }
        }
    }

    static final class FileSystemBlobStore implements BlobStore {
        private final Path root;

        FileSystemBlobStore(Path root) {
            this.root = root.toAbsolutePath().normalize();
        }

        private Path resolve(String key) {
            Path p = root.resolve(key).normalize();
            if (!p.startsWith(root)) throw new IllegalArgumentException("Khóa tệp không hợp lệ");
            return p;
        }

        @Override
        public void put(String key, byte[] data, String contentType) {
            try {
                Path p = resolve(key);
                Files.createDirectories(p.getParent());
                Files.write(p, data);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        @Override
        public Optional<byte[]> get(String key) {
            try {
                Path p = resolve(key);
                return Files.exists(p) ? Optional.of(Files.readAllBytes(p)) : Optional.empty();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        @Override
        public void delete(String key) {
            try {
                Files.deleteIfExists(resolve(key));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }
}
