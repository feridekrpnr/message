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

    @Column(length = 120)
    private String companyName;

    @Column(length = 255)
    private String companyAddress;

    @Column(length = 255, unique = true)
    private String email;

    @Column(nullable = false, columnDefinition = "boolean not null default false")
    private boolean emailVerified;

    @Column(length = 100)
    private String companyLogoFilename;

    @Column(length = 50)
    private String companyLogoContentType;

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

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public String getCompanyAddress() {
        return companyAddress;
    }

    public void setCompanyAddress(String companyAddress) {
        this.companyAddress = companyAddress;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }

    public void setEmailVerified(boolean emailVerified) {
        this.emailVerified = emailVerified;
    }

    public String getCompanyLogoFilename() {
        return companyLogoFilename;
    }

    public String getCompanyLogoContentType() {
        return companyLogoContentType;
    }

    public void setCompanyLogo(String companyLogoFilename, String companyLogoContentType) {
        this.companyLogoFilename = companyLogoFilename;
        this.companyLogoContentType = companyLogoContentType;
    }
}
