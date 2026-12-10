package de.kirchrath.andy.oauthapp.converter;

import java.util.List;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.oauthapp.data.entity.OAuthApplication;
import de.kirchrath.andy.oauthapp.dto.OAuthApplicationDto;
import de.kirchrath.andy.oauthapp.dto.OAuthApplicationListDto;
import de.kirchrath.andy.oauthapp.dto.OAuthProviderDto;
import de.kirchrath.andy.platform.api.OAuthProvider;

@Component
public class OAuthApplicationConverter {

    private final OAuthApplicationMapper mapper;

    public OAuthApplicationConverter(OAuthApplicationMapper mapper) {
        this.mapper = mapper;
    }

    public OAuthApplicationDto toDto(OAuthApplication application) {
        return mapper.toDto(application);
    }

    public OAuthApplicationListDto toListDto(List<OAuthApplication> applications) {
        return new OAuthApplicationListDto(applications.stream().map(mapper::toDto).toList());
    }

    public OAuthProvider toProvider(OAuthProviderDto provider) {
        return mapper.toEntity(provider);
    }
}
