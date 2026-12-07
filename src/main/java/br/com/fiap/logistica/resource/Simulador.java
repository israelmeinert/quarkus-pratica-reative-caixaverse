package br.com.fiap.logistica.resource;

import br.com.fiap.logistica.dto.RespostaGeo;
import io.smallrye.mutiny.Uni;
import io.vertx.core.Vertx;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.*;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Path("/sim/geocoder")
@Produces(MediaType.APPLICATION_JSON)
public class Simulador {
    @Inject Vertx vertx;

    private record Caso(int atrasoMs, int status, RespostaGeo corpo) { }
    private static final RespostaGeo CENTRO = new RespostaGeo(true, -27.5979, -48.5495);
    private static final RespostaGeo AUSENTE = new RespostaGeo(false, null, null);
    private static final List<RespostaGeo> LOCAIS = List.of(CENTRO,
            new RespostaGeo(true, -27.6007, -48.5198), new RespostaGeo(true, -27.6029, -48.4671));

    @GET
    public Uni<Response> buscar(@QueryParam("endereco") String endereco) {
        Caso caso = switch (endereco == null ? "" : endereco) {
            case "DEMO_OK" -> new Caso(300, 200, CENTRO);
            case "DEMO_SEM" -> new Caso(300, 200, AUSENTE);
            case "DEMO_LENTO" -> new Caso(2000, 200, CENTRO);
            case "DEMO_FALHA" -> new Caso(300, 503, null);
            default -> aleatorio();
        };
        return Uni.createFrom().emitter(emissor -> vertx.setTimer(caso.atrasoMs(),
                id -> emissor.complete(Response.status(caso.status()).entity(caso.corpo()).build())));
    }

    private Caso aleatorio() {
        var sorteio = ThreadLocalRandom.current();
        var local = sorteio.nextInt(5) == 0 ? AUSENTE : LOCAIS.get(sorteio.nextInt(LOCAIS.size()));
        return new Caso(sorteio.nextInt(200, 801), 200, local);
    }
}
