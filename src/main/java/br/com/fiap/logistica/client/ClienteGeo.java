package br.com.fiap.logistica.client;

import br.com.fiap.logistica.dto.RespostaGeo;
import io.smallrye.mutiny.Uni;
import io.quarkus.rest.client.reactive.Url;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

@Path("/sim/geocoder")
@Produces(MediaType.APPLICATION_JSON)
@RegisterRestClient(configKey = "geo", baseUri = "http://127.0.0.1")
public interface ClienteGeo {
    @GET
    RespostaGeo buscar(@Url String base, @QueryParam("endereco") String endereco);

    @GET
    Uni<RespostaGeo> buscarAsync(@Url String base, @QueryParam("endereco") String endereco);
}
