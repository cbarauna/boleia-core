package br.com.boleia.core.application.auth;

public interface PasswordHasher {

    String hash(String password);

    boolean verify(String password, String hash);

    /**
     * Gasta o mesmo tempo de uma verificação real. Usado quando o e-mail não existe,
     * para o tempo de resposta não revelar quais e-mails têm conta.
     */
    void simulateVerify(String password);
}
