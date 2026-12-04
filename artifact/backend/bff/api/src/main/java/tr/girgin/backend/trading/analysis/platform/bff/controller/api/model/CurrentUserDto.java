package tr.girgin.backend.trading.analysis.platform.bff.controller.api.model;

import java.util.List;

// roles and permissions are both sorted.
public record CurrentUserDto(
        String id,
        String username,
        List<String> roles,
        List<PermissionEnumDto> permissions,
        boolean mustChangePassword) {}
