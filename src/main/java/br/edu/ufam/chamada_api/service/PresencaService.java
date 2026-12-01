package br.edu.ufam.chamada_api.service;

import br.edu.ufam.chamada_api.domain.Presenca;
import br.edu.ufam.chamada_api.domain.SessaoChamada;
import br.edu.ufam.chamada_api.domain.TipoUsuario;
import br.edu.ufam.chamada_api.domain.Usuario;
import br.edu.ufam.chamada_api.dto.PresencaResponseDTO;
import br.edu.ufam.chamada_api.exceptions.AcessoNegadoException;
import br.edu.ufam.chamada_api.exceptions.ConflitoException;
import br.edu.ufam.chamada_api.exceptions.LimiteTentativasException;
import br.edu.ufam.chamada_api.exceptions.RecursoNaoEncontradoException;
import br.edu.ufam.chamada_api.exceptions.RegraDeNegocioException;
import br.edu.ufam.chamada_api.repository.PresencaRepository;
import br.edu.ufam.chamada_api.repository.SessaoChamadaRepository;
import br.edu.ufam.chamada_api.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class PresencaService {

    static final int MAX_TENTATIVAS = 5;

    private final PresencaRepository presencaRepository;
    private final SessaoChamadaRepository sessaoRepository;
    private final UsuarioRepository usuarioRepository;

    // erros por "sessao:aluno". Fica só na memória: zera ao reiniciar e não vale entre instâncias.
    private final Map<String, Integer> falhas = new ConcurrentHashMap<>();

    public PresencaService(PresencaRepository presencaRepository,
                           SessaoChamadaRepository sessaoRepository,
                           UsuarioRepository usuarioRepository) {
        this.presencaRepository = presencaRepository;
        this.sessaoRepository = sessaoRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @Transactional
    public PresencaResponseDTO registrarPresenca(UUID sessaoId, UUID alunoId, String codigoAcesso) {
        SessaoChamada sessao = sessaoRepository.findById(sessaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Sessão não encontrada"));

        if (!sessao.isAtiva()) {
            throw new RegraDeNegocioException("Esta sessão de chamada já foi encerrada");
        }

        if (sessao.getCodigoAcesso() == null) {
            throw new RegraDeNegocioException("Esta sessão não tem código de acesso. Peça ao professor para abrir outra");
        }

        Usuario aluno = usuarioRepository.findById(alunoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno não encontrado"));

        if (aluno.getTipo() != TipoUsuario.ALUNO) {
            throw new AcessoNegadoException("Apenas alunos podem registrar presença");
        }

        if (presencaRepository.existsBySessaoIdAndAlunoId(sessaoId, alunoId)) {
            throw new ConflitoException("Presença já registrada para este aluno nesta sessão");
        }

        validarCodigo(sessao, alunoId, codigoAcesso);

        Presenca presenca = new Presenca();
        presenca.setSessao(sessao);
        presenca.setAluno(aluno);
        presenca.setDataHoraRegistro(LocalDateTime.now());

        return PresencaResponseDTO.fromEntity(presencaRepository.save(presenca));
    }

    private void validarCodigo(SessaoChamada sessao, UUID alunoId, String informado) {
        String chave = sessao.getId() + ":" + alunoId;

        if (falhas.getOrDefault(chave, 0) >= MAX_TENTATIVAS) {
            throw new LimiteTentativasException("Muitas tentativas com código incorreto nesta sessão");
        }

        boolean confere = MessageDigest.isEqual(
                informado.getBytes(StandardCharsets.UTF_8),
                sessao.getCodigoAcesso().getBytes(StandardCharsets.UTF_8));

        if (!confere) {
            falhas.merge(chave, 1, Integer::sum);
            throw new AcessoNegadoException("Código de acesso incorreto");
        }

        falhas.remove(chave);
    }
}