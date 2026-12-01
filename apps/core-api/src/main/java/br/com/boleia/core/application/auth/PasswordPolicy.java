package br.com.boleia.core.application.auth;

import java.nio.charset.StandardCharsets;

/** Regras de senha do escritório. */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;
    /** O bcrypt ignora o que passa de 72 bytes: recusamos em vez de truncar em silêncio. */
    public static final int MAX_BYTES = 72;

    private PasswordPolicy() {
    }

    public static void validate(String password) {
        if (password == null || password.length() < MIN_LENGTH) {
            throw new InvalidPasswordException("A senha precisa ter ao menos " + MIN_LENGTH + " caracteres");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new InvalidPasswordException("A senha pode ter no máximo " + MAX_BYTES + " bytes");
        }
    }
}
