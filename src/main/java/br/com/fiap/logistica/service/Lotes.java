package br.com.fiap.logistica.service;

import br.com.fiap.logistica.client.FalhaGeocoder;
import br.com.fiap.logistica.client.Geocoder;
import br.com.fiap.logistica.dto.ResumoLote;
import io.smallrye.mutiny.Multi;
import io.smallrye.mutiny.Uni;
import io.smallrye.mutiny.infrastructure.Infrastructure;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class Lotes {
    private final Geocoder geocoder;
    private final Cadastro cadastro;

    Lotes(Geocoder geocoder, Cadastro cadastro) {
        this.geocoder = geocoder;
        this.cadastro = cadastro;
    }

    public Uni<ResumoLote> processar(List<EntradaIndexada> entradas) {
        return Multi.createFrom().iterable(entradas)
                .onItem().transformToUni(this::processarItem).merge(4)
                .collect().asList().map(ResumoLote::resumir);
    }

    private Uni<ResumoLote.Item> processarItem(EntradaIndexada item) {
        var req = item.requisicao();
        return geocoder.buscarAsync(req, item.indice(), item.ponto().endereco())
                .chain(geo -> Uni.createFrom().item(() -> req.medirGravacao(
                                () -> cadastro.salvarItem(req, item.indice(), item.ponto(), geo)))
                        .runSubscriptionOn(Infrastructure.getDefaultWorkerPool()))
                .map(salvo -> new ResumoLote.Item(item.indice(), "CRIADO", salvo.id()))
                .onFailure(FalhaGeocoder.class).recoverWithItem(erro ->
                        new ResumoLote.Item(item.indice(), ((FalhaGeocoder) erro).tipo().name(), null));
    }
}
