package br.com.fiap.logistica.service;

import br.com.fiap.logistica.dto.PontoDto;
import br.com.fiap.logistica.observability.Requisicao;
import io.smallrye.mutiny.Multi;
import io.smallrye.mutiny.Uni;
import io.smallrye.mutiny.infrastructure.Infrastructure;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class Disponiveis {
    private final Consulta consulta;
    Disponiveis(Consulta consulta) { this.consulta = consulta; }

    private static class Cursor {
        long ultimo;
        final long teto;
        Cursor(long teto) { this.teto = teto; }
    }

    public Multi<PontoDto> listar(Requisicao req) {
        return Uni.createFrom().item(() -> consulta.teto(req))
                .runSubscriptionOn(Infrastructure.getDefaultWorkerPool())
                .onItem().transformToMulti(teto -> Multi.createBy().repeating()
                        .uni(() -> new Cursor(teto), cursor -> proximaPagina(req, cursor))
                        .until(List::isEmpty)
                        .onItem().<PontoDto>disjoint());
    }

    private Uni<List<PontoDto>> proximaPagina(Requisicao req, Cursor cursor) {
        return Uni.createFrom().item(() -> consulta.pagina(req, cursor.ultimo, cursor.teto))
                .runSubscriptionOn(Infrastructure.getDefaultWorkerPool())
                .invoke(pagina -> {
                    if (!pagina.isEmpty()) cursor.ultimo = pagina.getLast().id();
                });
    }
}
