package br.com.fiap.logistica.service;

import br.com.fiap.logistica.dto.PontoDto;
import br.com.fiap.logistica.model.Ponto;
import br.com.fiap.logistica.model.Status;
import br.com.fiap.logistica.observability.Requisicao;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.util.List;

@ApplicationScoped
public class Consulta {
    private static final int TAMANHO_PAGINA = 50;
    @Inject EntityManager em;

    @Transactional
    public long teto(Requisicao req) {
        req.jdbc("teto", -1);
        return em.createQuery("select coalesce(max(id), 0) from Ponto", Long.class).getSingleResult();
    }

    @Transactional
    public List<PontoDto> pagina(Requisicao req, long ultimo, long teto) {
        req.jdbc("ler", -1);
        var pontos = Ponto.<Ponto>find(
                        "id > ?1 and id <= ?2 and status = ?3 order by id", ultimo, teto, Status.DISPONIVEL)
                .page(0, TAMANHO_PAGINA).list().stream().map(PontoDto::de).toList();
        req.pagina(ultimo, teto, pontos.size());
        return pontos;
    }
}
