package br.com.fiap.logistica.model;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
public class Ponto extends PanacheEntityBase {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, columnDefinition = "varchar") public String nome;
    @Column(nullable = false, columnDefinition = "varchar") public String endereco;
    @Column(nullable = false, precision = 10, scale = 2) public BigDecimal pesoKg;
    @Column(nullable = false) public double latitude;
    @Column(nullable = false) public double longitude;
    @Enumerated(EnumType.STRING) @Column(nullable = false) public Status status;
}
