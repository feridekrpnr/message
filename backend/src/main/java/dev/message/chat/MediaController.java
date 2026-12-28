package dev.message.chat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class MediaController {

    private final ChatService chats;

    public MediaController(ChatService chats) {
        this.chats = chats;
    }

    @PostMapping(path = "/api/chats/{chatId}/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ChatService.MessageResponse upload(
            Principal principal,
            @PathVariable Long chatId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "") String caption) {
        return chats.sendAttachment(principal.getName(), chatId, file, caption);
    }

    @GetMapping("/api/chats/{chatId}/media/{messageId}")
    ResponseEntity<Resource> image(
            Principal principal,
            @PathVariable Long chatId,
            @PathVariable Long messageId) throws IOException {
        ChatService.MediaFile media = chats.media(principal.getName(), chatId, messageId);
        Resource resource = new FileSystemResource(media.path());
        ContentDisposition disposition = media.contentType().startsWith("image/")
                ? (media.originalFilename() == null
                        ? ContentDisposition.inline().build()
                        : ContentDisposition.inline().filename(media.originalFilename(), StandardCharsets.UTF_8).build())
                : ContentDisposition.attachment().filename(media.originalFilename(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(media.contentType()))
                .cacheControl(CacheControl.noCache())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(resource);
    }

    @GetMapping("/api/chats/{chatId}/avatar")
    ResponseEntity<Resource> groupAvatar(Principal principal, @PathVariable Long chatId) throws IOException {
        ChatService.MediaFile media = chats.groupAvatar(principal.getName(), chatId);
        Resource resource = new FileSystemResource(media.path());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(media.contentType()))
                .cacheControl(CacheControl.noCache())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .body(resource);
    }
}
