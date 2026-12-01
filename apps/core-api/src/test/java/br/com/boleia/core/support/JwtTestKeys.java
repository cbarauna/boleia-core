package br.com.boleia.core.support;

import org.eclipse.microprofile.config.spi.ConfigSource;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.Map;
import java.util.Set;

/**
 * Fonte de configuração só dos testes (registrada em src/test/resources/META-INF/services).
 * Gera um par RSA novo a cada execução, no mesmo formato das variáveis JWT_PRIVATE_KEY e
 * JWT_PUBLIC_KEY de produção: base64 em uma linha, sem cabeçalho PEM. Assim nenhuma chave
 * privada vai para o repositório, e os testes também validam esse formato.
 */
public class JwtTestKeys implements ConfigSource {

    // Estático: o Quarkus pode criar mais de uma instância da fonte; o par precisa ser o mesmo.
    private static final Map<String, String> KEYS = generate();

    private static Map<String, String> generate() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair pair = generator.generateKeyPair();
            Base64.Encoder base64 = Base64.getEncoder();
            return Map.of(
                    "smallrye.jwt.sign.key", base64.encodeToString(pair.getPrivate().getEncoded()),
                    "mp.jwt.verify.publickey", base64.encodeToString(pair.getPublic().getEncoded()));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public Set<String> getPropertyNames() {
        return KEYS.keySet();
    }

    @Override
    public String getValue(String propertyName) {
        return KEYS.get(propertyName);
    }

    @Override
    public String getName() {
        return "jwt-test-keys";
    }

    @Override
    public int getOrdinal() {
        // Acima do application.properties (250), abaixo das variáveis de ambiente (300).
        return 275;
    }
}
