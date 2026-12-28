package br.edu.ufam.chamada_api;

import br.edu.ufam.chamada_api.domain.SessaoChamada;
import br.edu.ufam.chamada_api.domain.TipoUsuario;
import br.edu.ufam.chamada_api.domain.Usuario;
import br.edu.ufam.chamada_api.dto.SessaoAbertaResponseDTO;
import br.edu.ufam.chamada_api.dto.SessaoChamadaResponseDTO;
import br.edu.ufam.chamada_api.exceptions.AcessoNegadoException;
import br.edu.ufam.chamada_api.exceptions.RecursoNaoEncontradoException;
import br.edu.ufam.chamada_api.exceptions.RegraDeNegocioException;
import br.edu.ufam.chamada_api.repository.PresencaRepository;
import br.edu.ufam.chamada_api.repository.SessaoChamadaRepository;
import br.edu.ufam.chamada_api.repository.UsuarioRepository;
import br.edu.ufam.chamada_api.service.SessaoChamadaService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SessaoChamadaServiceTest {

    @Mock
    private SessaoChamadaRepository sessaoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PresencaRepository presencaRepository;

    @InjectMocks
    private SessaoChamadaService service;

    private Usuario professor;
    private SessaoChamada sessao;

    @BeforeEach
    void setUp() {
        professor = new Usuario();
        professor.setId(UUID.randomUUID());
        professor.setNome("Maria");
        professor.setTipo(TipoUsuario.PROFESSOR);

        sessao = new SessaoChamada();
        sessao.setId(UUID.randomUUID());
        sessao.setProfessor(professor);
        sessao.setNomeDisciplina("Cálculo");
        sessao.setAtiva(true);
    }

    @Test
    @DisplayName("O professor dono encerra a sessão")
    void encerraSessao() {
        when(sessaoRepository.findById(sessao.getId())).thenReturn(Optional.of(sessao));
        when(sessaoRepository.save(any(SessaoChamada.class))).thenAnswer(i -> i.getArgument(0));

        SessaoChamadaResponseDTO resposta = service.encerrarSessao(sessao.getId(), professor.getId());

        assertFalse(resposta.ativa());
        assertFalse(sessao.isAtiva());
    }

    @Test
    @DisplayName("Outro professor não pode encerrar a sessão")
    void outroProfessorNaoEncerra() {
        when(sessaoRepository.findById(sessao.getId())).thenReturn(Optional.of(sessao));

        assertThrows(AcessoNegadoException.class,
                () -> service.encerrarSessao(sessao.getId(), UUID.randomUUID()));
        assertTrue(sessao.isAtiva());
    }

    @Test
    @DisplayName("Sessão já encerrada não pode ser encerrada de novo")
    void jaEncerrada() {
        sessao.setAtiva(false);
        when(sessaoRepository.findById(sessao.getId())).thenReturn(Optional.of(sessao));

        assertThrows(RegraDeNegocioException.class,
                () -> service.encerrarSessao(sessao.getId(), professor.getId()));
    }

    @Test
    @DisplayName("Sessão inexistente dá recurso não encontrado")
    void inexistente() {
        UUID id = UUID.randomUUID();
        when(sessaoRepository.findById(id)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class,
                () -> service.encerrarSessao(id, professor.getId()));
    }

    @Test
    @DisplayName("Outro professor não vê os presentes e o banco de presenças nem é consultado")
    void outroProfessorNaoListaPresencas() {
        when(sessaoRepository.findById(sessao.getId())).thenReturn(Optional.of(sessao));

        assertThrows(AcessoNegadoException.class,
                () -> service.listarPresencas(sessao.getId(), UUID.randomUUID(), Pageable.unpaged()));
        verifyNoInteractions(presencaRepository);
    }

    @Test
@DisplayName("Professor lista as próprias sessões ativas e recebe o PIN")
void listaSessoesDoProfessor() {
    sessao.setCodigoAcesso("4821");
    Pageable pagina = PageRequest.of(0, 20);
    when(sessaoRepository.findByProfessorIdAndAtivaTrue(professor.getId(), pagina))
            .thenReturn(new PageImpl<>(java.util.List.of(sessao), pagina, 1));

    Page<SessaoAbertaResponseDTO> resultado =
            service.listarSessoesDoProfessor(professor.getId(), pagina);

    assertEquals(1, resultado.getTotalElements());
    assertEquals("4821", resultado.getContent().get(0).codigoAcesso());
}
@Test
@DisplayName("Histórico devolve as sessões encerradas do professor")
void historico() {
    sessao.setAtiva(false);
    Pageable pagina = PageRequest.of(0, 20);
    when(sessaoRepository.findByProfessorIdAndAtivaFalse(professor.getId(), pagina))
            .thenReturn(new PageImpl<>(java.util.List.of(sessao), pagina, 1));

    Page<SessaoChamadaResponseDTO> r = service.listarHistorico(professor.getId(), pagina);

    assertEquals(1, r.getTotalElements());
    assertFalse(r.getContent().get(0).ativa());
}
}