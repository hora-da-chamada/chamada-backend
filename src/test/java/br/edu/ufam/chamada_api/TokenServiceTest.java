package br.edu.ufam.chamada_api;

import br.edu.ufam.chamada_api.domain.TipoUsuario;
import br.edu.ufam.chamada_api.domain.Usuario;
import br.edu.ufam.chamada_api.service.TokenService;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TokenServiceTest {

    private static SecretKey chave(String segredo) {
        return new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    private static final SecretKey CHAVE = chave("0123456789abcdef0123456789abcdef");

    private static JwtEncoder encoder() {
        return new NimbusJwtEncoder(new ImmutableSecret<>(CHAVE));
    }

    private static JwtDecoder decoder(SecretKey chave) {
        return NimbusJwtDecoder.withSecretKey(chave).macAlgorithm(MacAlgorithm.HS256).build();
    }

    private static Usuario professor() {
        Usuario u = new Usuario();
        u.setId(UUID.randomUUID());
        u.setTipo(TipoUsuario.PROFESSOR);
        return u;
    }

    @Test
    @DisplayName("Token carrega o id do usuário no sub e o tipo na claim")
    void tokenValido() {
        Usuario u = professor();
        String token = new TokenService(encoder(), 60).gerarToken(u);

        Jwt jwt = decoder(CHAVE).decode(token);

        assertEquals(u.getId().toString(), jwt.getSubject());
        assertEquals("PROFESSOR", jwt.getClaimAsString("tipo"));
    }

    @Test
@DisplayName("Token expirado é recusado")
void tokenExpirado() {
    Instant agora = Instant.now();
    JwtClaimsSet claims = JwtClaimsSet.builder()
            .subject(UUID.randomUUID().toString())
            .issuedAt(agora.minus(2, ChronoUnit.HOURS))
            .expiresAt(agora.minus(1, ChronoUnit.HOURS))
            .build();
    JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
    String token = encoder().encode(JwtEncoderParameters.from(header, claims)).getTokenValue();

    assertThrows(JwtException.class, () -> decoder(CHAVE).decode(token));
}
    @Test
    @DisplayName("Token assinado com outra chave é recusado")
    void assinaturaInvalida() {
        String token = new TokenService(encoder(), 60).gerarToken(professor());
        SecretKey outra = chave("ffffffffffffffffffffffffffffffff");

        assertThrows(JwtException.class, () -> decoder(outra).decode(token));
    }
}