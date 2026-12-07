package br.com.fiap.logistica.service;

import br.com.fiap.logistica.client.FalhaGeocoder;
import br.com.fiap.logistica.client.Geocoder;
import br.com.fiap.logistica.dto.ResumoLote;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class Lotes {
    private final Geocoder geocoder;
    private final Cadastro cadastro;

    Lotes(Geocoder geocoder, Cadastro cadastro) {
        this.geocoder = geocoder;
        this.cadastro = cadastro;
    }

    public ResumoLote processar(List<EntradaIndexada> entradas) {
        var itens = new ArrayList<ResumoLote.Item>();
        for (var item : entradas) {
            var req = item.requisicao();
            try {
                var geo = geocoder.buscar(req, item.indice(), item.ponto().endereco());
                var salvo = req.medirGravacao(() -> cadastro.salvarItem(req, item.indice(), item.ponto(), geo));
                itens.add(new ResumoLote.Item(item.indice(), "CRIADO", salvo.id()));
            } catch (FalhaGeocoder falha) {
                itens.add(new ResumoLote.Item(item.indice(), falha.tipo().name(), null));
            }
        }
        return ResumoLote.resumir(itens);
    }
}
