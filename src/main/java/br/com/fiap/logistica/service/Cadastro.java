package br.com.fiap.logistica.service;

import br.com.fiap.logistica.dto.NovoPonto;
import br.com.fiap.logistica.dto.PontoDto;
import br.com.fiap.logistica.dto.RespostaGeo;
import br.com.fiap.logistica.model.Ponto;
import br.com.fiap.logistica.model.Status;
import br.com.fiap.logistica.observability.Requisicao;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class Cadastro {
    @Transactional
    public PontoDto salvarItem(Requisicao req, int indice, NovoPonto entrada, RespostaGeo geo) {
        req.jdbc("gravar", indice);
        var p = new Ponto();
        p.nome = entrada.nome();
        p.endereco = entrada.endereco();
        p.pesoKg = entrada.pesoKg();
        p.latitude = geo.latitude();
        p.longitude = geo.longitude();
        p.status = Status.DISPONIVEL;
        p.persist();
        return PontoDto.de(p);
    }
}
