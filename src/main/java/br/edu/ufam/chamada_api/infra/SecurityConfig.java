package br.edu.ufam.chamada_api.infra;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import java.util.Arrays;
import java.util.List;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;



@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecretKey jwtSecretKey(@Value("${app.jwt.secret}") String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException(
                    "JWT_SECRET precisa ter pelo menos 32 caracteres (use um valor aleatório longo)");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSecretKey));
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey jwtSecretKey) {
        return NimbusJwtDecoder.withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("tipo");
        authorities.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }
    
    @Bean
public CorsConfigurationSource corsConfigurationSource(
        @Value("${CORS_ORIGINS:${app.cors.allowed-origins:}}") String allowedOrigins) {
    CorsConfiguration config = new CorsConfiguration();

    List<String> origins = Arrays.stream(allowedOrigins.split(","))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .toList();

    if (origins.isEmpty()) {
        config.setAllowedOriginPatterns(List.of("http://localhost:*", "http://127.0.0.1:*"));
    } else {
        config.setAllowedOriginPatterns(origins);
    }

    config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
    config.setAllowCredentials(true);

    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", config);
    return source;
}   
    @Bean
public SecurityFilterChain securityFilterChain(HttpSecurity http,
        JwtDecoder jwtDecoder,
        JwtAuthenticationConverter converter,
        @Value("${app.limites.login-por-minuto:30}") int loginPorMinuto,
        @Value("${app.limites.cadastro-por-hora:60}") int cadastroPorHora,
        @Value("${app.limites.cadastro-professor-por-hora:20}") int cadastroProfessorPorHora,
        @Value("${app.limites.presenca-por-minuto:120}") int presencaPorMinuto) throws Exception {

    var limitador = new LimitadorDeRequisicoesFilter(List.of(
            new LimitadorDeRequisicoesFilter.Regra("POST", "/auth/login", loginPorMinuto, 60_000L),
            new LimitadorDeRequisicoesFilter.Regra("POST", "/usuarios", cadastroPorHora, 3_600_000L),
            new LimitadorDeRequisicoesFilter.Regra("POST", "/usuarios/professores", cadastroProfessorPorHora, 3_600_000L),
            new LimitadorDeRequisicoesFilter.Regra("POST", "/presencas", presencaPorMinuto, 60_000L)));

        AuthenticationEntryPoint naoAutenticado = (req, res, ex) ->
                escrever(res, HttpServletResponse.SC_UNAUTHORIZED,
                        "Não autenticado ou token inválido/expirado");

        AccessDeniedHandler semPermissao = (req, res, ex) ->
                escrever(res, HttpServletResponse.SC_FORBIDDEN,
                        "Você não tem permissão para esta ação");

        http
            .csrf(AbstractHttpConfigurer::disable)
            .cors(Customizer.withDefaults())
            .addFilterBefore(limitador, UsernamePasswordAuthenticationFilter.class)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(a -> a
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers("/error").permitAll()
               .requestMatchers(HttpMethod.POST, "/auth/login", "/usuarios").permitAll()
                .requestMatchers("/error").permitAll()
                .requestMatchers(HttpMethod.POST, "/auth/login", "/usuarios").permitAll()
                .requestMatchers(HttpMethod.POST, "/sessoes").hasRole("PROFESSOR")
                .requestMatchers(HttpMethod.PUT, "/sessoes/*/encerrar").hasRole("PROFESSOR")
                .requestMatchers(HttpMethod.GET, "/sessoes/*/presencas").hasRole("PROFESSOR")
                .requestMatchers(HttpMethod.POST, "/presencas").hasRole("ALUNO")
                .requestMatchers(HttpMethod.GET, "/sessoes/minhas").hasRole("PROFESSOR")
                .requestMatchers(HttpMethod.GET, "/sessoes/historico").hasRole("PROFESSOR")
                .requestMatchers(HttpMethod.POST, "/usuarios/professores").hasRole("PROFESSOR")
                .anyRequest().authenticated())
            .exceptionHandling(e -> e
                .authenticationEntryPoint(naoAutenticado)
                .accessDeniedHandler(semPermissao))
            .oauth2ResourceServer(o -> o
                .authenticationEntryPoint(naoAutenticado)
                .accessDeniedHandler(semPermissao)
                .jwt(j -> j.decoder(jwtDecoder).jwtAuthenticationConverter(converter)));
        return http.build();
    }

    private static void escrever(HttpServletResponse res, int status, String mensagem) throws IOException {
        res.setStatus(status);
        res.setContentType("application/json;charset=UTF-8");
        res.getWriter().write("{\"timestamp\":\"" + LocalDateTime.now() + "\",\"erro\":\""
                + mensagem + "\",\"status\":" + status + "}");
    }
}