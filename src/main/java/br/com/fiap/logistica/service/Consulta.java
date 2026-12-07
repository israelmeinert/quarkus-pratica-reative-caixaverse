package br.com.fiap.logistica.service;

import br.com.fiap.logistica.dto.PontoDto;
import br.com.fiap.logistica.model.Ponto;
import br.com.fiap.logistica.model.Status;
import br.com.fiap.logistica.observability.Requisicao;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.util.List;

@ApplicationScoped
public class Consulta {
    @Transactional
    public List<PontoDto> disponiveis(Requisicao req) {
        req.jdbc("ler", -1);
        return Ponto.<Ponto>list("status = ?1 order by id", Status.DISPONIVEL)
                .stream().map(PontoDto::de).toList();
    }
}
