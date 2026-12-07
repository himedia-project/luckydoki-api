package com.himedia.luckydokiapi.init;

import com.himedia.luckydokiapi.util.file.FileNameUtil;
import com.himedia.luckydokiapi.util.file.MinioUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

@Slf4j
@Component
@RequiredArgsConstructor
public class MinioDummyImageSeeder implements CommandLineRunner {

    private static final String PRODUCT_IMAGE_BASE_URL = "https://image.idus.com/image/files/";
    private static final Pattern UUID_PREFIX = Pattern.compile("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}-");
    private static final int CONCURRENCY = 16;

    /**
     * data.sql의 category(9), event(7) 및 NotProd 기본 프로필(3) 이미지 매핑 (Unsplash 무료 이미지)
     */
    private static final Map<String, String> STATIC_IMAGE_URLS = Map.ofEntries(
            // Category (9개, 400x400)
            Map.entry("s_f94f8d0f-d93f-45b4-ac65-111e4bf5f53d-1-4.png", "https://images.unsplash.com/photo-1515562141207-7a88fb7ce338?w=400&h=400&fit=crop&fm=png&q=80"),
            Map.entry("s_df0c6a17-b7d2-4fee-be57-fd783fa67f9d-7-1_bg_removed.png.png", "https://images.unsplash.com/photo-1589924691995-400dc9ecc119?w=400&h=400&fit=crop&fm=png&q=80"),
            Map.entry("s_3c660dbb-bddd-40db-aa94-314a98319c0d-8-3.png", "https://images.unsplash.com/photo-1583511655857-d19b40a7a54e?w=400&h=400&fit=crop&fm=png&q=80"),
            Map.entry("s_ccc49e59-802e-457a-97b5-cc18fe3c8e55-9-3.png", "https://images.unsplash.com/photo-1535930891776-0c2dfb7fda1a?w=400&h=400&fit=crop&fm=png&q=80"),
            Map.entry("s_24a47992-d83a-4ba8-addc-5c412731733c-11.png", "https://images.unsplash.com/photo-1601784551446-20c9e07cdbdb?w=400&h=400&fit=crop&fm=png&q=80"),
            Map.entry("s_f09e6716-a073-4acf-8b7b-c8f145814308-5-1.png", "https://images.unsplash.com/photo-1456735190827-d1262f71b8a3?w=400&h=400&fit=crop&fm=png&q=80"),
            Map.entry("s_443d6b79-32f1-4612-b859-0464890c23b7-6-2.png", "https://images.unsplash.com/photo-1513885535751-8b9238bd345a?w=400&h=400&fit=crop&fm=png&q=80"),
            Map.entry("s_85727f06-9cf4-4733-ab88-f0e4834d8cc3-22.png", "https://images.unsplash.com/photo-1489987707025-afc232f7ea0f?w=400&h=400&fit=crop&fm=png&q=80"),
            Map.entry("s_4bf53a34-98e3-473a-a224-66dd65ac8f72-33.png", "https://images.unsplash.com/photo-1542291026-7eec264c27ff?w=400&h=400&fit=crop&fm=png&q=80"),
            // Event (7개, 1200x450)
            Map.entry("d5875c15-5a01-48e4-b525-54b225da2a37-banner3.jpg", "https://images.unsplash.com/photo-1452860606245-08befc0ff44b?w=1200&h=450&fit=crop&fm=jpg&q=80"),
            Map.entry("c21e0b81-a676-4496-b372-87cb5d3f8549-banner4.jpg", "https://images.unsplash.com/photo-1541339907198-e08756dedf3f?w=1200&h=450&fit=crop&fm=jpg&q=80"),
            Map.entry("1b1e68cb-0dd7-4326-a773-6513ac8c67a1-banner5.png", "https://images.unsplash.com/photo-1513104890138-7c749659a591?w=1200&h=450&fit=crop&fm=png&q=80"),
            Map.entry("4e744cc9-b419-457c-9901-7865ea5ab15a-banner6.png", "https://images.unsplash.com/photo-1513364776144-60967b0f800f?w=1200&h=450&fit=crop&fm=png&q=80"),
            Map.entry("152ce659-24a8-470b-b3c9-3e29ff00292f-banner7.png", "https://images.unsplash.com/photo-1497366216548-37526070297c?w=1200&h=450&fit=crop&fm=png&q=80"),
            Map.entry("380ed979-e9ec-4934-bd8b-bd7e38284dca-banner8.png", "https://images.unsplash.com/photo-1490750967868-88aa4486c946?w=1200&h=450&fit=crop&fm=png&q=80"),
            Map.entry("edc920b2-b1c6-437c-ae1a-6fa0444c0795-banner9.png", "https://images.unsplash.com/photo-1523240795612-9a054b0db644?w=1200&h=450&fit=crop&fm=png&q=80"),
            // Default Profiles (3개, 200x200)
            Map.entry("s_2b3b4d26-7b17-4426-90d7-310976988d2e-luckydoki_favicon.png", "https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=200&h=200&fit=crop&fm=png&q=80"),
            Map.entry("s_0e2a0946-c412-4ffd-8946-55bb445e6de3-seller.jpg", "https://images.unsplash.com/photo-1556742049-0cfed4f6a45d?w=200&h=200&fit=crop&fm=jpg&q=80"),
            Map.entry("s_9cf57701-3cf0-4b66-9479-6e32779363ff-티모.jpg", "https://images.unsplash.com/photo-1514888286974-6c03e2ca1dba?w=200&h=200&fit=crop&fm=jpg&q=80")
    );

    /**
     * community_image_list(196개) 시딩용 Unsplash 무료 이미지 풀
     */
    private static final List<String> COMMUNITY_PHOTO_BASE_URLS = List.of(
            "https://images.unsplash.com/photo-1515562141207-7a88fb7ce338",
            "https://images.unsplash.com/photo-1589924691995-400dc9ecc119",
            "https://images.unsplash.com/photo-1583511655857-d19b40a7a54e",
            "https://images.unsplash.com/photo-1535930891776-0c2dfb7fda1a",
            "https://images.unsplash.com/photo-1601784551446-20c9e07cdbdb",
            "https://images.unsplash.com/photo-1456735190827-d1262f71b8a3",
            "https://images.unsplash.com/photo-1513885535751-8b9238bd345a",
            "https://images.unsplash.com/photo-1489987707025-afc232f7ea0f",
            "https://images.unsplash.com/photo-1542291026-7eec264c27ff",
            "https://images.unsplash.com/photo-1452860606245-08befc0ff44b",
            "https://images.unsplash.com/photo-1513104890138-7c749659a591",
            "https://images.unsplash.com/photo-1513364776144-60967b0f800f",
            "https://images.unsplash.com/photo-1490750967868-88aa4486c946",
            "https://images.unsplash.com/photo-1549465220-1a8b9238cd48",
            "https://images.unsplash.com/photo-1579783902614-a3fb3927b6a5",
            "https://images.unsplash.com/photo-1514888286974-6c03e2ca1dba"
    );

    @Value("${app.props.minio.seed-dummy-images:false}")
    private boolean seedDummyImages;

    private final JdbcTemplate jdbcTemplate;
    private final MinioUtil minioUtil;

    private record CachedImage(byte[] body, String contentType) {
    }

    @Override
    public void run(String... args) {
        if (!seedDummyImages) {
            return;
        }

        long startMs = System.currentTimeMillis();
        log.info("MinIO dummy image seeding started...");

        Map<String, String> allTargetUrls = new LinkedHashMap<>(STATIC_IMAGE_URLS);

        List<String> dbProductImages = jdbcTemplate.queryForList(
                "SELECT DISTINCT image_name FROM product_image_list WHERE image_name IS NOT NULL AND image_name <> ''",
                String.class
        );
        for (String imageName : dbProductImages) {
            String suffix = UUID_PREFIX.matcher(imageName).replaceFirst("");
            allTargetUrls.putIfAbsent(imageName, PRODUCT_IMAGE_BASE_URL + suffix);
        }

        List<String> dbCommunityImages = jdbcTemplate.queryForList(
                "SELECT DISTINCT image_name FROM community_image_list WHERE image_name IS NOT NULL AND image_name <> ''",
                String.class
        );
        for (String imageName : dbCommunityImages) {
            int idx = Math.floorMod(imageName.hashCode(), COMMUNITY_PHOTO_BASE_URLS.size());
            String ext = FileNameUtil.getFileExtension(imageName).toLowerCase();
            String fm = "png".equals(ext) ? "png" : "jpg";
            String url = COMMUNITY_PHOTO_BASE_URLS.get(idx) + "?w=800&h=600&fit=crop&fm=" + fm + "&q=80";
            allTargetUrls.putIfAbsent(imageName, url);
        }

        Set<String> existingKeys = minioUtil.listObjectNames();
        List<Map.Entry<String, String>> targets = new ArrayList<>();
        int skipped = 0;
        for (Map.Entry<String, String> entry : allTargetUrls.entrySet()) {
            if (existingKeys.contains(entry.getKey())) {
                skipped++;
            } else {
                targets.add(entry);
            }
        }

        if (targets.isEmpty()) {
            log.info("MinIO dummy image seeding completed: total={}, uploaded=0, skipped={}, failed=0 ({}ms)",
                    allTargetUrls.size(), skipped, System.currentTimeMillis() - startMs);
            return;
        }

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();

        ExecutorService executor = Executors.newFixedThreadPool(CONCURRENCY);
        ConcurrentHashMap<String, CompletableFuture<CachedImage>> downloadCache = new ConcurrentHashMap<>();
        AtomicInteger uploaded = new AtomicInteger();
        AtomicInteger failed = new AtomicInteger();
        AtomicInteger processed = new AtomicInteger();
        int totalTargets = targets.size();

        try {
            List<Future<?>> futures = new ArrayList<>(totalTargets);
            for (Map.Entry<String, String> entry : targets) {
                String imageName = entry.getKey();
                String sourceUrl = entry.getValue();

                futures.add(executor.submit(() -> {
                    try {
                        CachedImage cached = getOrDownloadImage(httpClient, downloadCache, sourceUrl, imageName);
                        if (cached != null && cached.body().length > 0) {
                            minioUtil.uploadBytes(imageName, cached.body(), cached.contentType());
                            uploaded.incrementAndGet();
                        } else {
                            failed.incrementAndGet();
                        }
                    } catch (Exception e) {
                        failed.incrementAndGet();
                        log.warn("이미지 시딩 실패 ({}): {}", imageName, e.getMessage());
                    } finally {
                        int done = processed.incrementAndGet();
                        if (done % 100 == 0 || done == totalTargets) {
                            log.info("MinIO dummy image seeding progress: {}/{} (uploaded={}, failed={})",
                                    done, totalTargets, uploaded.get(), failed.get());
                        }
                    }
                }));
            }

            for (Future<?> future : futures) {
                future.get();
            }
        } catch (Exception e) {
            log.error("MinIO 이미지 병렬 시딩 중 오류 발생: {}", e.getMessage(), e);
        } finally {
            executor.shutdownNow();
        }

        log.info("MinIO dummy image seeding completed: total={}, uploaded={}, skipped={}, failed={} ({}ms)",
                allTargetUrls.size(), uploaded.get(), skipped, failed.get(), System.currentTimeMillis() - startMs);
    }

    private CachedImage getOrDownloadImage(
            HttpClient httpClient,
            ConcurrentHashMap<String, CompletableFuture<CachedImage>> cache,
            String sourceUrl,
            String sampleFileName
    ) throws Exception {
        CompletableFuture<CachedImage> future = cache.computeIfAbsent(sourceUrl, url ->
                CompletableFuture.supplyAsync(() -> {
                    try {
                        HttpRequest request = HttpRequest.newBuilder()
                                .uri(URI.create(url))
                                .timeout(Duration.ofSeconds(20))
                                .header("User-Agent", "Mozilla/5.0")
                                .GET()
                                .build();

                        HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
                        if (response.statusCode() >= 200 && response.statusCode() < 300 && response.body().length > 0) {
                            String contentType = response.headers()
                                    .firstValue("Content-Type")
                                    .orElse(FileNameUtil.getContentType(FileNameUtil.getFileExtension(sampleFileName)));
                            return new CachedImage(response.body(), contentType);
                        }
                        log.warn("이미지 다운로드 실패 (HTTP {}): {}", response.statusCode(), url);
                        return null;
                    } catch (Exception e) {
                        log.warn("이미지 다운로드 예외 ({}): {}", url, e.getMessage());
                        return null;
                    }
                })
        );
        return future.get();
    }
}
