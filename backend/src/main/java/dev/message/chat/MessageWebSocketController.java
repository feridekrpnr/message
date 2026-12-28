package dev.message.chat;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.security.Principal;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.stereotype.Controller;

@Controller
public class MessageWebSocketController {

    private final ChatService chats;

    public MessageWebSocketController(ChatService chats) {
        this.chats = chats;
    }

    @MessageMapping("/messages")
    public void send(@Valid SendMessageRequest request, Principal principal) {
        chats.send(principal.getName(), request.chatId(), request.content());
    }

    record SendMessageRequest(@NotNull Long chatId, @NotBlank @Size(max = 2000) String content) {
    }
}
