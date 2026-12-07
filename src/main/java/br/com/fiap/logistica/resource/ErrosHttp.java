package br.com.fiap.logistica.resource;

import br.com.fiap.logistica.client.FalhaGeocoder;
import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.core.*;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

public class ErrosHttp {
    record Erro(String codigo, String mensagem) { }

    @ServerExceptionMapper
    Response geo(FalhaGeocoder erro) {
        return resposta(erro.tipo().statusHttp(), erro.tipo().name(), "O geocoder retornou " + erro.tipo());
    }

    @ServerExceptionMapper
    Response entrada(BadRequestException erro) {
        return resposta(400, "ENTRADA_INVALIDA", erro.getMessage());
    }

    @ServerExceptionMapper
    Response tipo(MismatchedInputException erro) {
        return resposta(400, "ENTRADA_INVALIDA", "Confira o formato dos campos JSON.");
    }

    @ServerExceptionMapper
    Response sintaxe(JsonParseException erro) {
        return resposta(400, "ENTRADA_INVALIDA", "O corpo contém JSON malformado.");
    }

    @org.jboss.resteasy.reactive.server.ServerResponseFilter
    void completarErroDeLeitura(jakarta.ws.rs.container.ContainerResponseContext resposta) {
        if (resposta.getStatus() == 400 && !(resposta.getEntity() instanceof Erro)) {
            resposta.setEntity(new Erro("ENTRADA_INVALIDA", "Informe um corpo JSON válido."),
                    null, MediaType.APPLICATION_JSON_TYPE);
        }
    }

    @ServerExceptionMapper
    Response persistencia(jakarta.persistence.PersistenceException erro) {
        org.jboss.logging.Logger.getLogger(ErrosHttp.class).error("Falha na transação", erro);
        return resposta(500, "ERRO_INTERNO", "A transação falhou.");
    }

    private Response resposta(int status, String codigo, String mensagem) {
        return Response.status(status).type(MediaType.APPLICATION_JSON).entity(new Erro(codigo, mensagem)).build();
    }
}
