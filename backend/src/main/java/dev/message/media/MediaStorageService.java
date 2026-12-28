package dev.message.media;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MediaStorageService {

    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024;
    private static final long MAX_IMAGE_SIZE = 5 * 1024 * 1024;
    private static final long MAX_IMAGE_PIXELS = 20_000_000;
    private static final Map<String, String> SUPPORTED_TYPES = Map.ofEntries(
            Map.entry("png", "image/png"),
            Map.entry("jpg", "image/jpeg"),
            Map.entry("jpeg", "image/jpeg"),
            Map.entry("pdf", "application/pdf"),
            Map.entry("doc", "application/msword"),
            Map.entry("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
            Map.entry("xls", "application/vnd.ms-excel"),
            Map.entry("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
            Map.entry("ppt", "application/vnd.ms-powerpoint"),
            Map.entry("pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation"),
            Map.entry("txt", "text/plain"),
            Map.entry("csv", "text/csv"),
            Map.entry("rtf", "application/rtf"),
            Map.entry("mp3", "audio/mpeg"),
            Map.entry("wav", "audio/wav"),
            Map.entry("ogg", "audio/ogg"),
            Map.entry("m4a", "audio/mp4"),
            Map.entry("mp4", "video/mp4"),
            Map.entry("webm", "video/webm"),
            Map.entry("mov", "video/quicktime"));

    private final Path storageDirectory;

    public MediaStorageService(@Value("${app.media.storage-dir:uploads}") String storageDirectory) {
        this.storageDirectory = Path.of(storageDirectory).toAbsolutePath().normalize();
    }

    public StoredMedia storeImage(MultipartFile file) {
        String extension = extensionOf(safeOriginalFilename(file.getOriginalFilename()));
        if (file.isEmpty() || file.getSize() > MAX_IMAGE_SIZE
                || !Set.of("png", "jpg", "jpeg").contains(extension)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "JPEG veya PNG görseli 5 MB sınırı içinde olmalıdır.");
        }
        return storeAttachment(file);
    }

    public StoredMedia storeAttachment(MultipartFile file) {
        if (file.isEmpty() || file.getSize() > MAX_FILE_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dosya 1 bayt ile 10 MB arasında olmalıdır.");
        }

        String originalFilename = safeOriginalFilename(file.getOriginalFilename());
        String extension = extensionOf(originalFilename);
        String contentType = SUPPORTED_TYPES.get(extension);
        if (contentType == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Bu dosya türü desteklenmiyor. PDF, Office, metin, ses veya video dosyası seçin.");
        }

        String storedExtension = extension;
        if (contentType.startsWith("image/")) {
            ImageType imageType = identifyImage(file);
            if (!imageType.extension().equals("." + extension.replace("jpeg", "jpg"))) {
                throw invalidImage();
            }
            storedExtension = imageType.extension().substring(1);
        }

        String filename = UUID.randomUUID() + "." + storedExtension;
        Path destination = storageDirectory.resolve(filename).normalize();
        if (!destination.startsWith(storageDirectory)) {
            throw new IllegalStateException("Generated media path is outside the storage directory");
        }

        try {
            Files.createDirectories(storageDirectory);
            try (InputStream input = file.getInputStream()) {
                Files.copy(input, destination);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Could not store uploaded file", exception);
        }
        return new StoredMedia(filename, contentType, originalFilename);
    }

    public Path resolve(String filename) {
        Path path = storageDirectory.resolve(filename).normalize();
        if (!path.startsWith(storageDirectory)) {
            throw new IllegalStateException("Media path is outside the storage directory");
        }
        return path;
    }

    private ImageType identifyImage(MultipartFile file) {
        try (InputStream input = file.getInputStream();
             ImageInputStream imageInput = ImageIO.createImageInputStream(input)) {
            if (imageInput == null) {
                throw invalidImage();
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(imageInput);
            if (!readers.hasNext()) {
                throw invalidImage();
            }

            ImageReader reader = readers.next();
            try {
                reader.setInput(imageInput, true, true);
                String format = reader.getFormatName().toLowerCase();
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || (long) width * height > MAX_IMAGE_PIXELS) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST, "Image dimensions must not exceed 20 megapixels");
                }
                return switch (format) {
                    case "png" -> new ImageType(".png", "image/png");
                    case "jpeg", "jpg" -> new ImageType(".jpg", "image/jpeg");
                    default -> throw invalidImage();
                };
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Uploaded file is not a valid image", exception);
        }
    }

    private ResponseStatusException invalidImage() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only valid JPEG and PNG images are supported");
    }

    private static String safeOriginalFilename(String filename) {
        String basename = filename == null ? "" : filename.replace('\\', '/');
        basename = basename.substring(basename.lastIndexOf('/') + 1)
                .replaceAll("[\\p{Cntrl}]", "")
                .trim();
        if (basename.isBlank()) {
            return "dosya";
        }
        return basename.length() > 255 ? basename.substring(basename.length() - 255) : basename;
    }

    private static String extensionOf(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot < 0 ? "" : filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public record StoredMedia(String filename, String contentType, String originalFilename) {
    }

    private record ImageType(String extension, String contentType) {
    }
}
