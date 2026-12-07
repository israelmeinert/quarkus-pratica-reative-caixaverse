package br.com.fiap.logistica;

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
