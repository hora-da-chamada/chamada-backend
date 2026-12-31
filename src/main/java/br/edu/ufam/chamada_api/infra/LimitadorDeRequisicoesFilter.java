package br.edu.ufam.chamada_api.infra;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class LimitadorDeRequisicoesFilter extends OncePerRequestFilter {

    public record Regra(String metodo, String caminho, int maximo, long janelaMs) {}

    private static final class Janela {
        final long inicio;
        int contagem = 1;
        Janela(long inicio) { this.inicio = inicio; }
    }

    private final List<Regra> regras;
    private final Map<String, Janela> janelas = new ConcurrentHashMap<>();
    private final long maiorJanelaMs;

    public LimitadorDeRequisicoesFilter(List<Regra> regras) {
        this.regras = List.copyOf(regras);
        this.maiorJanelaMs = regras.stream().mapToLong(Regra::janelaMs).max().orElse(0);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        for (Regra r : regras) {
            if (r.metodo().equals(request.getMethod()) && r.caminho().equals(request.getRequestURI())) {
                String chave = r.metodo() + " " + r.caminho() + "|" + request.getRemoteAddr();
                if (!permitir(chave, r)) {
                    recusar(response);
                    return;
                }
                break;
            }
        }
        chain.doFilter(request, response);
    }

    private boolean permitir(String chave, Regra regra) {
        long agora = System.currentTimeMillis();
        boolean[] liberado = {true};
        janelas.compute(chave, (k, j) -> {
            if (j == null || agora - j.inicio >= regra.janelaMs()) return new Janela(agora);
            if (j.contagem >= regra.maximo()) { liberado[0] = false; return j; }
            j.contagem++;
            return j;
        });
        if (janelas.size() > 10_000) {
            janelas.values().removeIf(j -> agora - j.inicio >= maiorJanelaMs);
        }
        return liberado[0];
    }

    private static void recusar(HttpServletResponse res) throws IOException {
        res.setStatus(429);
        res.setContentType("application/json;charset=UTF-8");
        res.getWriter().write("{\"timestamp\":\"" + LocalDateTime.now()
                + "\",\"erro\":\"Muitas requisições. Aguarde um pouco e tente de novo.\",\"status\":429}");
    }
}