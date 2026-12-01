package br.com.boleia.core.infrastructure.security;

import br.com.boleia.core.application.auth.PasswordHasher;
import io.quarkus.elytron.security.common.BcryptUtil;
import jakarta.enterprise.context.ApplicationScoped;
import org.wildfly.security.password.PasswordFactory;
import org.wildfly.security.password.WildFlyElytronPasswordProvider;
import org.wildfly.security.password.interfaces.BCryptPassword;
import org.wildfly.security.password.util.ModularCrypt;

import java.security.GeneralSecurityException;

/** bcrypt com custo 12 (cerca de 250 ms por verificação num núcleo atual). */
@ApplicationScoped
public class BcryptPasswordHasher implements PasswordHasher {

    private static final int COST = 12;
    private static final WildFlyElytronPasswordProvider PROVIDER = new WildFlyElytronPasswordProvider();

    // Hash de uma senha qualquer, só para gastar tempo quando o e-mail não existe.
    private volatile String dummyHash;

    @Override
    public String hash(String password) {
        return BcryptUtil.bcryptHash(password, COST);
    }

    @Override
    public boolean verify(String password, String hash) {
        try {
            PasswordFactory factory = PasswordFactory.getInstance(BCryptPassword.ALGORITHM_BCRYPT, PROVIDER);
            BCryptPassword stored = (BCryptPassword) factory.translate(ModularCrypt.decode(hash));
            return factory.verify(stored, password.toCharArray());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Hash de senha inválido no banco", e);
        }
    }

    @Override
    public void simulateVerify(String password) {
        String hash = dummyHash;
        if (hash == null) {
            hash = hash("senha-inexistente-para-tempo-constante");
            dummyHash = hash;
        }
        verify(password, hash);
    }
}
