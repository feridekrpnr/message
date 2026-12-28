package dev.message.user;

import dev.message.media.MediaStorageService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Principal;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Validated
public class UserProfileController {

    private final UserRepository users;
    private final MediaStorageService mediaStorage;
    private final SimpMessagingTemplate messaging;

    public UserProfileController(
            UserRepository users,
            MediaStorageService mediaStorage,
            SimpMessagingTemplate messaging) {
        this.users = users;
        this.mediaStorage = mediaStorage;
        this.messaging = messaging;
    }

    @PostMapping(path = "/api/auth/profile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    ProfileResponse update(
            Principal principal,
            @RequestParam("displayName") @NotBlank @Size(max = 60) String displayName,
            @RequestParam(value = "avatar", required = false) MultipartFile avatar) {
        AppUser user = findUser(principal.getName());
        user.setDisplayName(displayName.trim());

        if (avatar != null && !avatar.isEmpty()) {
            MediaStorageService.StoredMedia stored = mediaStorage.storeImage(avatar);
            user.setAvatar(stored.filename(), stored.contentType());
        }

        ProfileResponse response = toResponse(user);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                messaging.convertAndSend("/topic/profiles", response);
            }
        });
        return response;
    }

    @GetMapping("/api/users/{username}/avatar")
    @Transactional(readOnly = true)
    ResponseEntity<Resource> avatar(@PathVariable String username) throws IOException {
        AppUser user = findUser(username);
        if (user.getAvatarFilename() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Profile photo not found");
        }

        Path path = mediaStorage.resolve(user.getAvatarFilename());
        if (!Files.isRegularFile(path)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Profile photo file not found");
        }

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(user.getAvatarContentType()))
                .cacheControl(CacheControl.noCache())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .body(new FileSystemResource(path));
    }

    private AppUser findUser(String username) {
        return users.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private ProfileResponse toResponse(AppUser user) {
        return new ProfileResponse(
                user.getUsername(),
                user.getDisplayName(),
                user.getAvatarFilename() == null ? null : "/api/users/" + user.getUsername() + "/avatar");
    }

    public record ProfileResponse(String username, String displayName, String avatarUrl) {
    }
}
