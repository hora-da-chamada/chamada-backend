package br.edu.ufam.chamada_api;
import br.edu.ufam.chamada_api.domain.TipoUsuario;
import br.edu.ufam.chamada_api.domain.Usuario;
import br.edu.ufam.chamada_api.dto.UsuarioRegistroDTO;
import br.edu.ufam.chamada_api.dto.UsuarioResponseDTO;
import br.edu.ufam.chamada_api.repository.UsuarioRepository;
import br.edu.ufam.chamada_api.service.UsuarioService;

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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UsuarioService usuarioService;

    @Test
    @DisplayName("Deve cadastrar um novo usuário com sucesso")
    void deveCadastrarUsuarioComSucesso() {
        UsuarioRegistroDTO dto = new UsuarioRegistroDTO("João Silva", "joao@ufam.edu.br", "20231234", "senha12345");

        when(usuarioRepository.findByMatricula("20231234")).thenReturn(Optional.empty());
        when(usuarioRepository.findByEmail("joao@ufam.edu.br")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("senha12345")).thenReturn("hash-bcrypt");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario u = invocation.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });

        UsuarioResponseDTO response = usuarioService.cadastrar(dto);

        assertNotNull(response);
        assertEquals("João Silva", response.nome());
        assertEquals("joao@ufam.edu.br", response.email());
        assertEquals(TipoUsuario.ALUNO, response.tipo());
        verify(usuarioRepository, times(1)).save(any(Usuario.class));
    }

    @Test
    @DisplayName("Não deve cadastrar usuário com matrícula já existente")
    void deveNegarCadastroMatriculaDuplicada() {
        UsuarioRegistroDTO dto = new UsuarioRegistroDTO("João Silva", "joao@ufam.edu.br", "20231234", "senha12345");
        when(usuarioRepository.findByMatricula("20231234")).thenReturn(Optional.of(new Usuario()));

        Exception exception = assertThrows(RuntimeException.class, () -> {
            usuarioService.cadastrar(dto);
        });

        assertEquals("Já existe um usuário com esta matrícula", exception.getMessage());
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
@DisplayName("Cadastro de professor cria usuário do tipo PROFESSOR")
void cadastraProfessor() {
    UsuarioRegistroDTO dto = new UsuarioRegistroDTO("Maria", "maria@ufam.edu.br", "999", "senha12345");
    when(usuarioRepository.findByMatricula("999")).thenReturn(Optional.empty());
    when(usuarioRepository.findByEmail("maria@ufam.edu.br")).thenReturn(Optional.empty());
    when(passwordEncoder.encode("senha12345")).thenReturn("hash");
    when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> {
        Usuario u = i.getArgument(0);
        u.setId(UUID.randomUUID());
        return u;
    });

    assertEquals(TipoUsuario.PROFESSOR, usuarioService.cadastrarProfessor(dto).tipo());
}
}