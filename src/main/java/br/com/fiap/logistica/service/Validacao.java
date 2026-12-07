package br.com.fiap.logistica.service;

import br.com.fiap.logistica.dto.NovoPonto;
import br.com.fiap.logistica.observability.Requisicao;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Validator;
import jakarta.ws.rs.BadRequestException;
import java.util.List;
import java.util.stream.IntStream;

@ApplicationScoped
public class Validacao {
    @Inject Validator validator;

    public void ponto(NovoPonto ponto) {
        if (ponto == null) throw new BadRequestException("Informe nome, endereco e pesoKg.");
        var erros = validator.validate(ponto);
        if (!erros.isEmpty()) {
            var erro = erros.iterator().next();
            throw new BadRequestException(erro.getPropertyPath() + ": " + erro.getMessage());
        }
    }

    public List<EntradaIndexada> lote(Requisicao req, List<NovoPonto> entradas) {
        if (entradas == null || entradas.isEmpty() || entradas.size() > 100) {
            throw new BadRequestException("O lote deve conter de 1 a 100 pontos.");
        }
        entradas.forEach(this::ponto);
        return IntStream.range(0, entradas.size())
                .mapToObj(i -> new EntradaIndexada(req, i, entradas.get(i))).toList();
    }
}
