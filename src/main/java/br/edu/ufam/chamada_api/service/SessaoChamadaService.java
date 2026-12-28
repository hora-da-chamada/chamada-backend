package br.edu.ufam.chamada_api.service;

import br.edu.ufam.chamada_api.domain.SessaoChamada;
import br.edu.ufam.chamada_api.domain.TipoUsuario;
import br.edu.ufam.chamada_api.domain.Usuario;
import br.edu.ufam.chamada_api.dto.PresencaResponseDTO;
import br.edu.ufam.chamada_api.dto.SessaoAbertaResponseDTO;
import br.edu.ufam.chamada_api.dto.SessaoChamadaResponseDTO;
import br.edu.ufam.chamada_api.exceptions.AcessoNegadoException;
import br.edu.ufam.chamada_api.exceptions.RecursoNaoEncontradoException;
import br.edu.ufam.chamada_api.exceptions.RegraDeNegocioException;
import br.edu.ufam.chamada_api.repository.PresencaRepository;
import br.edu.ufam.chamada_api.repository.SessaoChamadaRepository;
import br.edu.ufam.chamada_api.repository.UsuarioRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class SessaoChamadaService {

    private static final SecureRandom RANDOM = new SecureRandom(); // NOVO

    private final SessaoChamadaRepository sessaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final PresencaRepository presencaRepository;

    public SessaoChamadaService(SessaoChamadaRepository sessaoRepository,
                                UsuarioRepository usuarioRepository,
                                PresencaRepository presencaRepository) {
        this.sessaoRepository = sessaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.presencaRepository = presencaRepository;
    }

    @Transactional
    public SessaoAbertaResponseDTO abrirSessao(UUID professorId, String nomeDisciplina) { // NOVO: tipo de retorno
        Usuario professor = usuarioRepository.findById(professorId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado"));

        if (professor.getTipo() != TipoUsuario.PROFESSOR) {
            throw new AcessoNegadoException("Apenas professores podem abrir sessões de chamada");
        }

        SessaoChamada sessao = new SessaoChamada();
        sessao.setProfessor(professor);
        sessao.setNomeDisciplina(nomeDisciplina.trim());
        sessao.setDataHoraInicio(LocalDateTime.now());
        sessao.setAtiva(true);
        sessao.setCodigoAcesso(String.format("%04d", RANDOM.nextInt(10_000))); // NOVO

        return SessaoAbertaResponseDTO.fromEntity(sessaoRepository.save(sessao)); // NOVO
    }

    @Transactional(readOnly = true)
public Page<SessaoAbertaResponseDTO> listarSessoesDoProfessor(UUID professorId, Pageable pageable) {
    return sessaoRepository.findByProfessorIdAndAtivaTrue(professorId, pageable)
            .map(SessaoAbertaResponseDTO::fromEntity);
}

@Transactional(readOnly = true)
public Page<SessaoChamadaResponseDTO> listarSessoesAtivas(Pageable pageable) {
    return sessaoRepository.findByAtivaTrue(pageable)
            .map(SessaoChamadaResponseDTO::fromEntity);
}


    @Transactional
    public SessaoChamadaResponseDTO encerrarSessao(UUID sessaoId, UUID professorId) {
        SessaoChamada sessao = buscarSessaoDoProfessor(sessaoId, professorId);

        if (!sessao.isAtiva()) {
            throw new RegraDeNegocioException("Esta sessão de chamada já foi encerrada");
        }

        sessao.setAtiva(false);
        return SessaoChamadaResponseDTO.fromEntity(sessaoRepository.save(sessao));
    }

    @Transactional(readOnly = true)
    public Page<PresencaResponseDTO> listarPresencas(UUID sessaoId, UUID professorId, Pageable pageable) {
        buscarSessaoDoProfessor(sessaoId, professorId);

        return presencaRepository.findBySessaoId(sessaoId, pageable)
                .map(PresencaResponseDTO::fromEntity);
    }

    private SessaoChamada buscarSessaoDoProfessor(UUID sessaoId, UUID professorId) {
        SessaoChamada sessao = sessaoRepository.findById(sessaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Sessão não encontrada"));

        if (sessao.getProfessor() == null || !sessao.getProfessor().getId().equals(professorId)) {
            throw new AcessoNegadoException("Esta sessão pertence a outro professor");
        }
        return sessao;
    }

    @Transactional(readOnly = true)
public Page<SessaoChamadaResponseDTO> listarHistorico(UUID professorId, Pageable pageable) {
    return sessaoRepository.findByProfessorIdAndAtivaFalse(professorId, pageable)
            .map(SessaoChamadaResponseDTO::fromEntity);
}
}