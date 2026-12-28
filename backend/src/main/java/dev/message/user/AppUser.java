package dev.message.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "app_users")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String username;

    @Column(nullable = false)
    private String password;

    @Column(length = 60)
    private String displayName;

    @Column(length = 100)
    private String avatarFilename;

    @Column(length = 50)
    private String avatarContentType;

    protected AppUser() {
    }

    public AppUser(String username, String password) {
        this.username = username;
        this.password = password;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    public String getDisplayName() {
        return displayName == null || displayName.isBlank() ? username : displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getAvatarFilename() {
        return avatarFilename;
    }

    public String getAvatarContentType() {
        return avatarContentType;
    }

    public void setAvatar(String avatarFilename, String avatarContentType) {
        this.avatarFilename = avatarFilename;
        this.avatarContentType = avatarContentType;
    }
}
