package br.com.fiap.logistica.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.Comparator;
import java.util.List;

public record ResumoLote(int total, long criados, List<Item> itens) {
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Item(int indice, String resultado, Long pontoId) { }

    public static ResumoLote resumir(List<Item> resultados) {
        var itens = resultados.stream().sorted(Comparator.comparingInt(Item::indice)).toList();
        return new ResumoLote(itens.size(), itens.stream().filter(i -> i.pontoId() != null).count(), itens);
    }
}
