package tr.girgin.backend.trading.analysis.platform.demo;

import jakarta.persistence.Column;
import jakarta.persistence.JoinColumn;

class NullableEntity {
    @Column(name = "A", nullable = false) // violation
    String a;

    @Column(name = "B", nullable = true) // violation
    String b;

    @jakarta.persistence.Column(name = "C", nullable = false) // violation
    String c;

    @JoinColumn(name = "D", nullable = false) // violation
    String d;

    @Column( // violation
            name = "E",
            length = 10,
            nullable = false)
    String e;
}
