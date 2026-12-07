package br.com.fiap.logistica.resource;

import br.com.fiap.logistica.observability.Requisicao;
import io.vertx.ext.web.RoutingContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.Optional;
import org.eclipse.microprofile.config.inject.ConfigProperty;

@ApplicationScoped
public class ContextoHttp {
    @Inject RoutingContext http;
    @ConfigProperty(name = "aula.geocoder.url") Optional<String> url;

    io.vertx.core.http.HttpServerResponse resposta() { return http.response(); }

    Requisicao abrir(String etapa) {
        int porta = http.request().localAddress().port();
        var req = new Requisicao(url.orElse("http://127.0.0.1:" + porta));
        http.response().putHeader("X-Requisicao", req.id());
        req.registrar(etapa, -1);
        return req;
    }
}
