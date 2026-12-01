package tr.girgin.backend.trading.analysis.platform.domain.identity.core.service;

import java.security.SecureRandom;
import org.springframework.stereotype.Service;

@Service
class OneTimePasswordService {

    static final int DEFAULT_LENGTH = 24;

    // No characters that need quoting in a shell.
    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";

    private final SecureRandom random = new SecureRandom();

    String generate(int length) {
        StringBuilder password = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            password.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return password.toString();
    }
}
