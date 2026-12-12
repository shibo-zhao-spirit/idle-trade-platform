package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ImageUploadService {
    private static final long MAX_SIZE = 5L * 1024 * 1024;
    private static final Map<String, String> TYPES = Map.of("jpg", "image/jpeg", "jpeg", "image/jpeg", "png", "image/png", "webp", "image/webp");
    private final Path uploadDir;

    public ImageUploadService(@Value("${app.upload.dir:./uploads}") String uploadDir) {
        this.uploadDir = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    public String upload(MultipartFile file) {
        if (file == null || file.isEmpty()) throw ApiException.badRequest("Image file must not be empty");
        if (file.getSize() > MAX_SIZE) throw ApiException.badRequest("Image file must be 5 MB or smaller");
        String original = file.getOriginalFilename();
        String extension = original == null || !original.contains(".") ? "" : original.substring(original.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        String expectedType = TYPES.get(extension);
        if (expectedType == null || file.getContentType() == null || !expectedType.equalsIgnoreCase(file.getContentType())) {
            throw ApiException.badRequest("Only jpg, jpeg, png, and webp images are allowed with a matching Content-Type");
        }
        try {
            if (!hasValidImageSignature(file.getBytes(), extension)) throw ApiException.badRequest("Uploaded file is not a valid image");
            Files.createDirectories(uploadDir);
            Path destination = uploadDir.resolve(UUID.randomUUID() + "." + extension).normalize();
            if (!destination.startsWith(uploadDir)) throw ApiException.badRequest("Invalid image path");
            file.transferTo(destination);
            return "/uploads/" + destination.getFileName();
        } catch (IOException ex) {
            throw ApiException.badRequest("Unable to store image file");
        }
    }

    private boolean hasValidImageSignature(byte[] bytes, String extension) throws IOException {
        if ("webp".equals(extension)) {
            return bytes.length >= 12 && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
        }
        var image = ImageIO.read(new ByteArrayInputStream(bytes));
        if (image == null) return false;
        return switch (extension) {
            case "png" -> bytes.length >= 8 && (bytes[0] & 0xff) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G';
            case "jpg", "jpeg" -> bytes.length >= 3 && (bytes[0] & 0xff) == 0xff && (bytes[1] & 0xff) == 0xd8 && (bytes[2] & 0xff) == 0xff;
            default -> false;
        };
    }
}
