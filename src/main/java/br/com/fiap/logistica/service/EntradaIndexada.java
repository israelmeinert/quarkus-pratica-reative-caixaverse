package br.com.fiap.logistica.service;

import br.com.fiap.logistica.dto.NovoPonto;
import br.com.fiap.logistica.observability.Requisicao;

public record EntradaIndexada(Requisicao requisicao, int indice, NovoPonto ponto) { }
