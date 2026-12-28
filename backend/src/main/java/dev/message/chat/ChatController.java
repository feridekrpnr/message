package dev.message.chat;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.security.Principal;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ChatController {

    private final ChatService chats;

    public ChatController(ChatService chats) {
        this.chats = chats;
    }

    @GetMapping("/users")
    List<ChatService.UserResponse> users(Principal principal) {
        return chats.listUsers(principal.getName());
    }

    @GetMapping("/chats")
    List<ChatService.ChatResponse> chats(Principal principal) {
        return chats.listChats(principal.getName());
    }

    @PostMapping("/chats")
    ChatService.ChatResponse openChat(Principal principal, @Valid @RequestBody OpenChatRequest request) {
        return chats.openChat(principal.getName(), request.username());
    }

    @PostMapping("/chats/group")
    ChatService.ChatResponse createGroup(Principal principal, @Valid @RequestBody CreateGroupRequest request) {
        return chats.createGroupChat(principal.getName(), request.name(), request.usernames(), request.visibility());
    }

    @PostMapping("/chats/{chatId}/join")
    ChatService.ChatResponse joinGlobalGroup(Principal principal, @PathVariable Long chatId) {
        return chats.joinGlobalGroup(principal.getName(), chatId);
    }

    @PostMapping("/chats/{chatId}/admins")
    ChatService.ChatResponse promoteAdmin(
            Principal principal,
            @PathVariable Long chatId,
            @Valid @RequestBody PromoteAdminRequest request) {
        return chats.promoteGroupAdmin(principal.getName(), chatId, request.username());
    }

    @PostMapping("/chats/{chatId}/admins/claim")
    ChatService.ChatResponse claimAdmin(Principal principal, @PathVariable Long chatId) {
        return chats.claimLegacyGroupAdmin(principal.getName(), chatId);
    }

    @PostMapping(path = "/chats/{chatId}/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ChatService.ChatResponse updateGroupAvatar(
            Principal principal,
            @PathVariable Long chatId,
            @RequestParam("file") MultipartFile file) {
        return chats.updateGroupAvatar(principal.getName(), chatId, file);
    }

    @GetMapping("/chats/{chatId}/messages")
    ChatService.MessagePage history(
            Principal principal,
            @PathVariable Long chatId,
            @RequestParam(required = false) Long beforeId) {
        return chats.history(principal.getName(), chatId, beforeId);
    }

    @PostMapping("/chats/{chatId}/read")
    ChatService.ReadReceipt markRead(Principal principal, @PathVariable Long chatId) {
        return chats.markRead(principal.getName(), chatId);
    }

    record OpenChatRequest(@NotBlank @Size(max = 30) String username) {
    }

    record CreateGroupRequest(
            @NotBlank @Size(max = 60) String name,
            @NotNull @Size(min = 2, max = 50) List<@NotBlank @Size(max = 30) String> usernames,
            @NotBlank @Pattern(regexp = "^(PRIVATE|GLOBAL)$") String visibility) {
    }

    record PromoteAdminRequest(@NotBlank @Size(max = 30) String username) {
    }
}
