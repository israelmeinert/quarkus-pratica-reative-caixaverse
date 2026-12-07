package br.com.fiap.logistica.dto;

import br.com.fiap.logistica.model.Ponto;
import br.com.fiap.logistica.model.Status;
import java.math.BigDecimal;

public record PontoDto(long id, String nome, String endereco, BigDecimal pesoKg,
                       double latitude, double longitude, Status status) {
    public static PontoDto de(Ponto p) {
        return new PontoDto(p.id, p.nome, p.endereco, p.pesoKg, p.latitude, p.longitude, p.status);
    }
}
