package br.com.fiap.logistica.service;

import br.com.fiap.logistica.client.ClienteGeo;
import br.com.fiap.logistica.client.Geocoder;
import br.com.fiap.logistica.dto.NovoPonto;
import br.com.fiap.logistica.dto.PontoDto;
import br.com.fiap.logistica.dto.RespostaGeo;
import br.com.fiap.logistica.dto.ResumoLote;
import br.com.fiap.logistica.model.Status;
import br.com.fiap.logistica.observability.Requisicao;
import io.smallrye.mutiny.Uni;
import io.smallrye.mutiny.subscription.UniEmitter;
import io.vertx.core.Context;
import jakarta.ws.rs.ServiceUnavailableException;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ConcorrenciaLoteTest {
    private static final RespostaGeo LOCAL = new RespostaGeo(true, -27.5979, -48.5495);
    private final BlockingQueue<Integer> iniciadas = new LinkedBlockingQueue<>();
    private final Map<Integer, UniEmitter<? super RespostaGeo>> buscas = new ConcurrentHashMap<>();
    private final Requisicao req = new Requisicao("http://127.0.0.1");
    private final Geocoder geocoder;

    ConcorrenciaLoteTest() {
        geocoder = new Geocoder(new ClienteGeo() {
            public RespostaGeo buscar(String base, String endereco) { throw new AssertionError("Cliente síncrono"); }
            public Uni<RespostaGeo> buscarAsync(String base, String endereco) {
                int indice = Integer.parseInt(endereco);
                return Uni.createFrom().emitter(e -> {
                    buscas.put(indice, e);
                    iniciadas.add(indice);
                });
            }
        });
    }

    private Uni<ResumoLote> lote(int quantidade) {
        Cadastro cadastro = new Cadastro() {
            @Override public PontoDto salvarItem(Requisicao req, int i, NovoPonto p, RespostaGeo geo) {
                assertFalse(Context.isOnEventLoopThread());
                return new PontoDto(i + 1L, p.nome(), p.endereco(), p.pesoKg(), geo.latitude(),
                        geo.longitude(), Status.DISPONIVEL);
            }
        };
        var entradas = IntStream.range(0, quantidade).mapToObj(i -> new EntradaIndexada(req, i,
                new NovoPonto("Loja", String.valueOf(i), BigDecimal.ONE))).toList();
        return new Lotes(geocoder, cadastro).processar(entradas);
    }

    private int proximaBusca() throws InterruptedException {
        var indice = iniciadas.poll(5, TimeUnit.SECONDS);
        assertNotNull(indice, "A próxima busca deve iniciar após uma vaga");
        return indice;
    }

    @Test void liberaForaDeOrdemComQuatroVagas() throws Exception {
        var resposta = lote(7).subscribeAsCompletionStage();
        assertEquals(Set.of(0,1,2,3), Set.of(proximaBusca(), proximaBusca(), proximaBusca(), proximaBusca()));
        assertEquals(4, req.buscasPendentes());
        assertTrue(iniciadas.isEmpty());
        buscas.get(3).complete(LOCAL);
        assertEquals(4, proximaBusca());
        buscas.get(1).fail(new ServiceUnavailableException());
        assertEquals(5, proximaBusca());
        buscas.get(5).complete(LOCAL);
        assertEquals(6, proximaBusca());
        for (int i : List.of(6,4,2,0)) buscas.get(i).complete(LOCAL);
        var resumo = resposta.get(5, TimeUnit.SECONDS);
        assertEquals(6, resumo.criados());
        assertEquals(List.of(0,1,2,3,4,5,6), resumo.itens().stream().map(ResumoLote.Item::indice).toList());
        assertEquals(List.of("CRIADO","GEOCODER_INDISPONIVEL","CRIADO","CRIADO","CRIADO","CRIADO","CRIADO"),
                resumo.itens().stream().map(ResumoLote.Item::resultado).toList());
        assertEquals(4, req.picoBuscas());
        assertEquals(0, req.buscasPendentes());
    }

    @Test void cancelarEncerraAsBuscasDoAdaptador() {
        var assinatura = lote(8).subscribe().with(r -> fail("Lote cancelado"));
        assertEquals(4, req.buscasPendentes());
        assinatura.cancel();
        assertEquals(4, buscas.size());
        assertEquals(0, req.buscasPendentes());
    }
}
