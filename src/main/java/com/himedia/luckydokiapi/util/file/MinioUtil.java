package com.himedia.luckydokiapi.util.file;

import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.GetObjectResponse;
import io.minio.ListObjectsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.Result;
import io.minio.SetBucketPolicyArgs;
import io.minio.messages.Item;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.himedia.luckydokiapi.util.file.FileNameUtil.*;

@Slf4j
@Component
@RequiredArgsConstructor
public class MinioUtil {

    @Value("${app.props.minio.bucket-name}")
    private String bucketName;

    @Value("${app.props.minio.public-url}")
    private String publicUrl;

    private final MinioClient minioClient;

    @PostConstruct
    public void initBucket() {
        try {
            boolean exists = minioClient.bucketExists(
                    BucketExistsArgs.builder().bucket(bucketName).build()
            );
            if (!exists) {
                minioClient.makeBucket(
                        MakeBucketArgs.builder().bucket(bucketName).build()
                );
                String policy = """
                        {
                          "Version": "2012-10-17",
                          "Statement": [
                            {
                              "Effect": "Allow",
                              "Principal": {"AWS": ["*"]},
                              "Action": ["s3:GetObject"],
                              "Resource": ["arn:aws:s3:::%s/*"]
                            }
                          ]
                        }
                        """.formatted(bucketName);
                minioClient.setBucketPolicy(
                        SetBucketPolicyArgs.builder()
                                .bucket(bucketName)
                                .config(policy)
                                .build()
                );
                log.info("MinIO 버킷 생성 및 공개 읽기 정책 설정 완료: {}", bucketName);
            } else {
                log.info("MinIO 버킷 확인 완료: {}", bucketName);
            }
        } catch (Exception e) {
            log.warn("MinIO 버킷 초기화 중 경고 발생 (버킷: {}): {}", bucketName, e.getMessage());
        }
    }

    /**
     * MinIO에 파일 리스트 업로드
     */
    public List<String> uploadFiles(List<MultipartFile> files) {
        return files.stream()
                .map(this::uploadFile)
                .toList();
    }

    /**
     * MinIO에 파일 업로드
     */
    public String uploadFile(MultipartFile file) {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("File is empty");
        }

        String extension = getFileExtension(file.getOriginalFilename());
        if (!isValidImageExtension(extension)) {
            throw new IllegalArgumentException("지원되지 않는 파일 형식입니다. 허용된 확장자: " + getAllowedExtensions());
        }

        String originalFilename = file.getOriginalFilename();
        String fileName = UUID.randomUUID().toString() + "-" + originalFilename;
        String contentType = (file.getContentType() != null && !file.getContentType().isBlank())
                ? file.getContentType()
                : getContentType(extension);

        try (InputStream inputStream = file.getInputStream()) {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucketName)
                            .object(fileName)
                            .stream(inputStream, file.getSize(), -1)
                            .contentType(contentType)
                            .build()
            );
            return fileName;
        } catch (Exception e) {
            throw new RuntimeException("파일 업로드 중 오류가 발생했습니다: " + e.getMessage(), e);
        }
    }

    /**
     * MinIO에 썸네일 파일 리스트 업로드
     */
    public List<String> uploadToThumbnailFiles(List<MultipartFile> files) {
        return files.stream()
                .map(this::uploadToThumbnailFile)
                .toList();
    }

    /**
     * MinIO에 썸네일 파일로 업로드 (WebP 변환 지원)
     */
    public String uploadToThumbnailFile(MultipartFile file) {
        log.info("uploadToThumbnailFile: {}", file.getOriginalFilename());
        Path thumbnailPath = null;

        try {
            thumbnailPath = ThumbnailUtil.createThumbnail(file);
            String thumbnailFileName = thumbnailPath.getFileName().toString();
            String outputExtension = ThumbnailUtil.getExtensionFromPath(thumbnailPath);
            long fileLength = thumbnailPath.toFile().length();

            try (FileInputStream fileInputStream = new FileInputStream(thumbnailPath.toFile())) {
                minioClient.putObject(
                        PutObjectArgs.builder()
                                .bucket(bucketName)
                                .object(thumbnailFileName)
                                .stream(fileInputStream, fileLength, -1)
                                .contentType(getContentType(outputExtension))
                                .build()
                );
                log.info("MinIO에 썸네일 업로드 성공! thumbnailPath: {}, size: {} bytes", thumbnailPath, fileLength);
            }

            return thumbnailFileName;
        } catch (Exception e) {
            log.error("파일 업로드 중 오류 발생: {}", e.getMessage());
            throw new RuntimeException("파일 업로드 중 오류가 발생했습니다: " + e.getMessage(), e);
        } finally {
            if (thumbnailPath != null) {
                ThumbnailUtil.cleanupFile(thumbnailPath);
            }
        }
    }

    /**
     * MinIO 외부 접근용 공개 URL 반환
     */
    public String getUrl(String fileName) {
        if (fileName == null || fileName.isEmpty()) {
            return "";
        }
        String baseUrl = publicUrl.endsWith("/") ? publicUrl.substring(0, publicUrl.length() - 1) : publicUrl;
        return baseUrl + "/" + bucketName + "/" + fileName;
    }

    /**
     * MinIO에서 직접 파일 리소스를 읽어 ResponseEntity로 반환 (컨테이너 내부/외부 무관하게 동작)
     */
    public ResponseEntity<Resource> getFile(String fileName) throws IOException {
        try (GetObjectResponse response = minioClient.getObject(
                GetObjectArgs.builder()
                        .bucket(bucketName)
                        .object(fileName)
                        .build()
        )) {
            byte[] data = response.readAllBytes();
            Resource resource = new ByteArrayResource(data);

            String mimeType = response.headers().get("Content-Type");
            if (mimeType == null || mimeType.isBlank() || "application/octet-stream".equalsIgnoreCase(mimeType)) {
                mimeType = getContentType(getFileExtension(fileName));
            }

            HttpHeaders headers = new HttpHeaders();
            headers.add("Content-Type", mimeType);
            headers.add("Cache-Control", "max-age=31536000, public");
            String safeFileName = sanitizeFileNameForHeader(fileName);
            headers.add("Content-Disposition", "inline; filename=\"" + safeFileName + "\"");

            return ResponseEntity.ok().headers(headers).body(resource);
        } catch (Exception e) {
            log.error("MinIO 파일 가져오기 오류 ({}): {}", fileName, e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * MinIO 파일 리스트 삭제
     */
    public void deleteFiles(List<String> fileNames) {
        for (String fileName : fileNames) {
            this.deleteFile(fileName);
        }
    }

    /**
     * MinIO 파일 삭제
     */
    public void deleteFile(String fileName) {
        try {
            minioClient.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(bucketName)
                            .object(fileName)
                            .build()
            );
        } catch (Exception e) {
            log.error("MinIO 파일 삭제 오류 ({}): {}", fileName, e.getMessage());
            throw new RuntimeException("파일 삭제 중 오류가 발생했습니다: " + e.getMessage(), e);
        }
    }

    /**
     * MinIO에 있는 파일 리소스 가져오기
     */
    public Resource getResource(String fileName) throws IOException {
        try (GetObjectResponse response = minioClient.getObject(
                GetObjectArgs.builder()
                        .bucket(bucketName)
                        .object(fileName)
                        .build()
        )) {
            byte[] data = response.readAllBytes();
            return new ByteArrayResource(data);
        } catch (Exception e) {
            throw new IOException("MinIO에서 파일 리소스를 가져오지 못했습니다: " + fileName, e);
        }
    }

    /**
     * 현재 MinIO 버킷에 존재하는 모든 오브젝트 키 조회 (시딩 멱등성 체크용)
     */
    public Set<String> listObjectNames() {
        Set<String> names = new HashSet<>();
        try {
            Iterable<Result<Item>> results = minioClient.listObjects(
                    ListObjectsArgs.builder().bucket(bucketName).recursive(true).build()
            );
            for (Result<Item> result : results) {
                names.add(result.get().objectName());
            }
        } catch (Exception e) {
            log.warn("MinIO 오브젝트 목록 조회 중 오류: {}", e.getMessage());
        }
        return names;
    }

    /**
     * 지정된 오브젝트 키 그대로 바이트 배열을 MinIO에 업로드 (초기 더미 이미지 시딩용)
     */
    public void uploadBytes(String objectName, byte[] data, String contentType) {
        String resolvedContentType = (contentType != null && !contentType.isBlank())
                ? contentType
                : getContentType(getFileExtension(objectName));
        try (InputStream inputStream = new ByteArrayInputStream(data)) {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectName)
                            .stream(inputStream, data.length, -1)
                            .contentType(resolvedContentType)
                            .build()
            );
        } catch (Exception e) {
            throw new RuntimeException("MinIO 바이트 업로드 실패 (" + objectName + "): " + e.getMessage(), e);
        }
    }
}
