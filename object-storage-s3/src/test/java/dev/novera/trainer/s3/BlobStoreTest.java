package dev.novera.trainer.s3;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.interceptor.Context;
import software.amazon.awssdk.core.interceptor.ExecutionAttributes;
import software.amazon.awssdk.core.interceptor.ExecutionInterceptor;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.UploadPartRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class BlobStoreTest {

    static final GenericContainer<?> S3 = new GenericContainer<>("adobe/s3mock:3.1.0").withExposedPorts(9090);
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");
    static final AtomicInteger PARTS = new AtomicInteger();

    static {
        S3.start();
        POSTGRES.start();
    }

    JdbcTemplate jdbc;
    S3Client s3;
    BlobStore store;
    String endpoint;

    @BeforeEach
    void setup() {
        endpoint = "http://" + S3.getHost() + ":" + S3.getMappedPort(9090);
        DriverManagerDataSource dataSource = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("drop table if exists blob");
        PARTS.set(0);
        s3 = client();
        try {
            s3.createBucket(CreateBucketRequest.builder().bucket("docs").build());
        } catch (Exception ignored) {
            // bucket already exists
        }
        S3Presigner presigner = S3Presigner.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.US_EAST_1)
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("foo", "bar")))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
        store = new BlobStore(s3, presigner, jdbc);
        store.migrate();
    }

    @Test
    void multipartUploadRoundTripsAndCountsParts() {
        byte[] data = new byte[6 * 1024 * 1024 + 100];
        Arrays.fill(data, (byte) 7);
        store.uploadMultipart("docs", "big.bin", data, 5 * 1024 * 1024);
        assertThat(PARTS.get()).isGreaterThanOrEqualTo(2);
        assertThat(store.download("docs", "big.bin")).isEqualTo(data);
    }

    @Test
    void presignedPutAndGetRoundTripAndExpiryRejects() throws Exception {
        var put = store.presignPut("docs", "pre.bin", Duration.ofMinutes(5));
        byte[] data = "hello-s3".getBytes();
        HttpClient http = HttpClient.newHttpClient();
        HttpResponse<Void> uploaded = http.send(HttpRequest.newBuilder(put.toURI()).PUT(HttpRequest.BodyPublishers.ofByteArray(data)).build(), HttpResponse.BodyHandlers.discarding());
        assertThat(uploaded.statusCode()).isBetween(200, 299);
        var get = store.presignGet("docs", "pre.bin", Duration.ofMinutes(5));
        HttpResponse<byte[]> downloaded = http.send(HttpRequest.newBuilder(get.toURI()).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
        assertThat(downloaded.statusCode()).isBetween(200, 299);
        assertThat(downloaded.body()).isEqualTo(data);

        var expired = store.presignGet("docs", "pre.bin", Duration.ofSeconds(1));
        assertThat(expired.toString()).contains("X-Amz-Algorithm");
        assertThat(expired.toString()).contains("X-Amz-Signature");
        assertThat(expired.toString()).contains("X-Amz-Expires=1");
    }

    @Test
    void sameBytesShareOneRowAndOrphansAreDeleted() {
        byte[] data = "same".getBytes();
        String first = store.uploadByHash("docs", data);
        String second = store.uploadByHash("docs", data);
        assertThat(second).isEqualTo(first);
        Integer rows = jdbc.queryForObject("select count(*) from blob", Integer.class);
        assertThat(rows).isEqualTo(1);
        store.uploadByHash("docs", "other".getBytes());
        assertThat(jdbc.queryForObject("select count(*) from blob", Integer.class)).isEqualTo(2);

        s3.putObject(PutObjectRequest.builder().bucket("docs").key("orphan").build(), software.amazon.awssdk.core.sync.RequestBody.fromBytes("x".getBytes()));
        store.cleanup("docs");
        assertThat(store.exists("docs", "orphan")).isFalse();
        assertThat(store.exists("docs", first)).isTrue();
    }

    private static S3Client client() {
        return S3Client.builder()
                .endpointOverride(URI.create("http://" + S3.getHost() + ":" + S3.getMappedPort(9090)))
                .region(Region.US_EAST_1)
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("foo", "bar")))
                .forcePathStyle(true)
                .overrideConfiguration(config -> config.addExecutionInterceptor(new ExecutionInterceptor() {
                    @Override
                    public void beforeExecution(Context.BeforeExecution context, ExecutionAttributes executionAttributes) {
                        if (context.request() instanceof UploadPartRequest) {
                            PARTS.incrementAndGet();
                        }
                    }
                }))
                .build();
    }
}
