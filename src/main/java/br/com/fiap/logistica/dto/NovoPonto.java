package br.com.fiap.logistica.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record NovoPonto(@NotBlank String nome, @NotBlank String endereco,
                       @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal pesoKg) { }
