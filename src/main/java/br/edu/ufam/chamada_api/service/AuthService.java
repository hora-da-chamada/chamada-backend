package br.edu.ufam.chamada_api.service;

import br.edu.ufam.chamada_api.domain.Usuario;
import br.edu.ufam.chamada_api.dto.LoginRequestDTO;
import br.edu.ufam.chamada_api.dto.LoginResponseDTO;
import br.edu.ufam.chamada_api.dto.UsuarioResponseDTO;
import br.edu.ufam.chamada_api.exceptions.NaoAutenticadoException;
import br.edu.ufam.chamada_api.repository.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import br.edu.ufam.chamada_api.exceptions.LimiteTentativasException;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import java.util.UUID;

@Service
public class AuthService {

    private static final String CREDENCIAIS_INVALIDAS = "E-mail ou senha inválidos";

    private final UsuarioRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    public AuthService(UsuarioRepository repository,
                       PasswordEncoder passwordEncoder,
                       TokenService tokenService) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

   private static final int MAX_FALHAS = 10;
private static final long JANELA_MS = 15 * 60_000L;

private record Falhas(long inicio, int total) {}
private final Map<String, Falhas> falhasPorEmail = new ConcurrentHashMap<>();

@Transactional(readOnly = true)
public LoginResponseDTO login(LoginRequestDTO dto) {
    String email = dto.email().trim().toLowerCase();
    verificarBloqueio(email);

    Optional<Usuario> encontrado = repository.findByEmail(email)
            .filter(u -> u.getSenhaHash() != null)
            .filter(u -> passwordEncoder.matches(dto.senha(), u.getSenhaHash()));

    if (encontrado.isEmpty()) {
        registrarFalha(email);
        throw new NaoAutenticadoException(CREDENCIAIS_INVALIDAS);
    }

    falhasPorEmail.remove(email);
    Usuario usuario = encontrado.get();
    return new LoginResponseDTO(
            tokenService.gerarToken(usuario),
            UsuarioResponseDTO.fromEntity(usuario));
}

private void verificarBloqueio(String email) {
    Falhas f = falhasPorEmail.get(email);
    if (f == null) return;
    if (System.currentTimeMillis() - f.inicio() >= JANELA_MS) {
        falhasPorEmail.remove(email, f);
    } else if (f.total() >= MAX_FALHAS) {
        throw new LimiteTentativasException("Muitas tentativas de login. Aguarde alguns minutos.");
    }
}

private void registrarFalha(String email) {
    long agora = System.currentTimeMillis();
    falhasPorEmail.merge(email, new Falhas(agora, 1),
            (atual, nova) -> agora - atual.inicio() >= JANELA_MS
                    ? nova : new Falhas(atual.inicio(), atual.total() + 1));
    if (falhasPorEmail.size() > 10_000) {
        falhasPorEmail.values().removeIf(f -> agora - f.inicio() >= JANELA_MS);
    }
}
    @Transactional(readOnly = true)
    public UsuarioResponseDTO buscarPorId(UUID id) {
        return repository.findById(id)
                .map(UsuarioResponseDTO::fromEntity)
                .orElseThrow(() -> new NaoAutenticadoException("Usuário não encontrado"));
    }
}