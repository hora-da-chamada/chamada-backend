package br.edu.ufam.chamada_api;

import br.edu.ufam.chamada_api.infra.LimitadorDeRequisicoesFilter;
import br.edu.ufam.chamada_api.infra.LimitadorDeRequisicoesFilter.Regra;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LimitadorDeRequisicoesFilterTest {

    private final LimitadorDeRequisicoesFilter filtro = new LimitadorDeRequisicoesFilter(
            List.of(new Regra("POST", "/auth/login", 3, 60_000L)));

    private int chamar(String ip, String metodo, String caminho) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest(metodo, caminho);
        req.setRemoteAddr(ip);
        MockHttpServletResponse res = new MockHttpServletResponse();
        filtro.doFilter(req, res, new MockFilterChain());
        return res.getStatus();
    }

    @Test
    @DisplayName("Depois do limite, o mesmo IP recebe 429; outro IP e outra rota seguem livres")
    void bloqueiaDepoisDoLimite() throws Exception {
        for (int i = 0; i < 3; i++) assertEquals(200, chamar("1.1.1.1", "POST", "/auth/login"));

        assertEquals(429, chamar("1.1.1.1", "POST", "/auth/login"));
        assertEquals(200, chamar("2.2.2.2", "POST", "/auth/login"));
        assertEquals(200, chamar("1.1.1.1", "GET", "/auth/me"));
    }
}