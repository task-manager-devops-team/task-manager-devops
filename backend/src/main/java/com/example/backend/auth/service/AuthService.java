package com.example.backend.auth.service;

import com.example.backend.auth.domain.PasswordResetToken;
import com.example.backend.auth.dto.AuthDtos.ForgotPasswordRequest;
import com.example.backend.auth.dto.AuthDtos.LoginRequest;
import com.example.backend.auth.dto.AuthDtos.LoginResponse;
import com.example.backend.auth.dto.AuthDtos.RegisterRequest;
import com.example.backend.auth.dto.AuthDtos.ResetPasswordRequest;
import com.example.backend.auth.repository.PasswordResetTokenRepository;
import com.example.backend.mail.MailService;
import com.example.backend.user.domain.Role;
import com.example.backend.user.domain.User;
import com.example.backend.user.repository.UserRepository;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private static final Duration RESET_VALIDITY = Duration.ofMinutes(30);

    private final UserRepository users;
    private final PasswordResetTokenRepository resetTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final MailService mail;
    private final String frontendUrl;
    private final SecureRandom random = new SecureRandom();

    public AuthService(UserRepository users, PasswordResetTokenRepository resetTokens,
            PasswordEncoder passwordEncoder, JwtService jwtService, MailService mail,
            @Value("${app.frontend-url:http://localhost:4200}") String frontendUrl) {
        this.users = users;
        this.resetTokens = resetTokens;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.mail = mail;
        this.frontendUrl = frontendUrl;
    }

    /** Le tout premier compte créé devient chef de projet ; les suivants sont membres. */
    @Transactional
    public void register(RegisterRequest request) {
        String email = normalize(request.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet email est déjà utilisé");
        }
        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(users.count() == 0 ? Role.CHEF_PROJET : Role.MEMBRE);
        users.save(user);
    }

    /** 401 si l'email ou le mot de passe est faux, 403 si le compte est désactivé. */
    public LoginResponse login(LoginRequest request) {
        User user = users.findByEmailIgnoreCase(normalize(request.email()))
                .filter(u -> u.getPasswordHash() != null)
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Email ou mot de passe incorrect"));
        if (!user.isActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Ce compte est désactivé");
        }
        return new LoginResponse(jwtService.createToken(user));
    }

    /**
     * Même réponse que l'email existe ou non (on ne révèle pas quels comptes existent).
     * Le lien part par mail (MailHog avec docker compose) ; sans serveur mail, il est écrit dans les logs.
     */
    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        users.findByEmailIgnoreCase(normalize(request.email())).ifPresent(user -> {
            PasswordResetToken token = new PasswordResetToken();
            byte[] bytes = new byte[32];
            random.nextBytes(bytes);
            token.setToken(HexFormat.of().formatHex(bytes));
            token.setUser(user);
            token.setExpiresAt(Instant.now().plus(RESET_VALIDITY));
            resetTokens.save(token);
            mail.send(user.getEmail(), "Taskflow : réinitialiser votre mot de passe",
                    "Bonjour " + user.getName() + ",\n\n"
                            + "Pour choisir un nouveau mot de passe, ouvrez ce lien (valable 30 minutes) :\n"
                            + frontendUrl + "/reset-password?token=" + token.getToken() + "\n\n"
                            + "Si vous n'êtes pas à l'origine de cette demande, ignorez ce mail.\n\n-- Taskflow");
        });
    }

    /** 400 si le jeton est inconnu ou expiré ; le jeton ne sert qu'une fois. */
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        PasswordResetToken token = resetTokens.findById(request.token())
                .filter(t -> t.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Lien invalide ou expiré"));
        User user = token.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        users.save(user);
        resetTokens.delete(token);
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
