package br.com.fiap.logistica.observability;

import io.vertx.core.Context;
import java.util.UUID;
import java.util.concurrent.atomic.*;
import java.util.function.Supplier;
import org.jboss.logging.Logger;

/** Medidas independentes para cada chamada HTTP de negócio. */
public final class Requisicao {
    private static final Logger LOG = Logger.getLogger(Requisicao.class);
    private final String id = UUID.randomUUID().toString();
    private final String baseGeo;
    private final AtomicInteger pendentes = new AtomicInteger();
    private final AtomicInteger pico = new AtomicInteger();
    private final LongAdder tempoGeo = new LongAdder();
    private final LongAdder tempoBanco = new LongAdder();

    public Requisicao(String baseGeo) {
        this.baseGeo = baseGeo;
    }

    public String id() { return id; }
    public String baseGeo() { return baseGeo; }

    public void registrar(String etapa, int indice) {
        var thread = Thread.currentThread();
        LOG.infof("req=%s etapa=%s indice=%d thread=%s virtual=%s eventLoop=%s",
                id, etapa, indice, thread.getName(), thread.isVirtual(), Context.isOnEventLoopThread());
    }

    public void jdbc(String etapa, int indice) {
        registrar(etapa, indice);
        if (Context.isOnEventLoopThread()) {
            throw new IllegalStateException("Acesso JDBC no event loop: " + etapa);
        }
    }

    public void pagina(long ultimo, long teto, int linhas) {
        LOG.infof("req=%s pagina ultimo=%d teto=%d linhas=%d", id, ultimo, teto, linhas);
    }

    public long iniciarBusca(int indice) {
        registrar("geocoder", indice);
        pico.accumulateAndGet(pendentes.incrementAndGet(), Math::max);
        return System.nanoTime();
    }

    public void terminarBusca(long inicio) {
        tempoGeo.add(System.nanoTime() - inicio);
        pendentes.decrementAndGet();
    }

    public <T> T medirGravacao(Supplier<T> transacao) {
        long inicio = System.nanoTime();
        try {
            return transacao.get();
        } finally {
            tempoBanco.add(System.nanoTime() - inicio);
        }
    }

    public int buscasPendentes() { return pendentes.get(); }
    public int picoBuscas() { return pico.get(); }

    public void publicar(io.vertx.core.http.HttpServerResponse resposta) {
        resposta.putHeader("X-Pico-Geocoder", String.valueOf(picoBuscas()));
        resposta.putHeader("X-Geo-Ms", String.valueOf(tempoGeo.sum() / 1_000_000));
        resposta.putHeader("X-Gravacao-Ms", String.valueOf(tempoBanco.sum() / 1_000_000));
    }
}
