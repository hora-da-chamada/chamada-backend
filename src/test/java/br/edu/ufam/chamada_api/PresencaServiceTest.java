package br.edu.ufam.chamada_api;

import br.edu.ufam.chamada_api.domain.Presenca;
import br.edu.ufam.chamada_api.domain.SessaoChamada;
import br.edu.ufam.chamada_api.domain.TipoUsuario;
import br.edu.ufam.chamada_api.domain.Usuario;
import br.edu.ufam.chamada_api.exceptions.AcessoNegadoException;
import br.edu.ufam.chamada_api.exceptions.LimiteTentativasException;
import br.edu.ufam.chamada_api.repository.PresencaRepository;
import br.edu.ufam.chamada_api.repository.SessaoChamadaRepository;
import br.edu.ufam.chamada_api.repository.UsuarioRepository;
import br.edu.ufam.chamada_api.service.PresencaService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PresencaServiceTest {

    @Mock
    private PresencaRepository presencaRepository;

    @Mock
    private SessaoChamadaRepository sessaoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private PresencaService service;

    private SessaoChamada sessao;
    private Usuario aluno;

    @BeforeEach
    void setUp() {
        sessao = new SessaoChamada();
        sessao.setId(UUID.randomUUID());
        sessao.setAtiva(true);
        sessao.setCodigoAcesso("4821");

        aluno = new Usuario();
        aluno.setId(UUID.randomUUID());
        aluno.setNome("João");
        aluno.setTipo(TipoUsuario.ALUNO);

        when(sessaoRepository.findById(sessao.getId())).thenReturn(Optional.of(sessao));
        when(usuarioRepository.findById(aluno.getId())).thenReturn(Optional.of(aluno));
        when(presencaRepository.existsBySessaoIdAndAlunoId(sessao.getId(), aluno.getId())).thenReturn(false);
    }

    @Test
    @DisplayName("Código correto registra a presença")
    void codigoCorreto() {
        when(presencaRepository.save(any(Presenca.class))).thenAnswer(i -> i.getArgument(0));

        assertNotNull(service.registrarPresenca(sessao.getId(), aluno.getId(), "4821"));
        verify(presencaRepository).save(any(Presenca.class));
    }

    @Test
    @DisplayName("Código errado é recusado e nada é salvo")
    void codigoErrado() {
        assertThrows(AcessoNegadoException.class,
                () -> service.registrarPresenca(sessao.getId(), aluno.getId(), "0000"));
        verify(presencaRepository, never()).save(any(Presenca.class));
    }

    @Test
    @DisplayName("Depois de 5 erros o aluno é bloqueado, mesmo com o código certo")
    void limiteDeTentativas() {
        for (int i = 0; i < 5; i++) {
            assertThrows(AcessoNegadoException.class,
                    () -> service.registrarPresenca(sessao.getId(), aluno.getId(), "0000"));
        }

        assertThrows(LimiteTentativasException.class,
                () -> service.registrarPresenca(sessao.getId(), aluno.getId(), "4821"));
        verify(presencaRepository, never()).save(any(Presenca.class));
    }
}