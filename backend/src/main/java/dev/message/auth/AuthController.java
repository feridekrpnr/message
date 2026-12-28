package dev.message.auth;

import dev.message.user.AppUser;
import dev.message.user.UserRepository;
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
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;

    public AuthController(
            UserRepository users,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            SecurityContextRepository securityContextRepository) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
    }

    @GetMapping("/csrf")
    CsrfResponse csrf(CsrfToken csrfToken) {
        return new CsrfResponse(csrfToken.getToken());
    }

    @PostMapping("/register")
    AuthResponse register(@Valid @RequestBody RegistrationRequest credentials,
                          HttpServletRequest request,
                          HttpServletResponse response) {
        if (users.existsByUsername(credentials.username())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username is already taken");
        }
        users.save(new AppUser(credentials.username(), passwordEncoder.encode(credentials.password())));
        return authenticate(new LoginRequest(credentials.username(), credentials.password()), request, response);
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
                user.getAvatarFilename() == null ? null : "/api/users/" + user.getUsername() + "/avatar");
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

    record RegistrationRequest(
            @NotBlank @Pattern(regexp = "^[a-zA-Z0-9_]{3,30}$") String username,
            @NotBlank @Size(min = 8, max = 72) String password) {
    }

    record LoginRequest(
            @NotBlank @Pattern(regexp = "^[a-zA-Z0-9_]{3,30}$") String username,
            @NotBlank @Size(max = 72) String password) {
    }

    record AuthResponse(String username, String displayName, String avatarUrl) {
    }

    record CsrfResponse(String token) {
    }
}
