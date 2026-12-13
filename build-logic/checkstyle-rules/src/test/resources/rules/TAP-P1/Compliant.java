package tr.girgin.backend.trading.analysis.platform.demo;

import jakarta.persistence.Column;

class PlainEntity {
    @Column(name = "A", length = 10)
    String a;

    @other.mapping.Column(nullable = false)
    String b;
}
