package br.com.fiap.logistica.dto;

import java.math.BigDecimal;
import java.util.List;

public record PlanoDto(List<RotaDto> rotas) {
    public record RotaDto(long rotaId, long veiculoId, long origemCdId, long destinoCdId,
                          BigDecimal pesoTotalKg, List<ParadaDto> paradas) { }
    public record ParadaDto(int ordem, long pontoId) { }
}
