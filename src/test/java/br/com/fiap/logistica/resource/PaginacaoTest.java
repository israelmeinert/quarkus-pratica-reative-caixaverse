package br.com.fiap.logistica.resource;

import br.com.fiap.logistica.dto.PontoDto;
import br.com.fiap.logistica.model.Ponto;
import br.com.fiap.logistica.model.Status;
import br.com.fiap.logistica.observability.Requisicao;
import br.com.fiap.logistica.service.Disponiveis;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static io.restassured.RestAssured.get;
import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class PaginacaoTest extends Bancada {
    @Inject Disponiveis disponiveis;

    @ParameterizedTest
    @ValueSource(ints = {50, 51, 127})
    void percorrePaginasComLacunas(int quantidade) {
        var esperados = new ArrayList<Long>();
        QuarkusTransaction.requiringNew().run(() -> {
            for (int i = 0; i < quantidade + 2; i++) {
                var p = new Ponto();
                p.nome = "Loja " + i;
                p.endereco = "DEMO_OK";
                p.pesoKg = BigDecimal.ONE;
                p.latitude = -27.5979;
                p.longitude = -48.5495;
                p.status = i == 37 ? Status.EM_ROTA : Status.DISPONIVEL;
                p.persist();
                if (i == 20) p.delete();
                else if (p.status == Status.DISPONIVEL) esperados.add(p.id);
            }
        });
        var resposta = get("/pontos/disponiveis");
        resposta.then().statusCode(200).contentType("application/json");
        assertTrue(resposta.asString().startsWith("["));
        assertEquals(esperados, resposta.jsonPath().getList("id", Long.class));
        assertEquals(1, registros.stream().filter(s -> s.contains("etapa=teto ")).count());
        var tamanhos = registros.stream().filter(s -> s.contains(" linhas="))
                .map(s -> Integer.parseInt(s.substring(s.lastIndexOf('=') + 1))).toList();
        var paginas = new ArrayList<Integer>();
        for (int faltam = quantidade; faltam > 0; faltam -= 50) paginas.add(Math.min(50, faltam));
        paginas.add(0);
        assertEquals(paginas, tamanhos);
        thread("disponiveis", false, true);
        thread("teto", false, false);
        thread("ler", false, false);
    }

    @Test void cancelamentoETetoPorAssinatura() {
        long primeiro = inserir("Primeiro", "1");
        var fluxo = disponiveis.listar(new Requisicao("http://127.0.0.1"));
        var leitura = fluxo.onItem().invoke(p -> inserir("Depois do teto", "1"))
                .collect().asList().await().atMost(Duration.ofSeconds(5));
        assertEquals(List.of(primeiro), leitura.stream().map(PontoDto::id).toList());
        assertEquals(2, contagem("Ponto"));
        registros.clear();
        var um = fluxo.select().first(1).collect().asList().await().atMost(Duration.ofSeconds(5));
        assertEquals(1, um.size());
        assertEquals(1, registros.stream().filter(s -> s.contains("etapa=ler ")).count());
        assertTrue(registros.stream().anyMatch(s -> s.endsWith("linhas=2")));
    }
}
