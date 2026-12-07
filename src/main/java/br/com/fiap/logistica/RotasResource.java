package br.com.fiap.logistica;

import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;

@Path("/rotas")
@Produces(MediaType.APPLICATION_JSON)
public class RotasResource {
    @Inject ContextoHttp contexto;
    @Inject Planejamento planejamento;

    @POST
    public PlanoDto planejar() {
        return planejamento.reservarRotas(contexto.abrir("rotas"));
    }
}
