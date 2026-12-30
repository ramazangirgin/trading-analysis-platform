package tr.girgin.backend.trading.analysis.platform.domain.identity.adapter.persistence.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.control.NoComplexMapping;
import tr.girgin.backend.trading.analysis.platform.domain.identity.adapter.persistence.entity.UserEntity;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.User;
import tr.girgin.backend.trading.analysis.platform.library.mapper.OptionalInstantToInstantMapper;
import tr.girgin.backend.trading.analysis.platform.library.mapper.SharedMapperConfig;

@Mapper(
        config = SharedMapperConfig.class,
        uses = {
            UserIdToUserIdEmbeddableMapper.class,
            OptionalInstantToInstantMapper.class,
            AnalysisLimitsToAnalysisLimitsEmbeddableMapper.class
        })
public interface UserToUserEntityMapper {

    // createdAt and updatedAt are set by auditing, never from the domain.
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    UserEntity map(User source);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "username", mappingControl = NoComplexMapping.class)
    @Mapping(target = "passwordHash", mappingControl = NoComplexMapping.class)
    void map(User source, @MappingTarget UserEntity target);
}
