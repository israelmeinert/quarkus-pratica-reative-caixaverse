package br.com.fiap.logistica.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record RespostaGeo(boolean encontrado, Double latitude, Double longitude) { }
