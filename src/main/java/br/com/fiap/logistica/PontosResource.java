package br.com.fiap.logistica;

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
    @Inject Consulta consulta;

    @POST
    public Response criar(NovoPonto entrada) {
        var req = contexto.abrir("cadastro");
        validacao.ponto(entrada);
        var geo = geocoder.buscar(req, -1, entrada.endereco());
        var salvo = cadastro.salvarItem(req, -1, entrada, geo);
        return Response.status(201).entity(salvo).build();
    }

    @POST @Path("/lote")
    public ResumoLote lote(List<NovoPonto> entradas) {
        var req = contexto.abrir("lote");
        var itens = validacao.lote(req, entradas);
        var resumo = lotes.processar(itens);
        req.publicar(contexto.resposta());
        return resumo;
    }

    @GET @Path("/disponiveis")
    public List<PontoDto> disponiveis() {
        return consulta.disponiveis(contexto.abrir("disponiveis"));
    }
}
