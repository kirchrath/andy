package de.kirchrath.andy.oauthapp.converter;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ValueMapping;

import de.kirchrath.andy.oauthapp.data.entity.OAuthApplication;
import de.kirchrath.andy.oauthapp.dto.OAuthApplicationDto;
import de.kirchrath.andy.oauthapp.dto.OAuthProviderDto;
import de.kirchrath.andy.platform.api.AuditDto;
import de.kirchrath.andy.platform.api.OAuthProvider;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface OAuthApplicationMapper {

    @Mapping(target = "clientSecretSet", expression = "java(application.clientSecret() != null)")
    @Mapping(target = "audit", source = "application")
    OAuthApplicationDto toDto(OAuthApplication application);

    AuditDto toAuditDto(OAuthApplication application);

    OAuthProvider toEntity(OAuthProviderDto provider);

    /** Microsoft is not offered yet. */
    @ValueMapping(source = "MICROSOFT", target = MappingConstants.THROW_EXCEPTION)
    OAuthProviderDto toDto(OAuthProvider provider);
}
