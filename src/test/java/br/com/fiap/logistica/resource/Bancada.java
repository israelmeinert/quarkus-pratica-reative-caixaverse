package br.com.fiap.logistica.resource;

import br.com.fiap.logistica.model.Parada;
import br.com.fiap.logistica.model.Ponto;
import br.com.fiap.logistica.model.Rota;
import br.com.fiap.logistica.model.Status;
import br.com.fiap.logistica.model.Veiculo;
import br.com.fiap.logistica.observability.Requisicao;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.restassured.response.Response;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.*;
import org.jboss.logmanager.ExtLogRecord;
import org.junit.jupiter.api.*;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.*;

abstract class Bancada {
    @Inject EntityManager em;
    final List<String> registros = new CopyOnWriteArrayList<>();
    private final Logger logger = Logger.getLogger(Requisicao.class.getName());
    private final Handler coletor = new Handler() {
        public void publish(LogRecord r) {
            registros.add(r instanceof ExtLogRecord e ? e.getFormattedMessage() : r.getMessage());
        }
        public void flush() { }
        public void close() { }
    };

    @BeforeEach void observar() { logger.addHandler(coletor); }

    @AfterEach void limpar() {
        logger.removeHandler(coletor);
        QuarkusTransaction.requiringNew().run(() -> {
            Parada.deleteAll();
            Rota.deleteAll();
            Ponto.deleteAll();
            Veiculo.update("status = ?1", Status.DISPONIVEL);
        });
    }

    static String entrada(String endereco) {
        return "{\"nome\":\"Loja\",\"endereco\":\"" + endereco + "\",\"pesoKg\":12.50}";
    }

    static Response post(String path, String json) {
        var req = given().contentType("application/json");
        if (json != null) req.body(json);
        return req.post(path);
    }

    long contagem(String entidade) {
        return QuarkusTransaction.requiringNew().call(() ->
                em.createQuery("select count(e) from " + entidade + " e", Long.class).getSingleResult());
    }

    long inserir(String nome, String peso) {
        return inserir(nome, peso, -27.5979, -48.5495);
    }

    long inserir(String nome, String peso, double lat, double lon) {
        return QuarkusTransaction.requiringNew().call(() -> {
            var p = new Ponto();
            p.nome = nome;
            p.endereco = "DEMO_OK";
            p.pesoKg = new BigDecimal(peso);
            p.latitude = lat;
            p.longitude = lon;
            p.status = Status.DISPONIVEL;
            p.persist();
            return p.id;
        });
    }

    void thread(String etapa, boolean virtual, boolean loop) {
        var linhas = registros.stream().filter(s -> s.contains("etapa=" + etapa + " ")).toList();
        assertFalse(linhas.isEmpty(), () -> "Faltou etapa " + etapa + " em " + registros);
        assertTrue(linhas.stream().allMatch(s -> s.endsWith("virtual=" + virtual + " eventLoop=" + loop)),
                linhas::toString);
    }
}
