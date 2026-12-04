package tr.girgin.backend.trading.analysis.platform.domain.identity.core.model;

import java.util.Optional;

public record CreatedUserAccount(UserAccount account, Optional<String> generatedPassword) {}
