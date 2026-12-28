package dev.message.chat;

import dev.message.media.MediaStorageService;
import dev.message.presence.PresenceService;
import dev.message.user.AppUser;
import dev.message.user.UserRepository;
import java.util.ArrayList;
import java.util.Collections;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ChatService {

    private final UserRepository users;
    private final ChatRepository chats;
    private final ChatMessageRepository messages;
    private final ChatReadStateRepository readStates;
    private final SimpMessagingTemplate messaging;
    private final PresenceService presence;
    private final MediaStorageService mediaStorage;

    public ChatService(
            UserRepository users,
            ChatRepository chats,
            ChatMessageRepository messages,
            ChatReadStateRepository readStates,
            SimpMessagingTemplate messaging,
            PresenceService presence,
            MediaStorageService mediaStorage) {
        this.users = users;
        this.chats = chats;
        this.messages = messages;
        this.readStates = readStates;
        this.messaging = messaging;
        this.presence = presence;
        this.mediaStorage = mediaStorage;
    }

    private static String groupAvatarUrl(Chat chat) {
        return chat.getAvatarFilename() == null
                ? null
                : "/api/chats/" + chat.getId() + "/avatar?v=" + chat.getAvatarFilename();
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listUsers(String currentUsername) {
        return users.findAllByOrderByUsernameAsc().stream()
                .filter(user -> !user.getUsername().equals(currentUsername))
                .filter(user -> !"mimo_asistan".equals(user.getUsername()))
                .map(user -> new UserResponse(
                        user.getUsername(),
                        user.getDisplayName(),
                        avatarUrl(user),
                        presence.isOnline(user.getUsername()),
                        user.getCompanyName(),
                        user.getCompanyAddress(),
                        companyLogoUrl(user)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ChatResponse> listChats(String username) {
        return chats.findAllVisibleToUser(username).stream()
                .map(chat -> toChatResponse(chat, username))
                .sorted(Comparator.comparing(
                        ChatResponse::lastMessageAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    @Transactional
    public ChatResponse openChat(String currentUsername, String otherUsername) {
        if (currentUsername.equals(otherUsername)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot start a chat with yourself");
        }
        AppUser current = findUser(currentUsername);
        AppUser other = findUser(otherUsername);
        AppUser first = current.getId() < other.getId() ? current : other;
        AppUser second = first == current ? other : current;
        Chat chat = chats.findByUserOneIdAndUserTwoIdAndGroupChatFalse(first.getId(), second.getId())
                .orElseGet(() -> chats.save(new Chat(first, second)));
        return toChatResponse(chat, currentUsername);
    }

    @Transactional
    public ChatResponse createGroupChat(String currentUsername, String name, List<String> usernames, String visibility) {
        List<String> uniqueUsernames = usernames.stream().distinct().toList();
        if (uniqueUsernames.size() < 2 || uniqueUsernames.size() != usernames.size()
                || uniqueUsernames.contains(currentUsername)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Bir grup için kendin dışında en az iki farklı kişi seç.");
        }

        List<AppUser> participants = new ArrayList<>();
        participants.add(findUser(currentUsername));
        uniqueUsernames.stream().map(this::findUser).forEach(participants::add);
        participants.sort(java.util.Comparator.comparing(AppUser::getId));
        Chat group = chats.save(new Chat(
                participants.get(0),
                participants.get(1),
                name.trim(),
                participants,
                findUser(currentUsername),
                visibility));
        return toChatResponse(group, currentUsername);
    }

    @Transactional
    public ChatResponse joinGlobalGroup(String currentUsername, Long chatId) {
        Chat group = chats.findById(chatId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat not found"));
        if (!group.isGlobalGroup()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Yalnızca global gruplara katılabilirsiniz.");
        }
        group.addParticipant(findUser(currentUsername));
        return toChatResponse(group, currentUsername);
    }

    @Transactional
    public ChatResponse updateGroupAvatar(String currentUsername, Long chatId, MultipartFile file) {
        Chat group = findChatForUser(currentUsername, chatId);
        if (!group.isGroupChat()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Grup fotoğrafı yalnızca grup sohbetlerinde kullanılabilir.");
        }
        if (!group.isAdmin(currentUsername)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Grup fotoğrafını yalnızca yöneticiler değiştirebilir.");
        }
        MediaStorageService.StoredMedia stored = mediaStorage.storeImage(file);
        group.setAvatar(stored.filename(), stored.contentType());
        ChatResponse response = toChatResponse(group, currentUsername);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                messaging.convertAndSend("/topic/chat-profiles", response);
            }
        });
        return response;
    }

    @Transactional(readOnly = true)
    public MediaFile groupAvatar(String username, Long chatId) {
        Chat group = findChatForUser(username, chatId);
        if (!group.isGroupChat() || group.getAvatarFilename() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Grup fotoğrafı bulunamadı.");
        }
        Path path = mediaStorage.resolve(group.getAvatarFilename());
        if (!Files.isRegularFile(path)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Grup fotoğrafı dosyası bulunamadı.");
        }
        return new MediaFile(path, group.getAvatarContentType(), group.getAvatarFilename());
    }

    @Transactional
    public ChatResponse promoteGroupAdmin(String currentUsername, Long chatId, String username) {
        Chat group = findChatForUser(currentUsername, chatId);
        if (!group.isGroupChat()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Bu işlem yalnızca grup sohbetlerinde kullanılabilir.");
        }
        if (!group.isAdmin(currentUsername)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Yalnızca grup yöneticileri yeni yönetici atayabilir.");
        }
        AppUser member = findUser(username);
        if (!group.hasParticipant(username)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Seçilen kişi bu grubun üyesi değil.");
        }
        group.addAdmin(member);
        return toChatResponse(group, currentUsername);
    }

    @Transactional
    public ChatResponse claimLegacyGroupAdmin(String currentUsername, Long chatId) {
        Chat group = chats.findByIdForUpdate(chatId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat not found"));
        if (!group.hasParticipant(currentUsername)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not a participant in this chat");
        }
        if (!group.canClaimAdmin()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Bu grubun zaten bir yöneticisi var.");
        }
        group.claimAdmin(findUser(currentUsername));
        return toChatResponse(group, currentUsername);
    }

    @Transactional(readOnly = true)
    public MessagePage history(String username, Long chatId, Long beforeId) {
        Chat chat = findChatForUser(username, chatId);
        Long peerReadThrough = chat.isGroupChat()
                ? null
                : readStates.findByChatIdAndUserId(
                                chatId, findUser(chat.otherUser(username).getUsername()).getId())
                        .map(ChatReadState::getLastReadMessageId)
                        .orElse(null);
        List<ChatMessage> page = (beforeId == null
                ? messages.findByChatIdOrderByIdDesc(chat.getId(), PageRequest.of(0, 31))
                : messages.findByChatIdAndIdLessThanOrderByIdDesc(
                        chat.getId(), beforeId, PageRequest.of(0, 31)));
        boolean hasMore = page.size() > 30;
        List<MessageResponse> items = page.stream()
                .limit(30)
                .map(message -> toResponse(message, peerReadThrough, username))
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        Collections.reverse(items);
        Long nextBeforeId = items.isEmpty() ? null : items.get(0).id();
        return new MessagePage(items, hasMore, nextBeforeId);
    }

    @Transactional
    public ReadReceipt markRead(String username, Long chatId) {
        Chat chat = chats.findByIdForUpdate(chatId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat not found"));
        if (!chat.hasParticipant(username)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not a participant in this chat");
        }
        AppUser reader = findUser(username);
        Long latestMessageId = messages.findFirstByChatIdOrderByIdDesc(chatId)
                .map(ChatMessage::getId)
                .orElse(null);
        if (latestMessageId == null) {
            return new ReadReceipt(chatId, username, null);
        }

        ChatReadState state = readStates.findByChatIdAndUserId(chatId, reader.getId())
                .orElseGet(() -> new ChatReadState(chat, reader, null));
        Long previousReadMessageId = state.getLastReadMessageId();
        state.markReadThrough(latestMessageId);
        readStates.save(state);
        Long lastReadMessageId = state.getLastReadMessageId();
        if (!lastReadMessageId.equals(previousReadMessageId)) {
            ReadReceipt receipt = new ReadReceipt(chatId, username, lastReadMessageId);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    chat.getParticipants().forEach(participant ->
                            messaging.convertAndSendToUser(
                                    participant.getUsername(), "/queue/chat-read", receipt));
                }
            });
        }
        return new ReadReceipt(chatId, username, lastReadMessageId);
    }

    @Transactional
    public MessageResponse send(String username, Long chatId, String content) {
        String cleanContent = content == null ? "" : content.trim();
        if (cleanContent.isEmpty() || cleanContent.length() > 2000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message must be 1 to 2000 characters");
        }
        Chat chat = findChatForUser(username, chatId);
        AppUser sender = findUser(username);
        MessageResponse response = toResponse(messages.save(new ChatMessage(chat, sender, cleanContent)));
        notifyParticipants(chat, response);
        return response;
    }

    @Transactional
    public MessageResponse sendAttachment(String username, Long chatId, MultipartFile file, String caption) {
        String cleanCaption = caption == null ? "" : caption.trim();
        if (cleanCaption.length() > 2000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Caption must be at most 2000 characters");
        }
        Chat chat = findChatForUser(username, chatId);
        AppUser sender = findUser(username);
        MediaStorageService.StoredMedia stored = mediaStorage.storeAttachment(file);
        ChatMessage message = messages.save(new ChatMessage(
                chat, sender, cleanCaption, stored.filename(), stored.contentType(), stored.originalFilename()));
        MessageResponse response = toResponse(message);
        notifyParticipants(chat, response);
        return response;
    }

    @Transactional(readOnly = true)
    public MediaFile media(String username, Long chatId, Long messageId) {
        Chat chat = findChatForUser(username, chatId);
        ChatMessage message = messages.findById(messageId)
                .filter(item -> item.getChat().getId().equals(chat.getId()))
                .filter(item -> item.getMediaFilename() != null)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Image not found"));
        Path path = mediaStorage.resolve(message.getMediaFilename());
        if (!Files.isRegularFile(path)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image file not found");
        }
        return new MediaFile(path, message.getMediaContentType(), message.getMediaOriginalFilename());
    }

    private void notifyParticipants(Chat chat, MessageResponse response) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                chat.getParticipants().forEach(participant ->
                        messaging.convertAndSendToUser(participant.getUsername(), "/queue/messages", response));
            }
        });
    }

    private Chat findChatForUser(String username, Long chatId) {
        Chat chat = chats.findById(chatId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat not found"));
        if (!chat.hasParticipant(username)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not a participant in this chat");
        }
        return chat;
    }

    private AppUser findUser(String username) {
        return users.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private static String avatarUrl(AppUser user) {
        return user.getAvatarFilename() == null
                ? null
                : "/api/users/" + user.getUsername() + "/avatar";
    }

    private static String companyLogoUrl(AppUser user) {
        return user.getCompanyLogoFilename() == null
                ? null
                : "/api/auth/company-logo/" + user.getUsername();
    }

    private ChatResponse toChatResponse(Chat chat, String currentUsername) {
        AppUser currentUser = findUser(currentUsername);
        List<ParticipantResponse> participants = chat.getParticipants().stream()
                .map(user -> new ParticipantResponse(
                        user.getUsername(),
                        user.getDisplayName(),
                        avatarUrl(user),
                        presence.isOnline(user.getUsername()),
                        chat.isGroupChat() && chat.isAdmin(user.getUsername()),
                        user.getCompanyName(),
                        user.getCompanyAddress(),
                        companyLogoUrl(user)))
                .toList();
        ChatMessage latestMessage = messages.findFirstByChatIdOrderByIdDesc(chat.getId()).orElse(null);
        Long currentUserReadThrough = readStates.findByChatIdAndUserId(chat.getId(), currentUser.getId())
                .map(ChatReadState::getLastReadMessageId)
                .orElse(null);
        Long peerReadThrough = chat.isGroupChat()
                ? null
                : readStates.findByChatIdAndUserId(
                                chat.getId(), findUser(chat.otherUser(currentUsername).getUsername()).getId())
                        .map(ChatReadState::getLastReadMessageId)
                        .orElse(null);
        long unreadCount = messages.countUnreadForUser(chat.getId(), currentUser.getId());
        if (chat.isGroupChat()) {
            return new ChatResponse(
                    chat.getId(),
                    null,
                    chat.getChatName(),
                    groupAvatarUrl(chat),
                    participants.stream().anyMatch(ParticipantResponse::online),
                    true,
                    chat.getChatName(),
                    chat.getGroupVisibility(),
                    participants,
                    chat.isAdmin(currentUsername),
                    chat.canClaimAdmin(),
                    latestMessage == null ? null : latestMessage.getId(),
                    latestMessage == null ? null : latestMessage.getContent(),
                    latestMessage == null ? null : latestMessage.getMediaOriginalFilename(),
                    latestMessage == null ? null : latestMessage.getSender().getUsername(),
                    latestMessage == null ? null : latestMessage.getSender().getDisplayName(),
                    latestMessage == null ? null : latestMessage.getSentAt(),
                    unreadCount,
                    currentUserReadThrough,
                    null,
                    null,
                    null,
                    null);
        }
        AppUser other = chat.otherUser(currentUsername);
        return new ChatResponse(
                chat.getId(),
                other.getUsername(),
                other.getDisplayName(),
                avatarUrl(other),
                presence.isOnline(other.getUsername()),
                false,
                null,
                null,
                participants,
                false,
                false,
                latestMessage == null ? null : latestMessage.getId(),
                latestMessage == null ? null : latestMessage.getContent(),
                latestMessage == null ? null : latestMessage.getMediaOriginalFilename(),
                latestMessage == null ? null : latestMessage.getSender().getUsername(),
                latestMessage == null ? null : latestMessage.getSender().getDisplayName(),
                latestMessage == null ? null : latestMessage.getSentAt(),
                unreadCount,
                currentUserReadThrough,
                peerReadThrough,
                other.getCompanyName(),
                other.getCompanyAddress(),
                companyLogoUrl(other));
    }

    private static MessageResponse toResponse(ChatMessage message) {
        return toResponse(message, null, null);
    }

    private static MessageResponse toResponse(ChatMessage message, Long peerReadThrough, String currentUsername) {
        String contentType = message.getMediaContentType();
        boolean image = contentType != null && contentType.startsWith("image/");
        String mediaUrl = message.getMediaFilename() == null
                ? null
                : "/api/chats/" + message.getChat().getId() + "/media/" + message.getId();
        return new MessageResponse(
                message.getId(),
                message.getChat().getId(),
                message.getSender().getUsername(),
                message.getSender().getDisplayName(),
                message.getContent(),
                message.getSentAt(),
                image ? mediaUrl : null,
                !image ? mediaUrl : null,
                message.getMediaOriginalFilename(),
                currentUsername != null
                        && message.getSender().getUsername().equals(currentUsername)
                        && peerReadThrough != null
                        && message.getId() <= peerReadThrough);
    }

    public record UserResponse(
            String username,
            String displayName,
            String avatarUrl,
            boolean online,
            String companyName,
            String companyAddress,
            String companyLogoUrl) {
    }

    public record ChatResponse(
            Long id,
            String otherUsername,
            String displayName,
            String avatarUrl,
            boolean online,
            boolean groupChat,
            String chatName,
            String groupVisibility,
            List<ParticipantResponse> participants,
            boolean currentUserAdmin,
            boolean canClaimAdmin,
            Long lastMessageId,
            String lastMessageContent,
            String lastMessageFileName,
            String lastMessageSender,
            String lastMessageSenderDisplayName,
            Instant lastMessageAt,
            long unreadCount,
            Long currentUserReadThrough,
            Long peerReadThrough,
            String companyName,
            String companyAddress,
            String companyLogoUrl) {
    }

    public record ParticipantResponse(
            String username,
            String displayName,
            String avatarUrl,
            boolean online,
            boolean admin,
            String companyName,
            String companyAddress,
            String companyLogoUrl) {
    }

    public record MessageResponse(
            Long id, Long chatId, String sender, String senderDisplayName, String content,
            Instant sentAt, String imageUrl, String fileUrl, String fileName, boolean readByRecipient) {
    }

    public record ReadReceipt(Long chatId, String username, Long lastReadMessageId) {
    }
    public record MessagePage(List<MessageResponse> messages, boolean hasMore, Long nextBeforeId) {
    }

    public record MediaFile(Path path, String contentType, String originalFilename) {
    }
}
