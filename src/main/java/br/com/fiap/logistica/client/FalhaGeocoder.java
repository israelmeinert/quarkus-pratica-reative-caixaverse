package br.com.fiap.logistica.client;

import br.com.fiap.logistica.dto.RespostaGeo;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.concurrent.TimeoutException;

public class FalhaGeocoder extends RuntimeException {
    public enum Tipo {
        SEM_RESULTADO(422), TIMEOUT(504), GEOCODER_INDISPONIVEL(502);
        private final int http;
        Tipo(int http) { this.http = http; }
        public int statusHttp() { return http; }
    }

    private final Tipo tipo;
    FalhaGeocoder(Tipo tipo, Throwable causa) {
        super(tipo.name(), causa);
        this.tipo = tipo;
    }

    public Tipo tipo() { return tipo; }

    static RespostaGeo exigirCoordenadas(RespostaGeo geo) {
        if (!geo.encontrado()) throw new FalhaGeocoder(Tipo.SEM_RESULTADO, null);
        if (geo.latitude() == null || geo.longitude() == null) {
            throw new FalhaGeocoder(Tipo.GEOCODER_INDISPONIVEL, null);
        }
        return geo;
    }

    static Throwable normalizar(Throwable erro) {
        boolean transporte = false;
        for (Throwable causa = erro; causa != null; causa = causa.getCause()) {
            if (causa instanceof TimeoutException || causa instanceof SocketTimeoutException
                    || causa instanceof io.netty.handler.timeout.ReadTimeoutException) {
                return new FalhaGeocoder(Tipo.TIMEOUT, erro);
            }
            transporte |= causa instanceof ProcessingException || causa instanceof WebApplicationException
                    || causa instanceof IOException || causa instanceof io.vertx.core.http.HttpClosedException;
        }
        return transporte ? new FalhaGeocoder(Tipo.GEOCODER_INDISPONIVEL, erro) : erro;
    }
}
