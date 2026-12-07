package br.com.fiap.logistica.resource;

import br.com.fiap.logistica.client.Geocoder;
import br.com.fiap.logistica.dto.NovoPonto;
import br.com.fiap.logistica.dto.PontoDto;
import br.com.fiap.logistica.dto.ResumoLote;
import br.com.fiap.logistica.service.Cadastro;
import br.com.fiap.logistica.service.Disponiveis;
import br.com.fiap.logistica.service.Lotes;
import br.com.fiap.logistica.service.Validacao;
import io.smallrye.common.annotation.RunOnVirtualThread;
import io.smallrye.mutiny.Multi;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.*;
import java.util.List;

@Path("/pontos")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class PontosResource {
    @Inject ContextoHttp contexto;
    @Inject Validacao validacao;
    @Inject Geocoder geocoder;
    @Inject Cadastro cadastro;
    @Inject Lotes lotes;
    @Inject Disponiveis leitura;

    @POST
    @RunOnVirtualThread
    public Response criar(NovoPonto entrada) {
        var req = contexto.abrir("cadastro");
        validacao.ponto(entrada);
        var geo = geocoder.buscar(req, -1, entrada.endereco());
        var salvo = cadastro.salvarItem(req, -1, entrada, geo);
        return Response.status(201).entity(salvo).build();
    }

    @POST @Path("/lote")
    public Uni<ResumoLote> lote(List<NovoPonto> entradas) {
        var req = contexto.abrir("lote");
        var itens = validacao.lote(req, entradas);
        var resposta = contexto.resposta();
        return lotes.processar(itens).invoke(() -> req.publicar(resposta));
    }

    @GET @Path("/disponiveis")
    @Produces(MediaType.APPLICATION_JSON)
    public Multi<PontoDto> disponiveis() {
        return leitura.listar(contexto.abrir("disponiveis"));
    }
}
