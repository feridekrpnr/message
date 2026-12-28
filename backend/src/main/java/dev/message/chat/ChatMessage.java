package dev.message.chat;

import dev.message.user.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "chat_messages")
public class ChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Chat chat;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private AppUser sender;

    @Column(nullable = false, length = 2000)
    private String content;

    @Column(length = 100)
    private String mediaFilename;

    @Column(length = 150)
    private String mediaContentType;

    @Column(length = 255)
    private String mediaOriginalFilename;

    @Column(nullable = false)
    private Instant sentAt;

    protected ChatMessage() {
    }

    public ChatMessage(Chat chat, AppUser sender, String content) {
        this(chat, sender, content, Instant.now());
    }

    public ChatMessage(Chat chat, AppUser sender, String content, Instant sentAt) {
        this.chat = chat;
        this.sender = sender;
        this.content = content;
        this.sentAt = sentAt;
    }

    public ChatMessage(
            Chat chat, AppUser sender, String caption, String mediaFilename,
            String mediaContentType, String mediaOriginalFilename) {
        this.chat = chat;
        this.sender = sender;
        this.content = caption;
        this.mediaFilename = mediaFilename;
        this.mediaContentType = mediaContentType;
        this.mediaOriginalFilename = mediaOriginalFilename;
        this.sentAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Chat getChat() {
        return chat;
    }

    public AppUser getSender() {
        return sender;
    }

    public String getContent() {
        return content;
    }

    public String getMediaFilename() {
        return mediaFilename;
    }

    public String getMediaContentType() {
        return mediaContentType;
    }

    public String getMediaOriginalFilename() {
        return mediaOriginalFilename;
    }

    public Instant getSentAt() {
        return sentAt;
    }
}
