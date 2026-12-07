package br.com.fiap.logistica.service;

import br.com.fiap.logistica.dto.PlanoDto;
import br.com.fiap.logistica.model.CentroDistribuicao;
import br.com.fiap.logistica.model.Parada;
import br.com.fiap.logistica.model.Ponto;
import br.com.fiap.logistica.model.Rota;
import br.com.fiap.logistica.model.Status;
import br.com.fiap.logistica.model.Veiculo;
import br.com.fiap.logistica.observability.Requisicao;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.util.*;

@ApplicationScoped
public class Planejamento {
    @Transactional
    public PlanoDto reservarRotas(Requisicao req) {
        req.jdbc("planejar", -1);
        CentroDistribuicao cd = CentroDistribuicao.findById(1L, LockModeType.PESSIMISTIC_WRITE);
        var carros = Veiculo.<Veiculo>list("status = ?1 order by id", Status.DISPONIVEL);
        var candidatos = new ArrayList<>(Ponto.<Ponto>list("status", Status.DISPONIVEL));
        var rotas = new ArrayList<PlanoDto.RotaDto>();
        for (var carro : carros) {
            var selecionados = selecionar(carro.capacidadeKg, cd, candidatos);
            if (!selecionados.isEmpty()) rotas.add(reservar(cd, carro, selecionados));
        }
        return new PlanoDto(rotas);
    }

    private List<Ponto> selecionar(BigDecimal saldo, CentroDistribuicao cd, List<Ponto> candidatos) {
        var paradas = new ArrayList<Ponto>();
        double latitude = cd.latitude;
        double longitude = cd.longitude;
        while (!candidatos.isEmpty()) {
            Ponto melhor = null;
            double menorDistancia = Double.POSITIVE_INFINITY;
            for (var p : candidatos) {
                if (p.pesoKg.compareTo(saldo) > 0) continue;
                double km = distanciaKm(latitude, longitude, p);
                if (melhor == null || km < menorDistancia || (km == menorDistancia && p.id < melhor.id)) {
                    melhor = p;
                    menorDistancia = km;
                }
            }
            if (melhor == null) break;
            paradas.add(melhor);
            candidatos.remove(melhor);
            saldo = saldo.subtract(melhor.pesoKg);
            latitude = melhor.latitude;
            longitude = melhor.longitude;
        }
        return paradas;
    }

    private double distanciaKm(double latitude, double longitude, Ponto destino) {
        double dLat = Math.toRadians(destino.latitude - latitude);
        double dLon = Math.toRadians(destino.longitude - longitude);
        double a = Math.pow(Math.sin(dLat / 2), 2) + Math.cos(Math.toRadians(latitude))
                * Math.cos(Math.toRadians(destino.latitude)) * Math.pow(Math.sin(dLon / 2), 2);
        return 6371 * 2 * Math.asin(Math.sqrt(Math.min(1, a)));
    }

    private PlanoDto.RotaDto reservar(CentroDistribuicao cd, Veiculo carro, List<Ponto> pontos) {
        var rota = new Rota();
        rota.cd = cd;
        rota.veiculo = carro;
        rota.pesoTotalKg = pontos.stream().map(p -> p.pesoKg).reduce(BigDecimal.ZERO, BigDecimal::add);
        rota.persist();
        carro.status = Status.EM_ROTA;
        var paradas = new ArrayList<PlanoDto.ParadaDto>();
        for (var ponto : pontos) {
            ponto.status = Status.EM_ROTA;
            var parada = new Parada();
            parada.rota = rota;
            parada.ponto = ponto;
            parada.ordem = paradas.size() + 1;
            parada.persist();
            paradas.add(new PlanoDto.ParadaDto(parada.ordem, ponto.id));
        }
        return new PlanoDto.RotaDto(rota.id, carro.id, cd.id, cd.id, rota.pesoTotalKg, paradas);
    }
}
