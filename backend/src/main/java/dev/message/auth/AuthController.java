package dev.message.auth;

import dev.message.user.AppUser;
import dev.message.user.UserRepository;
import dev.message.media.MediaStorageService;
import dev.message.chat.Chat;
import dev.message.chat.ChatMessage;
import dev.message.chat.ChatMessageRepository;
import dev.message.chat.ChatRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.security.SecureRandom;
import java.time.Instant;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.SimpleMailMessage;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final MediaStorageService mediaStorage;
    private final ChatRepository chats;
    private final ChatMessageRepository chatMessages;
    private final JavaMailSender mailSender;
    private final String authMode;
    private final Map<String, PendingRegistration> pendingRegistrations = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    public AuthController(
            UserRepository users,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            SecurityContextRepository securityContextRepository,
            MediaStorageService mediaStorage,
            ChatRepository chats,
            ChatMessageRepository chatMessages,
            JavaMailSender mailSender,
            @Value("${app.auth-mode:test}") String authMode) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.mediaStorage = mediaStorage;
        this.chats = chats;
        this.chatMessages = chatMessages;
        this.mailSender = mailSender;
        this.authMode = authMode;
    }

    @GetMapping("/csrf")
    CsrfResponse csrf(CsrfToken csrfToken) {
        return new CsrfResponse(csrfToken.getToken());
    }

    @PostMapping(path = "/register/start", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    VerificationStartResponse registerStart(
            @RequestParam("username") @NotBlank @Pattern(regexp = "^[a-zA-Z0-9_]{3,30}$") String username,
            @RequestParam("password") @NotBlank @Size(min = 8, max = 72) String password,
            @RequestParam("email") @NotBlank @Size(max = 255) String email,
            @RequestParam("companyName") @NotBlank @Size(max = 120) String companyName,
            @RequestParam(value = "companyAddress", required = false) @Size(max = 255) String companyAddress,
            @RequestParam(value = "companyLogo", required = false) MultipartFile companyLogo) {
        String normalizedEmail = email.trim().toLowerCase();
        if (!normalizedEmail.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Geçerli bir e-posta adresi girin.");
        }
        if (users.existsByUsername(username)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username is already taken");
        }
        if (users.findAllByOrderByUsernameAsc().stream()
                .anyMatch(user -> normalizedEmail.equalsIgnoreCase(user.getEmail()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Bu e-posta adresi zaten kullanılıyor.");
        }

        String code = "test".equalsIgnoreCase(authMode) || "local".equalsIgnoreCase(authMode)
                ? "111111"
                : String.format("%06d", random.nextInt(1_000_000));
        String companyLogoFilename = null;
        String companyLogoContentType = null;
        if (companyLogo != null && !companyLogo.isEmpty()) {
            MediaStorageService.StoredMedia stored = mediaStorage.storeImage(companyLogo);
            companyLogoFilename = stored.filename();
            companyLogoContentType = stored.contentType();
        }
        pendingRegistrations.put(normalizedEmail, new PendingRegistration(
                username, password, normalizedEmail, companyName.trim(),
                companyAddress == null ? null : companyAddress.trim(),
                companyLogoFilename, companyLogoContentType,
                code, Instant.now().plusSeconds(600)));

        if (!"test".equalsIgnoreCase(authMode) && !"local".equalsIgnoreCase(authMode)) {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(normalizedEmail);
            message.setSubject("Mimo kayıt doğrulama kodu");
            message.setText("Doğrulama kodunuz: " + code);
            mailSender.send(message);
        }
        return new VerificationStartResponse(true, "test".equalsIgnoreCase(authMode) || "local".equalsIgnoreCase(authMode)
                ? "Doğrulama kodu: 111111"
                : "Doğrulama kodu e-posta adresine gönderildi.");
    }

    @PostMapping("/register/verify")
    @Transactional
    AuthResponse registerVerify(
            @Valid @RequestBody VerificationRequest verification,
            HttpServletRequest request,
            HttpServletResponse response) {
        String email = verification.email().trim().toLowerCase();
        PendingRegistration pending = pendingRegistrations.get(email);
        if (pending == null || pending.expiresAt().isBefore(Instant.now())) {
            pendingRegistrations.remove(email);
            throw new ResponseStatusException(HttpStatus.GONE, "Doğrulama süresi doldu. Yeniden deneyin.");
        }
        if (!pending.code().equals(verification.code().trim())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Doğrulama kodu hatalı.");
        }
        if (users.existsByUsername(pending.username())) {
            pendingRegistrations.remove(email);
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username is already taken");
        }

        AppUser user = new AppUser(pending.username(), passwordEncoder.encode(pending.password()));
        user.setDisplayName(pending.companyName());
        user.setCompanyName(pending.companyName());
        user.setCompanyAddress(pending.companyAddress());
        user.setEmail(pending.email());
        user.setEmailVerified(true);
        if (pending.companyLogoFilename() != null) {
            user.setCompanyLogo(pending.companyLogoFilename(), pending.companyLogoContentType());
        }
        users.save(user);
        pendingRegistrations.remove(email);
        addWelcomeGroupMessage(user);
        return authenticate(new LoginRequest(pending.username(), pending.password()), request, response);
    }

    private void addWelcomeGroupMessage(AppUser newUser) {
        AppUser assistant = users.findByUsername("mimo_asistan").orElseGet(() -> {
            AppUser systemUser = new AppUser("mimo_asistan", passwordEncoder.encode("SYSTEM_USER_NOT_FOR_LOGIN"));
            systemUser.setDisplayName("Mimo Asistan");
            systemUser.setCompanyName("Mimo");
            return users.save(systemUser);
        });

        Chat welcomeGroup = chats.findFirstByGroupChatTrueAndChatName("Mimo Topluluğu")
                .orElseGet(() -> {
                    List<AppUser> initialParticipants = new ArrayList<>(List.of(assistant, newUser));
                    initialParticipants.sort(java.util.Comparator.comparing(AppUser::getId));
                    Chat group = new Chat(
                            initialParticipants.get(0),
                            initialParticipants.get(1),
                            "Mimo Topluluğu",
                            initialParticipants,
                            assistant,
                            "GLOBAL");
                    return chats.save(group);
                });

        welcomeGroup.setGroupVisibility("GLOBAL");
        welcomeGroup.addParticipant(newUser);
        chats.save(welcomeGroup);

        chatMessages.save(new ChatMessage(
                welcomeGroup,
                assistant,
                "Aramıza hoş geldin, " + newUser.getCompanyName() + "!"));
    }

    @GetMapping("/company-logo/{username}")
    ResponseEntity<Resource> companyLogo(@org.springframework.web.bind.annotation.PathVariable String username) throws IOException {
        AppUser user = users.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (user.getCompanyLogoFilename() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Company logo not found");
        }
        Path path = mediaStorage.resolve(user.getCompanyLogoFilename());
        if (!Files.isRegularFile(path)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Company logo file not found");
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(user.getCompanyLogoContentType()))
                .cacheControl(CacheControl.noCache())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .body(new FileSystemResource(path));
    }

    @PostMapping("/login")
    AuthResponse login(@Valid @RequestBody LoginRequest credentials,
                       HttpServletRequest request,
                       HttpServletResponse response) {
        return authenticate(credentials, request, response);
    }

    private AuthResponse authenticate(LoginRequest credentials,
                                      HttpServletRequest request,
                                      HttpServletResponse response) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(credentials.username(), credentials.password()));
        } catch (BadCredentialsException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        request.getSession(true);
        request.changeSessionId();
        securityContextRepository.saveContext(context, request, response);
        return responseFor(authentication.getName());
    }

    @GetMapping("/me")
    AuthResponse me(Authentication authentication) {
        return responseFor(authentication.getName());
    }

    private AuthResponse responseFor(String username) {
        AppUser user = users.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        return new AuthResponse(
                user.getUsername(),
                user.getDisplayName(),
                user.getAvatarFilename() == null ? null : "/api/users/" + user.getUsername() + "/avatar",
                user.getCompanyName(),
                user.getCompanyAddress(),
                user.getCompanyLogoFilename() == null
                        ? null
                        : "/api/auth/company-logo/" + user.getUsername());
    }

    @PostMapping("/logout")
    void logout(HttpServletRequest request, HttpServletResponse response) {
        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        securityContextRepository.saveContext(SecurityContextHolder.createEmptyContext(), request, response);
    }

    record LoginRequest(
            @NotBlank @Pattern(regexp = "^[a-zA-Z0-9_]{3,30}$") String username,
            @NotBlank @Size(max = 72) String password) {
    }

    record VerificationRequest(
            @NotBlank @Size(max = 255) String email,
            @NotBlank @Pattern(regexp = "^\\d{6}$") String code) {
    }

    record VerificationStartResponse(boolean verificationRequired, String message) {
    }

    record PendingRegistration(
            String username,
            String password,
            String email,
            String companyName,
            String companyAddress,
            String companyLogoFilename,
            String companyLogoContentType,
            String code,
            Instant expiresAt) {
    }

    record AuthResponse(
            String username,
            String displayName,
            String avatarUrl,
            String companyName,
            String companyAddress,
            String companyLogoUrl) {
    }

    record CsrfResponse(String token) {
    }
}
