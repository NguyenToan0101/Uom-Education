package vn.uom.shared.storage;

import java.util.Optional;

/** Lưu tệp riêng tư (không public URL): âm thanh luyện đọc, ảnh bài làm… Đọc ra phải qua API có kiểm tra quyền. */
public interface BlobStore {

    void put(String key, byte[] data, String contentType);

    Optional<byte[]> get(String key);

    void delete(String key);
}
