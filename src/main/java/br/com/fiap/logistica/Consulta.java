package br.com.fiap.logistica;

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
