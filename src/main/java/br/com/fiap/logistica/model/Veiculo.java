package br.com.fiap.logistica.model;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
public class Veiculo extends PanacheEntityBase {
    @Id public Long id;
    @Column(nullable = false, unique = true) public String identificacao;
    @Column(nullable = false, precision = 10, scale = 2) public BigDecimal capacidadeKg;
    @Enumerated(EnumType.STRING) @Column(nullable = false) public Status status;
}
