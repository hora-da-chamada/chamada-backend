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

    @Transactional(readOnly = true)
    public LoginResponseDTO login(LoginRequestDTO dto) {
        String email = dto.email().trim().toLowerCase();

        Usuario usuario = repository.findByEmail(email)
                .filter(u -> u.getSenhaHash() != null)
                .filter(u -> passwordEncoder.matches(dto.senha(), u.getSenhaHash()))
                .orElseThrow(() -> new NaoAutenticadoException(CREDENCIAIS_INVALIDAS));

        return new LoginResponseDTO(
                tokenService.gerarToken(usuario),
                UsuarioResponseDTO.fromEntity(usuario));
    }

    @Transactional(readOnly = true)
    public UsuarioResponseDTO buscarPorId(UUID id) {
        return repository.findById(id)
                .map(UsuarioResponseDTO::fromEntity)
                .orElseThrow(() -> new NaoAutenticadoException("Usuário não encontrado"));
    }
}