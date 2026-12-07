package br.com.fiap.logistica.resource;

import br.com.fiap.logistica.dto.PlanoDto;
import br.com.fiap.logistica.model.Parada;
import br.com.fiap.logistica.model.Ponto;
import br.com.fiap.logistica.model.Rota;
import br.com.fiap.logistica.model.Status;
import br.com.fiap.logistica.model.Veiculo;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.net.URI;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class PlanejamentoTest extends Bancada {
    @TestHTTPResource("/rotas") URI url;
    @Inject ObjectMapper json;

    @Test void capacidadeExataESobrepeso() {
        long exato = inserir("Exato", "50.00");
        long pesado = inserir("Pesado", "120.01");
        given().post("/rotas").then().statusCode(200).body("rotas", hasSize(1),
                "rotas[0].pesoTotalKg", equalTo(50.0f), "rotas[0].paradas.pontoId", contains((int)exato));
        given().post("/rotas").then().statusCode(200).body("rotas", empty());
        QuarkusTransaction.requiringNew().run(() -> {
            assertEquals(Status.DISPONIVEL, Ponto.<Ponto>findById(pesado).status);
            assertEquals(2, Veiculo.count("status", Status.DISPONIVEL));
        });
        thread("rotas", false, false);
        thread("planejar", false, false);
    }

    @Test void nenhumCarroLivre() {
        inserir("A", "1");
        QuarkusTransaction.requiringNew().run(() -> Veiculo.update("status = ?1", Status.EM_ROTA));
        given().post("/rotas").then().statusCode(200).body("rotas", empty());
        assertEquals(0, contagem("Rota"));
        assertEquals(0, contagem("Parada"));
    }

    @Test void distanciaParteDaUltimaParada() {
        // O ponto a oeste fica mais perto do CD que o extremo leste, mas mais longe da primeira parada.
        long oeste = inserir("Oeste", "1", -27.594, -48.584);
        long leste = inserir("Leste", "1", -27.594, -48.514);
        long primeiro = inserir("Primeiro", "1", -27.594, -48.534);
        given().post("/rotas").then().statusCode(200).body("rotas[0].paradas.pontoId",
                contains((int)primeiro,(int)leste,(int)oeste));
    }

    @Test void reservasConcorrentes() throws Exception {
        long a = inserir("A", "30");
        long b = inserir("B", "25");
        long c = inserir("C", "10");
        var barreira = new CyclicBarrier(2);
        // Cada cliente mantém seu próprio pool de conexões.
        try (var primeiro = HttpClient.newHttpClient(); var segundo = HttpClient.newHttpClient();
             var executor = Executors.newFixedThreadPool(2)) {
            var f1 = executor.submit(() -> planejar(primeiro, barreira));
            var f2 = executor.submit(() -> planejar(segundo, barreira));
            var p1 = f1.get(15, TimeUnit.SECONDS);
            var p2 = f2.get(15, TimeUnit.SECONDS);
            assertTrue(p1.rotas().isEmpty() || p2.rotas().isEmpty());
            var rotas = new ArrayList<>(p1.rotas());
            rotas.addAll(p2.rotas());
            assertEquals(List.of(1L, 2L), rotas.stream().map(PlanoDto.RotaDto::veiculoId).toList());
            assertTrue(rotas.stream().allMatch(r -> r.origemCdId() == 1 && r.destinoCdId() == 1));
            assertEquals(List.of(new PlanoDto.ParadaDto(1,a), new PlanoDto.ParadaDto(2,c)), rotas.get(0).paradas());
            assertEquals(List.of(new PlanoDto.ParadaDto(1,b)), rotas.get(1).paradas());
            assertEquals(List.of(40,25), rotas.stream().map(r -> r.pesoTotalKg().intValueExact()).toList());
        }
        QuarkusTransaction.requiringNew().run(() -> {
            assertEquals(2, Rota.count());
            assertEquals(3, Parada.count());
            assertEquals(3, Ponto.count("status", Status.EM_ROTA));
            assertEquals(2, Veiculo.count("status", Status.EM_ROTA));
            assertEquals(Status.DISPONIVEL, Veiculo.<Veiculo>findById(3L).status);
            assertEquals(3L, em.createQuery("select count(distinct p.ponto.id) from Parada p", Long.class).getSingleResult());
            assertEquals(2L, em.createQuery("select count(distinct r.veiculo.id) from Rota r", Long.class).getSingleResult());
        });
    }

    private PlanoDto planejar(HttpClient cliente, CyclicBarrier barreira) throws Exception {
        var req = HttpRequest.newBuilder(url).POST(HttpRequest.BodyPublishers.noBody()).build();
        barreira.await(10, TimeUnit.SECONDS);
        var resposta = cliente.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resposta.statusCode(), resposta.body());
        return json.readValue(resposta.body(), PlanoDto.class);
    }

    @Test void falhaNaSegundaParadaReverteTudo() {
        inserir("A", "10");
        inserir("B", "10");
        QuarkusTransaction.requiringNew().run(() -> em.createNativeQuery(
                "alter table Parada add constraint teste_ordem check (ordem < 2)").executeUpdate());
        try {
            given().post("/rotas").then().statusCode(500);
            assertEquals(0, contagem("Rota"));
            assertEquals(0, contagem("Parada"));
            QuarkusTransaction.requiringNew().run(() -> {
                assertEquals(3, Veiculo.count("status", Status.DISPONIVEL));
                assertEquals(2, Ponto.count("status", Status.DISPONIVEL));
            });
        } finally {
            QuarkusTransaction.requiringNew().run(() -> em.createNativeQuery(
                    "alter table Parada drop constraint teste_ordem").executeUpdate());
        }
    }
}
