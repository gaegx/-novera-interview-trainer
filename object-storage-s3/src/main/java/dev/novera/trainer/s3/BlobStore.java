package dev.novera.trainer.s3;

import org.springframework.jdbc.core.JdbcTemplate;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CompleteMultipartUploadRequest;
import software.amazon.awssdk.services.s3.model.CompletedMultipartUpload;
import software.amazon.awssdk.services.s3.model.CompletedPart;
import software.amazon.awssdk.services.s3.model.CreateMultipartUploadRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.UploadPartRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.net.URL;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * В этом классе несколько упражнений.
 *
 * Упражнение 01 «Большой объект».
 * uploadMultipart собирает большой объект из частей и читает его обратно.
 * Реализуйте {@code uploadMultipart}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 *
 * Упражнение 02 «Подписанный URL».
 * presignPut выдаёт подписанный URL с ограниченным сроком.
 * Реализуйте {@code presignPut}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 *
 * Упражнение 03 «Идемпотентная загрузка».
 * uploadByHash кладёт одинаковые байты в один объект.
 * Реализуйте {@code uploadByHash}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 *
 * Упражнение 04 «Сироты в бакете».
 * cleanup удаляет из бакета объекты, на которые никто не ссылается.
 * Реализуйте {@code cleanup}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 *
 * Тест: {@code ./mvnw -pl object-storage-s3 test -Dtest=BlobStoreTest}.
 */
public class BlobStore {
    private final S3Client s3;
    private final S3Presigner presigner;
    private final JdbcTemplate jdbc;

    public BlobStore(S3Client s3, S3Presigner presigner, JdbcTemplate jdbc) {
        this.s3 = s3;
        this.presigner = presigner;
        this.jdbc = jdbc;
    }

    public void migrate() {
        jdbc.execute("create table if not exists blob (hash varchar primary key, bucket varchar not null, object_key varchar not null, size bigint not null)");
    }

    public String uploadMultipart(String bucket, String key, byte[] data, int partSize) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        String uploadId = s3.createMultipartUpload(CreateMultipartUploadRequest.builder()
                .bucket(bucket).key(key).metadata(java.util.Map.of("parts", Integer.toString(parts(data.length, partSize))))
                .build()).uploadId();
        List<CompletedPart> completed = new ArrayList<>();
        int part = 1;
        for (int offset = 0; offset < data.length; offset += partSize) {
            int end = Math.min(data.length, offset + partSize);
            byte[] slice = java.util.Arrays.copyOfRange(data, offset, end);
            String etag = s3.uploadPart(UploadPartRequest.builder().bucket(bucket).key(key).uploadId(uploadId).partNumber(part).build(),
                    RequestBody.fromBytes(slice)).eTag();
            completed.add(CompletedPart.builder().partNumber(part).eTag(etag).build());
            part++;
        }
        s3.completeMultipartUpload(CompleteMultipartUploadRequest.builder().bucket(bucket).key(key).uploadId(uploadId)
                .multipartUpload(CompletedMultipartUpload.builder().parts(completed).build()).build());
        return key;
    }

    public byte[] download(String bucket, String key) {
        return s3.getObjectAsBytes(GetObjectRequest.builder().bucket(bucket).key(key).build()).asByteArray();
    }

    public URL presignPut(String bucket, String key, Duration ttl) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        return presigner.presignPutObject(PutObjectPresignRequest.builder()
                .signatureDuration(ttl)
                .putObjectRequest(builder -> builder.bucket(bucket).key(key))
                .build()).url();
    }

    public URL presignGet(String bucket, String key, Duration ttl) {
        return presigner.presignGetObject(GetObjectPresignRequest.builder()
                .signatureDuration(ttl)
                .getObjectRequest(builder -> builder.bucket(bucket).key(key))
                .build()).url();
    }

    public String uploadByHash(String bucket, byte[] data) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        String hash = sha256(data);
        Integer existing = jdbc.queryForObject("select count(*) from blob where hash = ?", Integer.class, hash);
        if (existing != null && existing > 0) {
            return hash;
        }
        s3.putObject(builder -> builder.bucket(bucket).key(hash), RequestBody.fromBytes(data));
        jdbc.update("insert into blob(hash, bucket, object_key, size) values (?,?,?,?)", hash, bucket, hash, data.length);
        return hash;
    }

    public void cleanup(String bucket) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        List<String> keys = s3.listObjectsV2(ListObjectsV2Request.builder().bucket(bucket).build()).contents().stream()
                .map(object -> object.key()).toList();
        for (String key : keys) {
            Integer known = jdbc.queryForObject("select count(*) from blob where object_key = ?", Integer.class, key);
            if (known == null || known == 0) {
                s3.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
            }
        }
    }

    public boolean exists(String bucket, String key) {
        try {
            s3.headObject(HeadObjectRequest.builder().bucket(bucket).key(key).build());
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private static int parts(int length, int partSize) {
        return (length + partSize - 1) / partSize;
    }

    private static String sha256(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
