package br.com.fiap.logistica.resource;

import br.com.fiap.logistica.client.FalhaGeocoder;
import br.com.fiap.logistica.client.Geocoder;
import br.com.fiap.logistica.model.CentroDistribuicao;
import br.com.fiap.logistica.model.Status;
import br.com.fiap.logistica.model.Veiculo;
import br.com.fiap.logistica.observability.Requisicao;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.narayana.jta.QuarkusTransaction;
import jakarta.inject.Inject;
import java.net.ServerSocket;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static io.restassured.RestAssured.*;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class ContratoTest extends Bancada {
    @Inject Geocoder geocoder;

    @Test void seed() {
        QuarkusTransaction.requiringNew().run(() -> {
            assertEquals(1, CentroDistribuicao.count());
            CentroDistribuicao cd = CentroDistribuicao.findById(1L);
            assertEquals("CD Florianópolis", cd.nome);
            assertEquals(-27.5940, cd.latitude);
            assertEquals(-48.5540, cd.longitude);
            var carros = Veiculo.<Veiculo>list("order by id");
            assertEquals(List.of("FLN-01","FLN-02","FLN-03"), carros.stream().map(v -> v.identificacao).toList());
            assertEquals(List.of(50,80,120), carros.stream().map(v -> v.capacidadeKg.intValueExact()).toList());
            assertTrue(carros.stream().allMatch(v -> v.status == Status.DISPONIVEL));
        });
        assertEquals(0, contagem("Ponto"));
    }

    @Test void rejeitaCorpoCompletoAntesDoGeocoder() {
        String ok = entrada("DEMO_OK");
        for (String corpo : Arrays.asList(null, "null", "{", "{}", "[]", ok + " {}",
                ok.replace("Loja", " "), ok.replace("DEMO_OK", " "), ok.replace("12.50", "0"),
                ok.replace("12.50", "-1"), ok.replace("12.50", "1.001"), ok.replace("12.50", "100000000"))) {
            post("/pontos", corpo).then().statusCode(400).body("codigo", not(emptyOrNullString()));
        }
        for (String corpo : Arrays.asList(null,"null","{","{}","[]","[" + ok + ",null]",
                "[" + ok + ",{}]", "[" + ok + "," + ok.replace("12.50","0") + "]",
                "[" + String.join(",", Collections.nCopies(101, ok)) + "]")) {
            post("/pontos/lote", corpo).then().statusCode(400).body("codigo", not(emptyOrNullString()));
        }
        assertTrue(registros.stream().noneMatch(s -> s.contains("etapa=geocoder ")));
        assertEquals(0, contagem("Ponto"));
    }

    @Test void cadastro() {
        var resposta = post("/pontos", entrada("DEMO_OK"));
        resposta.then().statusCode(201).body("id", greaterThan(0), "nome", equalTo("Loja"),
                "endereco", equalTo("DEMO_OK"), "pesoKg", equalTo(12.5f),
                "latitude", equalTo(-27.5979f), "longitude", equalTo(-48.5495f), "status", equalTo("DISPONIVEL"));
        assertEquals(1, contagem("Ponto"));
        thread("cadastro", true, false);
        thread("geocoder", true, false);
        thread("gravar", true, false);
    }

    @ParameterizedTest
    @CsvSource({"DEMO_SEM,422,SEM_RESULTADO","DEMO_LENTO,504,TIMEOUT","DEMO_FALHA,502,GEOCODER_INDISPONIVEL"})
    void falhasReais(String endereco, int status, String codigo) {
        post("/pontos", entrada(endereco)).then().statusCode(status).body("codigo", equalTo(codigo));
        assertEquals(0, contagem("Ponto"));
    }

    @Test void transporteIndisponivel() throws Exception {
        int porta;
        try (var socket = new ServerSocket(0)) { porta = socket.getLocalPort(); }
        var req = new Requisicao("http://127.0.0.1:" + porta);
        var falha = assertThrows(FalhaGeocoder.class, () -> geocoder.buscar(req, 0, "DEMO_OK"));
        assertEquals(FalhaGeocoder.Tipo.GEOCODER_INDISPONIVEL, falha.tipo());
        assertEquals(0, contagem("Ponto"));
    }

    @Test void loteComFalhasIsoladas() {
        String corpo = "[" + String.join(",", List.of("DEMO_OK","DEMO_FALHA","DEMO_OK","DEMO_SEM","DEMO_LENTO")
                .stream().map(Bancada::entrada).toList()) + "]";
        post("/pontos/lote", corpo).then().statusCode(200).header("X-Pico-Geocoder", "4")
                .body("total", equalTo(5), "criados", equalTo(2), "itens.indice", contains(0,1,2,3,4),
                        "itens.resultado", contains("CRIADO","GEOCODER_INDISPONIVEL","CRIADO","SEM_RESULTADO","TIMEOUT"),
                        "itens[0].pontoId", greaterThan(0), "itens[1]", not(hasKey("pontoId")));
        assertEquals(2, contagem("Ponto"));
        thread("lote", false, true);
        thread("gravar", false, false);
    }

    @Test void consultaFiltraEOrdena() {
        get("/pontos/disponiveis").then().statusCode(200).body("", hasSize(0));
        long a = inserir("A", "121");
        inserir("B", "5");
        long c = inserir("C", "122");
        given().post("/rotas").then().statusCode(200);
        get("/pontos/disponiveis").then().statusCode(200).contentType("application/json")
                .body("id", contains((int)a,(int)c), "status", everyItem(equalTo("DISPONIVEL")));
        thread("disponiveis", false, false);
        thread("ler", false, false);
    }

    @Test void falhaDeGravacaoReverte() {
        QuarkusTransaction.requiringNew().run(() -> em.createNativeQuery(
                "alter table Ponto add constraint teste_peso check (pesoKg <> 12.50)").executeUpdate());
        try {
            post("/pontos", entrada("DEMO_OK")).then().statusCode(500);
            post("/pontos/lote", "[" + entrada("DEMO_OK") + "]").then().statusCode(500);
            assertEquals(0, contagem("Ponto"));
        } finally {
            QuarkusTransaction.requiringNew().run(() -> em.createNativeQuery(
                    "alter table Ponto drop constraint teste_peso").executeUpdate());
        }
    }
}
