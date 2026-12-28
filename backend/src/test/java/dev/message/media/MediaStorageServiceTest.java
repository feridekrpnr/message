package dev.message.media;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

class MediaStorageServiceTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void storesImagesWithGeneratedNamesAndDetectedContentTypes() throws Exception {
        MediaStorageService storage = new MediaStorageService(temporaryDirectory.toString());
        MockMultipartFile image = new MockMultipartFile(
                "file", "user-supplied-name.png", "image/png", createPng());

        MediaStorageService.StoredMedia stored = storage.storeImage(image);

        assertTrue(stored.filename().endsWith(".png"));
        assertEquals("image/png", stored.contentType());
        assertTrue(Files.isRegularFile(storage.resolve(stored.filename())));
    }

    @Test
    void rejectsNonImageFilesEvenWhenTheyClaimToBePng() {
        MediaStorageService storage = new MediaStorageService(temporaryDirectory.toString());
        MockMultipartFile text = new MockMultipartFile(
                "file", "picture.png", "image/png", "not an image".getBytes());

        assertThrows(ResponseStatusException.class, () -> storage.storeImage(text));
    }

    @Test
    void rejectsImagesOverFiveMegabytes() {
        MediaStorageService storage = new MediaStorageService(temporaryDirectory.toString());
        MockMultipartFile oversized = new MockMultipartFile(
                "file", "large.png", "image/png", new byte[5 * 1024 * 1024 + 1]);

        assertThrows(ResponseStatusException.class, () -> storage.storeImage(oversized));
    }

    @Test
    void storesSupportedAttachmentsWithSafeNamesAndKnownContentTypes() throws Exception {
        MediaStorageService storage = new MediaStorageService(temporaryDirectory.toString());
        MockMultipartFile document = new MockMultipartFile(
                "file", "../notlar.txt", "application/octet-stream", "Merhaba".getBytes());

        MediaStorageService.StoredMedia stored = storage.storeAttachment(document);

        assertEquals("notlar.txt", stored.originalFilename());
        assertEquals("text/plain", stored.contentType());
        assertTrue(stored.filename().endsWith(".txt"));
        assertTrue(Files.isRegularFile(storage.resolve(stored.filename())));
    }

    @Test
    void rejectsUnsupportedAttachmentTypes() {
        MediaStorageService storage = new MediaStorageService(temporaryDirectory.toString());
        MockMultipartFile executable = new MockMultipartFile(
                "file", "program.exe", "application/octet-stream", new byte[] {1, 2, 3});

        assertThrows(ResponseStatusException.class, () -> storage.storeAttachment(executable));
    }

    @Test
    void rejectsAttachmentsOverTenMegabytes() {
        MediaStorageService storage = new MediaStorageService(temporaryDirectory.toString());
        MockMultipartFile oversized = new MockMultipartFile(
                "file", "large.pdf", "application/pdf", new byte[10 * 1024 * 1024 + 1]);

        assertThrows(ResponseStatusException.class, () -> storage.storeAttachment(oversized));
    }

    private byte[] createPng() throws Exception {
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}
