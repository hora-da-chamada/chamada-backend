package br.edu.ufam.chamada_api.infra;

import br.edu.ufam.chamada_api.repository.SessaoChamadaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.EnableScheduling;
import java.time.LocalDateTime;

@Component
public class EncerramentoAutomatico {

    private static final Logger log = LoggerFactory.getLogger(EncerramentoAutomatico.class);

    private final SessaoChamadaRepository repository;
    private final long horas;

    public EncerramentoAutomatico(SessaoChamadaRepository repository,
                                  @Value("${app.sessao.duracao-maxima-horas:6}") long horas) {
        this.repository = repository;
        this.horas = horas;
    }

    @Scheduled(fixedDelay = 600_000)
    @Transactional
    public void encerrarVencidas() {
        int n = repository.encerrarIniciadasAntesDe(LocalDateTime.now().minusHours(horas));
        if (n > 0) log.info("{} chamada(s) encerrada(s) automaticamente por tempo", n);
    }
}