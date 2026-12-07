package br.com.fiap.logistica.resource;

import br.com.fiap.logistica.dto.PlanoDto;
import br.com.fiap.logistica.service.Planejamento;
import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;

@Path("/rotas")
@Produces(MediaType.APPLICATION_JSON)
public class RotasResource {
    @Inject ContextoHttp contexto;
    @Inject Planejamento planejamento;

    @POST
    @RunOnVirtualThread
    public PlanoDto planejar() {
        return planejamento.reservarRotas(contexto.abrir("rotas"));
    }
}
