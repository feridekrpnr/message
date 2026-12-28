package dev.message.chat;

import dev.message.user.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "chats")
public class Chat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private AppUser userOne;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private AppUser userTwo;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "chat_participants",
            joinColumns = @JoinColumn(name = "chat_id"),
            inverseJoinColumns = @JoinColumn(name = "user_id"))
    private List<AppUser> participants = new ArrayList<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "chat_admins",
            joinColumns = @JoinColumn(name = "chat_id"),
            inverseJoinColumns = @JoinColumn(name = "user_id"))
    private List<AppUser> admins = new ArrayList<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_id")
    private AppUser createdBy;

    @Column(name = "group_chat", nullable = false, columnDefinition = "boolean not null default false")
    private boolean groupChat;

    @Column(name = "chat_name", length = 60)
    private String chatName;

    @Column(name = "group_visibility", length = 10, nullable = false,
            columnDefinition = "varchar(10) not null default 'PRIVATE'")
    private String groupVisibility = "PRIVATE";

    @Column(name = "avatar_filename", length = 100)
    private String avatarFilename;

    @Column(name = "avatar_content_type", length = 50)
    private String avatarContentType;

    protected Chat() {
    }

    public Chat(AppUser userOne, AppUser userTwo) {
        this.userOne = userOne;
        this.userTwo = userTwo;
    }

    public Chat(AppUser userOne, AppUser userTwo, String chatName, List<AppUser> participants, AppUser createdBy) {
        this(userOne, userTwo, chatName, participants, createdBy, "PRIVATE");
    }

    public Chat(AppUser userOne, AppUser userTwo, String chatName, List<AppUser> participants,
                AppUser createdBy, String groupVisibility) {
        this.userOne = userOne;
        this.userTwo = userTwo;
        this.chatName = chatName;
        this.groupChat = true;
        this.participants = new ArrayList<>(participants);
        this.createdBy = createdBy;
        this.admins.add(createdBy);
        this.groupVisibility = "GLOBAL".equalsIgnoreCase(groupVisibility) ? "GLOBAL" : "PRIVATE";
    }

    public Long getId() {
        return id;
    }

    public AppUser getUserOne() {
        return userOne;
    }

    public AppUser getUserTwo() {
        return userTwo;
    }

    public boolean isGroupChat() {
        return groupChat;
    }

    public String getChatName() {
        return chatName;
    }

    public String getGroupVisibility() {
        return groupVisibility;
    }

    public boolean isGlobalGroup() {
        return groupChat && "GLOBAL".equals(groupVisibility);
    }

    public void setGroupVisibility(String groupVisibility) {
        if (!groupChat) return;
        this.groupVisibility = "GLOBAL".equalsIgnoreCase(groupVisibility) ? "GLOBAL" : "PRIVATE";
    }

    public void addParticipant(AppUser user) {
        if (!hasParticipant(user.getUsername())) {
            participants.add(user);
        }
    }

    public String getAvatarFilename() {
        return avatarFilename;
    }

    public String getAvatarContentType() {
        return avatarContentType;
    }

    public void setAvatar(String filename, String contentType) {
        avatarFilename = filename;
        avatarContentType = contentType;
    }

    public AppUser getCreatedBy() {
        return createdBy;
    }

    public List<AppUser> getAdmins() {
        return List.copyOf(admins);
    }

    public boolean isAdmin(String username) {
        return admins.stream().anyMatch(admin -> admin.getUsername().equals(username));
    }

    public boolean canClaimAdmin() {
        return groupChat && createdBy == null && admins.isEmpty();
    }

    public void claimAdmin(AppUser user) {
        if (!canClaimAdmin()) {
            throw new IllegalStateException("Group already has an administrator");
        }
        createdBy = user;
        admins.add(user);
    }

    public void addAdmin(AppUser user) {
        if (!isAdmin(user.getUsername())) {
            admins.add(user);
        }
    }

    public List<AppUser> getParticipants() {
        return participants.isEmpty() ? List.of(userOne, userTwo) : List.copyOf(participants);
    }

    public boolean hasParticipant(String username) {
        return getParticipants().stream().anyMatch(user -> user.getUsername().equals(username));
    }

    public AppUser otherUser(String username) {
        if (groupChat) {
            throw new IllegalStateException("Group chats do not have a single other participant");
        }
        return userOne.getUsername().equals(username) ? userTwo : userOne;
    }
}
