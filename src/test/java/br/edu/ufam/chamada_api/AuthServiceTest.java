package br.edu.ufam.chamada_api;

import br.edu.ufam.chamada_api.domain.TipoUsuario;
import br.edu.ufam.chamada_api.domain.Usuario;
import br.edu.ufam.chamada_api.dto.LoginRequestDTO;
import br.edu.ufam.chamada_api.dto.LoginResponseDTO;
import br.edu.ufam.chamada_api.exceptions.LimiteTentativasException;
import br.edu.ufam.chamada_api.exceptions.NaoAutenticadoException;
import br.edu.ufam.chamada_api.repository.UsuarioRepository;
import br.edu.ufam.chamada_api.service.AuthService;
import br.edu.ufam.chamada_api.service.TokenService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private TokenService tokenService;

    @InjectMocks
    private AuthService authService;

    private Usuario usuario;

    @BeforeEach
    void setUp() {
        usuario = new Usuario();
        usuario.setId(UUID.randomUUID());
        usuario.setNome("Maria");
        usuario.setEmail("maria@ufam.edu.br");
        usuario.setMatricula("1");
        usuario.setTipo(TipoUsuario.PROFESSOR);
        usuario.setSenhaHash("hash");
    }

    @Test
    @DisplayName("Login com credenciais corretas devolve token e usuário (e-mail normalizado)")
    void loginComSucesso() {
        when(usuarioRepository.findByEmail("maria@ufam.edu.br")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("senha12345", "hash")).thenReturn(true);
        when(tokenService.gerarToken(usuario)).thenReturn("token-jwt");

        LoginResponseDTO resposta =
                authService.login(new LoginRequestDTO("  Maria@UFAM.edu.br ", "senha12345"));

        assertEquals("token-jwt", resposta.token());
        assertEquals(TipoUsuario.PROFESSOR, resposta.usuario().tipo());
    }

    @Test
    @DisplayName("Senha errada é recusada")
    void senhaErrada() {
        when(usuarioRepository.findByEmail("maria@ufam.edu.br")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("errada123", "hash")).thenReturn(false);

        assertThrows(NaoAutenticadoException.class,
                () -> authService.login(new LoginRequestDTO("maria@ufam.edu.br", "errada123")));
        verifyNoInteractions(tokenService);
    }

    @Test
    @DisplayName("E-mail inexistente é recusado com a mesma mensagem")
    void emailInexistente() {
        when(usuarioRepository.findByEmail("x@ufam.edu.br")).thenReturn(Optional.empty());

        NaoAutenticadoException ex = assertThrows(NaoAutenticadoException.class,
                () -> authService.login(new LoginRequestDTO("x@ufam.edu.br", "qualquer123")));
        assertEquals("E-mail ou senha inválidos", ex.getMessage());
    }

    @Test
    @DisplayName("Usuário antigo, sem senha cadastrada, não consegue entrar")
    void usuarioSemSenha() {
        usuario.setSenhaHash(null);
        when(usuarioRepository.findByEmail("maria@ufam.edu.br")).thenReturn(Optional.of(usuario));

        assertThrows(NaoAutenticadoException.class,
                () -> authService.login(new LoginRequestDTO("maria@ufam.edu.br", "senha12345")));
        verifyNoInteractions(passwordEncoder, tokenService);
    }

    @Test
@DisplayName("Depois de 10 falhas o e-mail fica bloqueado, mesmo com a senha certa")
void bloqueioPorFalhas() {
    when(usuarioRepository.findByEmail("maria@ufam.edu.br")).thenReturn(Optional.of(usuario));
    when(passwordEncoder.matches("errada123", "hash")).thenReturn(false);

    for (int i = 0; i < 10; i++) {
        assertThrows(NaoAutenticadoException.class,
                () -> authService.login(new LoginRequestDTO("maria@ufam.edu.br", "errada123")));
    }

    assertThrows(LimiteTentativasException.class,
            () -> authService.login(new LoginRequestDTO("maria@ufam.edu.br", "senha12345")));
    verifyNoInteractions(tokenService);
}
}